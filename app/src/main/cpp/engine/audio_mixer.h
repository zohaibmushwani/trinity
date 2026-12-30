#ifndef TRINITY_ENGINE_AUDIO_MIXER_H_
#define TRINITY_ENGINE_AUDIO_MIXER_H_

#include <atomic>
#include <cstdint>
#include <deque>
#include <memory>
#include <mutex>
#include <string>
#include <utility>
#include <vector>

#include "speed_map.h"

namespace trinity {

constexpr int kMixSampleRate = 48000;
constexpr int kMixChannels = 2;

// Sounds with kDucked get quieter while one with kLeading plays.
constexpr int kPlain = 0;
constexpr int kDucked = 1;
constexpr int kLeading = 2;

// What a sound belongs to, for its own level meter. The order is that of
// MixClip.group in SoundMixer.kt.
constexpr int kGroups = 4;

// A point of a volume envelope. `at` is in frames from the start of the clip.
struct EnvelopePoint {
  int64_t at;
  float gain;
  bool operator==(const EnvelopePoint& o) const {
    return at == o.at && gain == o.gain;
  }
};

// One sound on the timeline. All positions are frames at kMixSampleRate.
struct AudioClip {
  std::string id;
  std::string pcm_path;  // Raw 16-bit stereo at kMixSampleRate.
  int64_t timeline_start = 0;
  int64_t source_start = 0;
  SpeedMap speed = SpeedMap::Constant(0, 1);
  float gain = 1.0f;
  int64_t fade_in = 0;
  int64_t fade_out = 0;
  int role = kPlain;
  // True keeps the pitch when the speed changes. False lets it follow, as on a
  // tape.
  bool keep_pitch = true;
  // How loud a kDucked sound still is while a kLeading one plays.
  float ducked_level = 0.25f;
  int group = 0;
  // Multiplies `gain`. In order of time; smooth between points, level outside.
  std::vector<EnvelopePoint> envelope;
};

// Keeps a loud mix below full scale. It sees peaks a few milliseconds ahead and
// turns the whole sound down before they arrive, so nothing is cut off, and
// lets it up again slowly, so the level does not pump. Quiet sound passes
// through unchanged.
class Limiter {
 public:
  static constexpr int kLookAhead = 240;  // 5 ms.
  static constexpr float kCeiling = 0.966f;  // -0.3 dB.

  void Reset();
  // `in` holds `frames` + kLookAhead frames, of which the last kLookAhead come
  // back at the start of the next call.
  void Process(const float* in, float* out, int frames);

 private:
  float Need(const float* frame) const;
  void Push(float need);

  int64_t head_ = 0;
  // Lowest gain needed in the frames ahead: rising values, oldest first.
  std::deque<std::pair<int64_t, float>> ahead_;
  std::vector<float> recent_;  // The last kLookAhead held gains, a ring.
  int recent_at_ = 0;
  double sum_ = 0;
  int reduced_ = 0;  // How many of `recent_` are below 1.
  float held_ = 1;
};

// Mixes every sound on the timeline. Preview and saving both call Render, so
// they produce the same audio for the same project.
class AudioMixer {
 public:
  AudioMixer();
  ~AudioMixer();
  AudioMixer(const AudioMixer&) = delete;
  AudioMixer& operator=(const AudioMixer&) = delete;

  // Replaces the project. Safe to call while another thread renders. Clips
  // whose source and speed did not change keep playing without a gap.
  // Returns how many clips could not be opened; those are left out.
  int SetClips(std::vector<AudioClip> clips);

  // Fills `out` with `frames` interleaved stereo frames from `position`.
  void Render(int64_t position, float* out, int frames);
  void Render(int64_t position, int16_t* out, int frames);

  // How loud each group was in the last block, 0 to about 1. Any thread.
  void Levels(float* out) const;

 private:
  struct Source;
  struct Voice;

  float NearLeading(int64_t position) const;
  void RenderLocked(int64_t position, float* out, int frames);
  void MixLocked(int64_t position, float* out, int frames);

  std::mutex mutex_;
  std::vector<std::unique_ptr<Voice>> voices_;
  std::vector<float> scratch_;
  std::vector<float> float_out_;
  // Mixed but not limited yet: always kLookAhead frames past what was given out.
  std::vector<float> mixed_;
  int64_t next_position_ = -1;
  Limiter limiter_;
  std::atomic<float> levels_[kGroups] = {};
};

}  // namespace trinity

#endif  // TRINITY_ENGINE_AUDIO_MIXER_H_
