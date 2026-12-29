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
// How music makes room for a voice: down to a quarter, a little ahead of the
// first word, and slowly back.
constexpr float kDuckedLevel = 0.25f;
constexpr double kDuckDown = 0.3 * kMixSampleRate;
constexpr double kDuckUp = 0.6 * kMixSampleRate;

// Leaves normal levels alone and bends only the loudest peaks, so several
// tracks at full volume do not crackle.
float SoftLimit(float x) {
  constexpr float kKnee = 0.9f;
  const float a = std::abs(x);
  if (a <= kKnee) return x;
  const float y = kKnee + (1 - kKnee) * std::tanh((a - kKnee) / (1 - kKnee));
  return x < 0 ? -y : y;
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
  bool flushed = false;

  ~Voice() {
    if (stretch) sonicDestroyStream(stretch);
  }

  void Restart(int64_t offset) {
    if (stretch) sonicDestroyStream(stretch);
    stretch = sonicCreateStream(kMixSampleRate, kMixChannels);
    fed = std::floor(clip.speed.ToSource(static_cast<double>(offset)));
    flushed = false;
    next_offset = offset;
  }

  void ReadStretched(int64_t offset, float* out, int count) {
    if (!stretch || offset != next_offset) Restart(offset);
    if (!stretch) {
      std::fill(out, out + count * kMixChannels, 0.0f);
      return;
    }
    float chunk[kStretchChunk * kMixChannels];
    while (!flushed && sonicSamplesAvailable(stretch) < count) {
      const int feed = static_cast<int>(std::min<double>(
          kStretchChunk, std::floor(clip.speed.source_length() - fed)));
      if (feed <= 0) {
        sonicFlushStream(stretch);
        flushed = true;
        break;
      }
      source->Read(clip.source_start + static_cast<int64_t>(fed), chunk, feed);
      sonicSetSpeed(stretch, static_cast<float>(
                                 clip.speed.SpeedAt(fed + feed * 0.5)));
      sonicWriteFloatToStream(stretch, chunk, feed);
      fed += feed;
    }
    const int got =
        std::max(0, sonicReadFloatFromStream(stretch, out, count));
    std::fill(out + got * kMixChannels, out + count * kMixChannels, 0.0f);
    next_offset = offset + count;
  }

  float GainAt(int64_t offset) const {
    float gain = clip.gain;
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
          old->clip.speed == voice->clip.speed) {
        std::swap(voice->stretch, old->stretch);
        voice->next_offset = old->next_offset;
        voice->fed = old->fed;
        voice->flushed = old->flushed;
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

float AudioMixer::DuckAt(int64_t position) const {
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
  return static_cast<float>(1 - (1 - kDuckedLevel) * near);
}

void AudioMixer::RenderLocked(int64_t position, float* out, int frames) {
  std::fill(out, out + static_cast<size_t>(frames) * kMixChannels, 0.0f);
  scratch_.resize(static_cast<size_t>(frames) * kMixChannels);
  for (auto& voice : voices_) {
    const int64_t begin = std::max(position, voice->clip.timeline_start);
    const int64_t end = std::min(position + frames,
                                 voice->clip.timeline_start + voice->length);
    if (begin >= end) continue;
    const int count = static_cast<int>(end - begin);
    const int64_t offset = begin - voice->clip.timeline_start;
    if (voice->clip.speed.is_unity()) {
      voice->source->Read(voice->clip.source_start + offset, scratch_.data(),
                          count);
    } else {
      voice->ReadStretched(offset, scratch_.data(), count);
    }
    float* target = out + (begin - position) * kMixChannels;
    for (int i = 0; i < count; ++i) {
      float gain = voice->GainAt(offset + i);
      if (voice->clip.role == kDucked) gain *= DuckAt(begin + i);
      for (int c = 0; c < kMixChannels; ++c) {
        target[i * kMixChannels + c] += scratch_[i * kMixChannels + c] * gain;
      }
    }
  }
  for (size_t i = 0; i < static_cast<size_t>(frames) * kMixChannels; ++i) {
    out[i] = SoftLimit(out[i]);
  }
}

}  // namespace trinity
