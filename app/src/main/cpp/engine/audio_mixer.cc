#include "audio_mixer.h"

#include <fcntl.h>
#include <sys/mman.h>
#include <sys/stat.h>
#include <unistd.h>

#include <algorithm>
#include <cmath>
#include <map>

extern "C" {
#include "../third_party/sonic/sonic.h"
}

namespace trinity {

namespace {
constexpr int kStretchChunk = 512;
constexpr double kHalfPi = 1.57079632679489661923;
// Music makes room a little ahead of the first word, and comes back slowly.
constexpr double kDuckDown = 0.3 * kMixSampleRate;
constexpr double kDuckUp = 0.6 * kMixSampleRate;

// Faster than this nobody can follow speech, and the stretcher runs out of
// samples to blend. Above it the sound plays at this speed and skips ahead in
// pieces that are long enough to hear, blended into each other.
constexpr double kMaxStretch = 8;
constexpr int kSkipChunk = 2048;
constexpr int kSkipBlend = 256;
// What the stretcher holds back until more arrives: two periods of its lowest
// pitch.
constexpr double kStretchHeld = 2.0 * kMixSampleRate / 65;

// A sinc filter for reading between samples. `kLobes` on each side; fewer at
// very high speeds, where each output sample covers hundreds of source ones.
constexpr double kLobes = 8;
constexpr double kMaxHalf = 64;
constexpr double kMinLobes = 2;
constexpr int kTableSteps = 256;

// How fast the limiter lets the level up again. Slow enough that it does not
// follow single drum hits.
constexpr float kRelease = 1.0f / (0.4f * kMixSampleRate);

struct FilterTables {
  std::vector<float> sinc;    // By lobe.
  std::vector<float> window;  // By share of the half width.
  FilterTables() {
    const int count = static_cast<int>(kLobes) * kTableSteps + 2;
    for (int i = 0; i < count; ++i) {
      const double x = 2 * kHalfPi * i / kTableSteps;
      sinc.push_back(static_cast<float>(i == 0 ? 1 : std::sin(x) / x));
      const double u = std::min(1.0, i / (kLobes * kTableSteps));
      window.push_back(static_cast<float>(0.42 + 0.5 * std::cos(2 * kHalfPi * u) +
                                          0.08 * std::cos(4 * kHalfPi * u)));
    }
  }
  static float At(const std::vector<float>& table, double index) {
    const auto i = static_cast<size_t>(index);
    if (i + 1 >= table.size()) return 0;
    const auto f = static_cast<float>(index - static_cast<double>(i));
    return table[i] + (table[i + 1] - table[i]) * f;
  }
};

const FilterTables& Tables() {
  static const FilterTables tables;
  return tables;
}
}  // namespace

// A memory-mapped PCM file. Mapping keeps long songs out of the app's heap.
struct AudioMixer::Source {
  const int16_t* samples = nullptr;
  int64_t frames = 0;
  size_t bytes = 0;

  static std::shared_ptr<Source> Open(const std::string& path) {
    const int fd = open(path.c_str(), O_RDONLY | O_CLOEXEC);
    if (fd < 0) return nullptr;
    struct stat info {};
    auto source = std::make_shared<Source>();
    if (fstat(fd, &info) == 0 && info.st_size > 0) {
      void* data = mmap(nullptr, info.st_size, PROT_READ, MAP_SHARED, fd, 0);
      if (data != MAP_FAILED) {
        source->samples = static_cast<const int16_t*>(data);
        source->bytes = info.st_size;
        source->frames = info.st_size / (kMixChannels * sizeof(int16_t));
      }
    }
    close(fd);
    return source->samples ? source : nullptr;
  }

  ~Source() {
    if (samples) munmap(const_cast<int16_t*>(samples), bytes);
  }

  void Read(int64_t position, float* out, int count) const {
    for (int i = 0; i < count; ++i) {
      const int64_t frame = position + i;
      const bool inside = frame >= 0 && frame < frames;
      for (int c = 0; c < kMixChannels; ++c) {
        out[i * kMixChannels + c] =
            inside ? samples[frame * kMixChannels + c] / 32768.0f : 0.0f;
      }
    }
  }
};

struct AudioMixer::Voice {
  AudioClip clip;
  std::shared_ptr<Source> source;
  int64_t length = 0;  // Frames on the timeline.

  sonicStream stretch = nullptr;
  int64_t next_offset = -1;  // Timeline offset the stretcher continues from.
  double fed = 0;            // Source frames given to the stretcher.
  double start_fed = 0;
  double due = 0;            // Where on the timeline its output has got to.
  bool flushed = false;
  bool skipped = false;      // `tail` goes on where the last piece ended.
  float tail[kSkipBlend * kMixChannels];

  ~Voice() {
    if (stretch) sonicDestroyStream(stretch);
  }

  // Takes over the stretcher of the same sound, so that it plays on.
  void GoOnFrom(Voice& old) {
    std::swap(stretch, old.stretch);
    next_offset = old.next_offset;
    fed = old.fed;
    start_fed = old.start_fed;
    due = old.due;
    flushed = old.flushed;
    skipped = old.skipped;
    std::copy(old.tail, old.tail + kSkipBlend * kMixChannels, tail);
  }

  void Restart(int64_t offset) {
    if (stretch) sonicDestroyStream(stretch);
    stretch = sonicCreateStream(kMixSampleRate, kMixChannels);
    fed = std::floor(clip.speed.ToSource(static_cast<double>(offset)));
    start_fed = fed;
    due = static_cast<double>(offset);
    flushed = false;
    skipped = false;
    next_offset = offset;
  }

  // Gives the stretcher the next piece of the source. False at the end.
  bool Feed() {
    const double left = clip.speed.source_length() - fed;
    if (left < 1) return false;
    float chunk[kSkipChunk * kMixChannels];
    const bool skips = clip.speed.SpeedAt(fed) > kMaxStretch;
    const int size = skips ? kSkipChunk : kStretchChunk;
    const int feed = static_cast<int>(std::min<double>(size, left));
    const int64_t from = clip.source_start + static_cast<int64_t>(fed);
    source->Read(from, chunk, feed);
    if (skipped) {
      const int blend = std::min(feed, kSkipBlend);
      for (int i = 0; i < blend; ++i) {
        const float u = (i + 0.5f) / blend;
        for (int c = 0; c < kMixChannels; ++c) {
          float& x = chunk[i * kMixChannels + c];
          x = tail[i * kMixChannels + c] * (1 - u) + x * u;
        }
      }
    }
    skipped = skips;
    double speed = clip.speed.SpeedAt(fed + feed * 0.5);
    double used = feed;
    if (skips) {
      source->Read(from + feed, tail, kSkipBlend);
      used = std::min(left, std::floor(feed * std::max(1.0, speed / kMaxStretch)));
      speed = std::min(speed, kMaxStretch);
    }
    // The stretcher rounds each period to whole samples, which adds up to
    // seconds in a long slow clip. A small change of speed takes that back.
    const double done = due + sonicSamplesAvailable(stretch);
    const double wanted =
        clip.speed.ToTimeline(std::max(0.0, fed - kStretchHeld));
    if (wanted > 0 && fed > start_fed + kStretchHeld * 2) {
      speed *= 1 + std::clamp((done - wanted) / kMixSampleRate, -0.2, 0.2);
    }
    sonicSetSpeed(stretch, static_cast<float>(std::min(speed, kMaxStretch)));
    sonicWriteFloatToStream(stretch, chunk, feed);
    fed += used;
    return true;
  }

  void ReadStretched(int64_t offset, float* out, int count) {
    if (!stretch || offset != next_offset) Restart(offset);
    if (!stretch) {
      std::fill(out, out + count * kMixChannels, 0.0f);
      return;
    }
    while (!flushed && sonicSamplesAvailable(stretch) < count) {
      if (!Feed()) {
        sonicFlushStream(stretch);
        flushed = true;
      }
    }
    const int got =
        std::max(0, sonicReadFloatFromStream(stretch, out, count));
    std::fill(out + got * kMixChannels, out + count * kMixChannels, 0.0f);
    due += got;
    next_offset = offset + count;
  }

  // Pitch follows speed. Every sample is worked out from its own place in the
  // source, so a jump sounds the same as playing up to there.
  void ReadLikeTape(int64_t offset, float* out, int count) const {
    const FilterTables& tables = Tables();
    for (int i = 0; i < count; ++i) {
      const double at = clip.speed.ToSource(static_cast<double>(offset + i));
      // Sound that would rise too high to hear must go, or it folds back down.
      const double scale = std::max(1.0, clip.speed.SpeedAt(at));
      const double lobes = std::clamp(kMaxHalf / scale, kMinLobes, kLobes);
      const double half = lobes * scale;
      const double place = static_cast<double>(clip.source_start) + at;
      const auto first = static_cast<int64_t>(std::ceil(place - half));
      const auto last = static_cast<int64_t>(std::floor(place + half));
      float left = 0, right = 0, total = 0;
      for (int64_t s = first; s <= last; ++s) {
        const double u = std::abs(static_cast<double>(s) - place) / scale;
        const float weight =
            FilterTables::At(tables.sinc, u * kTableSteps) *
            FilterTables::At(tables.window, u / lobes * kLobes * kTableSteps);
        total += weight;
        if (s < 0 || s >= source->frames) continue;
        left += weight * source->samples[s * kMixChannels];
        right += weight * source->samples[s * kMixChannels + 1];
      }
      const float level = total > 0 ? 1 / (total * 32768.0f) : 0;
      out[i * kMixChannels] = left * level;
      out[i * kMixChannels + 1] = right * level;
    }
  }

  // The same smooth step between points as InterpolationEngine.kt.
  float EnvelopeAt(int64_t offset) const {
    const auto& points = clip.envelope;
    if (points.empty()) return 1;
    if (offset <= points.front().at) return points.front().gain;
    if (offset >= points.back().at) return points.back().gain;
    const auto b = std::upper_bound(
        points.begin(), points.end(), offset,
        [](int64_t at, const EnvelopePoint& p) { return at < p.at; });
    const auto a = b - 1;
    const double t = static_cast<double>(offset - a->at) / (b->at - a->at);
    return a->gain + (b->gain - a->gain) * static_cast<float>(t * t * (3 - 2 * t));
  }

  float GainAt(int64_t offset) const {
    float gain = clip.gain * EnvelopeAt(offset);
    if (clip.fade_in > 0 && offset < clip.fade_in) {
      gain *= std::sin(kHalfPi * offset / clip.fade_in);
    }
    const int64_t left = length - offset;
    if (clip.fade_out > 0 && left < clip.fade_out) {
      gain *= std::sin(kHalfPi * std::max<int64_t>(0, left) / clip.fade_out);
    }
    return gain;
  }
};

AudioMixer::AudioMixer() = default;
AudioMixer::~AudioMixer() = default;

int AudioMixer::SetClips(std::vector<AudioClip> clips) {
  std::map<std::string, std::shared_ptr<Source>> sources;
  {
    std::lock_guard<std::mutex> lock(mutex_);
    for (const auto& voice : voices_) {
      sources[voice->clip.pcm_path] = voice->source;
    }
  }
  int failed = 0;
  std::vector<std::unique_ptr<Voice>> next;
  for (auto& clip : clips) {
    auto& source = sources[clip.pcm_path];
    if (!source) source = Source::Open(clip.pcm_path);
    if (!source) {
      ++failed;
      continue;
    }
    auto voice = std::make_unique<Voice>();
    voice->source = source;
    voice->length =
        static_cast<int64_t>(std::llround(clip.speed.timeline_length()));
    voice->clip = std::move(clip);
    next.push_back(std::move(voice));
  }

  std::lock_guard<std::mutex> lock(mutex_);
  for (auto& voice : next) {
    for (auto& old : voices_) {
      if (old->stretch && old->clip.id == voice->clip.id &&
          old->clip.pcm_path == voice->clip.pcm_path &&
          old->clip.source_start == voice->clip.source_start &&
          old->clip.speed == voice->clip.speed && voice->clip.keep_pitch) {
        voice->GoOnFrom(*old);
        break;
      }
    }
  }
  voices_.swap(next);
  return failed;
}

void AudioMixer::Render(int64_t position, float* out, int frames) {
  std::lock_guard<std::mutex> lock(mutex_);
  RenderLocked(position, out, frames);
}

void AudioMixer::Render(int64_t position, int16_t* out, int frames) {
  std::lock_guard<std::mutex> lock(mutex_);
  const size_t count = static_cast<size_t>(frames) * kMixChannels;
  float_out_.resize(count);
  RenderLocked(position, float_out_.data(), frames);
  for (size_t i = 0; i < count; ++i) {
    out[i] = static_cast<int16_t>(std::lrint(float_out_[i] * 32767.0f));
  }
}

// 1 while a voice plays, 0 far from any.
float AudioMixer::NearLeading(int64_t position) const {
  double near = 0;
  for (const auto& voice : voices_) {
    if (voice->clip.role != kLeading) continue;
    const int64_t before = voice->clip.timeline_start - position;
    const int64_t after =
        position - (voice->clip.timeline_start + voice->length);
    const double here = before > 0  ? 1 - before / kDuckDown
                        : after > 0 ? 1 - after / kDuckUp
                                    : 1;
    near = std::max(near, here);
  }
  return static_cast<float>(near);
}

void AudioMixer::RenderLocked(int64_t position, float* out, int frames) {
  constexpr int kAhead = Limiter::kLookAhead;
  const size_t kept = static_cast<size_t>(kAhead) * kMixChannels;
  const size_t size = static_cast<size_t>(frames) * kMixChannels;
  if (position != next_position_) {
    limiter_.Reset();
    mixed_.resize(kept);
    MixLocked(position, mixed_.data(), kAhead);
  }
  mixed_.resize(kept + size);
  MixLocked(position + kAhead, mixed_.data() + kept, frames);
  limiter_.Process(mixed_.data(), out, frames);
  std::copy(mixed_.end() - static_cast<std::ptrdiff_t>(kept), mixed_.end(),
            mixed_.begin());
  mixed_.resize(kept);
  next_position_ = position + frames;
}

void AudioMixer::MixLocked(int64_t position, float* out, int frames) {
  std::fill(out, out + static_cast<size_t>(frames) * kMixChannels, 0.0f);
  scratch_.resize(static_cast<size_t>(frames) * kMixChannels);
  double power[kGroups] = {};
  for (auto& voice : voices_) {
    const AudioClip& clip = voice->clip;
    const int64_t begin = std::max(position, clip.timeline_start);
    const int64_t end =
        std::min(position + frames, clip.timeline_start + voice->length);
    if (begin >= end) continue;
    const int count = static_cast<int>(end - begin);
    const int64_t offset = begin - clip.timeline_start;
    if (clip.speed.is_unity()) {
      voice->source->Read(clip.source_start + offset, scratch_.data(), count);
    } else if (clip.keep_pitch) {
      voice->ReadStretched(offset, scratch_.data(), count);
    } else {
      voice->ReadLikeTape(offset, scratch_.data(), count);
    }
    float* target = out + (begin - position) * kMixChannels;
    double sum = 0;
    for (int i = 0; i < count; ++i) {
      float gain = voice->GainAt(offset + i);
      if (clip.role == kDucked) {
        gain *= 1 - (1 - clip.ducked_level) * NearLeading(begin + i);
      }
      for (int c = 0; c < kMixChannels; ++c) {
        const float x = scratch_[i * kMixChannels + c] * gain;
        target[i * kMixChannels + c] += x;
        sum += x * x;
      }
    }
    power[std::clamp(clip.group, 0, kGroups - 1)] += sum;
  }
  for (int g = 0; g < kGroups; ++g) {
    levels_[g] = static_cast<float>(
        std::sqrt(power[g] / std::max(1, frames * kMixChannels)));
  }
}

void AudioMixer::Levels(float* out) const {
  for (int g = 0; g < kGroups; ++g) out[g] = levels_[g];
}

void Limiter::Reset() {
  head_ = 0;
  ahead_.clear();
  recent_.assign(kLookAhead, 1.0f);
  recent_at_ = 0;
  sum_ = kLookAhead;
  reduced_ = 0;
  held_ = 1;
}

float Limiter::Need(const float* frame) const {
  float peak = 0;
  for (int c = 0; c < kMixChannels; ++c) peak = std::max(peak, std::abs(frame[c]));
  return peak > kCeiling ? kCeiling / peak : 1.0f;
}

void Limiter::Push(float need) {
  while (!ahead_.empty() && ahead_.back().second >= need) ahead_.pop_back();
  ahead_.emplace_back(head_++, need);
}

void Limiter::Process(const float* in, float* out, int frames) {
  // After a reset the first frames ahead are not known yet.
  if (head_ == 0) {
    for (int i = 0; i < kLookAhead; ++i) Push(Need(in + i * kMixChannels));
    held_ = ahead_.front().second;
    std::fill(recent_.begin(), recent_.end(), held_);
    sum_ = static_cast<double>(held_) * kLookAhead;
    reduced_ = held_ < 1 ? kLookAhead : 0;
  }
  for (int i = 0; i < frames; ++i) {
    Push(Need(in + (i + kLookAhead) * kMixChannels));
    // `head_` - 1 is the frame just pushed, kLookAhead after this one.
    while (ahead_.front().first < head_ - 1 - kLookAhead) ahead_.pop_front();
    held_ = std::min(ahead_.front().second,
                     held_ > 0.9999f ? 1.0f : held_ + (1 - held_) * kRelease);
    // The mean over the look-ahead turns the step into a ramp that arrives in
    // time for the peak.
    float& oldest = recent_[recent_at_];
    reduced_ += (held_ < 1) - (oldest < 1);
    sum_ += static_cast<double>(held_) - oldest;
    oldest = held_;
    recent_at_ = (recent_at_ + 1) % kLookAhead;
    const float gain =
        reduced_ == 0 ? 1.0f : static_cast<float>(sum_ / kLookAhead);
    for (int c = 0; c < kMixChannels; ++c) {
      out[i * kMixChannels + c] =
          std::clamp(in[i * kMixChannels + c] * gain, -1.0f, 1.0f);
    }
  }
}

}  // namespace trinity
