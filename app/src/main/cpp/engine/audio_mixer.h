#ifndef TRINITY_ENGINE_AUDIO_MIXER_H_
#define TRINITY_ENGINE_AUDIO_MIXER_H_

#include <cstdint>
#include <memory>
#include <mutex>
#include <string>
#include <vector>

#include "speed_map.h"

namespace trinity {

constexpr int kMixSampleRate = 48000;
constexpr int kMixChannels = 2;

// Sounds with kDucked get quieter while one with kLeading plays.
constexpr int kPlain = 0;
constexpr int kDucked = 1;
constexpr int kLeading = 2;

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

 private:
  struct Source;
  struct Voice;

  float DuckAt(int64_t position) const;
  void RenderLocked(int64_t position, float* out, int frames);

  std::mutex mutex_;
  std::vector<std::unique_ptr<Voice>> voices_;
  std::vector<float> scratch_;
  std::vector<float> float_out_;
};

}  // namespace trinity

#endif  // TRINITY_ENGINE_AUDIO_MIXER_H_
