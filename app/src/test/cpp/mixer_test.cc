// Host tests for the time map and the sound mixer. Run with run_host_tests.sh.
#include <cmath>
#include <cstdio>
#include <cstdlib>
#include <functional>
#include <string>
#include <vector>

#include "../../main/cpp/engine/audio_mixer.h"

using trinity::AudioClip;
using trinity::AudioMixer;
using trinity::SpeedMap;

namespace {

int failures = 0;
#define CHECK(condition)                                              \
  do {                                                                \
    if (!(condition)) {                                               \
      ++failures;                                                     \
      std::printf("FAILED %s:%d %s\n", __FILE__, __LINE__, #condition); \
    }                                                                 \
  } while (0)
#define CHECK_NEAR(a, b, tolerance)                                    \
  do {                                                                 \
    const double va = (a), vb = (b);                                   \
    if (!(std::abs(va - vb) <= (tolerance))) {                         \
      ++failures;                                                      \
      std::printf("FAILED %s:%d %s = %f, expected %f\n", __FILE__,     \
                  __LINE__, #a, va, vb);                               \
    }                                                                  \
  } while (0)

constexpr int kRate = trinity::kMixSampleRate;

std::string WritePcm(const char* name, double seconds,
                     const std::function<double(double)>& wave) {
  const char* dir = std::getenv("TMPDIR");
  std::string path = std::string(dir ? dir : "/tmp") + "/" + name;
  std::vector<int16_t> data;
  for (int i = 0; i < seconds * kRate; ++i) {
    const auto v = static_cast<int16_t>(32767 * wave(i / double(kRate)));
    data.push_back(v);
    data.push_back(v);
  }
  FILE* f = std::fopen(path.c_str(), "wb");
  std::fwrite(data.data(), 2, data.size(), f);
  std::fclose(f);
  return path;
}

double Rms(const std::vector<float>& x, double from, double to) {
  double sum = 0;
  int n = 0;
  for (int i = int(from * kRate); i < int(to * kRate); ++i, ++n) {
    sum += x[i * 2] * x[i * 2];
  }
  return std::sqrt(sum / n);
}

double Frequency(const std::vector<float>& x, double from, double to) {
  int crossings = 0;
  for (int i = int(from * kRate) + 1; i < int(to * kRate); ++i) {
    if (x[(i - 1) * 2] < 0 && x[i * 2] >= 0) ++crossings;
  }
  return crossings / (to - from);
}

std::vector<float> RenderAll(AudioMixer& mixer, double seconds,
                             int block = 1024) {
  const int total = int(seconds * kRate);
  std::vector<float> out(total * 2);
  for (int p = 0; p < total; p += block) {
    mixer.Render(p, out.data() + p * 2, std::min(block, total - p));
  }
  return out;
}

AudioClip Clip(const std::string& id, const std::string& path, double start,
               double source_start, double length, double speed = 1) {
  AudioClip clip;
  clip.id = id;
  clip.pcm_path = path;
  clip.timeline_start = int64_t(start * kRate);
  clip.source_start = int64_t(source_start * kRate);
  clip.speed = SpeedMap::Constant(length * kRate, speed);
  return clip;
}

double Tone(double t) { return 0.4 * std::sin(2 * M_PI * 440 * t); }

void TestSpeedMap() {
  const SpeedMap half = SpeedMap::Constant(10, 0.5);
  CHECK_NEAR(half.timeline_length(), 20, 1e-9);
  CHECK_NEAR(half.ToSource(5), 2.5, 1e-9);

  // The "Hero" preset from TrinityModels.kt.
  const SpeedMap hero(6, {{0, 2.0}, {0.4, 0.35}, {0.7, 0.45}, {1, 1.8}});
  double previous = -1;
  for (double t = 0; t <= hero.timeline_length(); t += 0.01) {
    const double s = hero.ToSource(t);
    CHECK(s > previous);
    previous = s;
    CHECK_NEAR(hero.ToTimeline(s), t, 1e-6);
  }
  CHECK_NEAR(hero.ToSource(hero.timeline_length()), 6, 1e-9);
  CHECK_NEAR(hero.SpeedAt(0), 2.0, 1e-9);
  CHECK_NEAR(hero.SpeedAt(2.4), 0.35, 1e-9);
  CHECK_NEAR(SpeedMap::Constant(1, 0).timeline_length(), 1, 1e-9);
  CHECK_NEAR(SpeedMap::Constant(1, 100).timeline_length(), 0.25, 1e-9);
}

void TestPlacementAndTrim(const std::string& steps) {
  AudioMixer mixer;
  // Source is silent in its first second, so a trim of 1 s starts loud.
  CHECK(mixer.SetClips({Clip("a", steps, 2, 1, 1)}) == 0);
  const auto out = RenderAll(mixer, 4);
  CHECK_NEAR(Rms(out, 0, 1.99), 0, 1e-6);
  CHECK_NEAR(Rms(out, 2.01, 2.99), 0.4 / std::sqrt(2), 0.005);
  CHECK_NEAR(Rms(out, 3.01, 4), 0, 1e-6);
}

void TestTracksAddUp(const std::string& tone) {
  AudioMixer mixer;
  AudioClip quiet = Clip("b", tone, 1, 0, 1);
  quiet.gain = 0.5f;
  mixer.SetClips({Clip("a", tone, 0, 0, 3), quiet});
  const auto out = RenderAll(mixer, 3);
  CHECK_NEAR(Rms(out, 0.1, 0.9), 0.2828, 0.005);
  CHECK_NEAR(Rms(out, 1.1, 1.9), 0.2828 * 1.5, 0.01);
  CHECK_NEAR(Rms(out, 2.1, 2.9), 0.2828, 0.005);
}

void TestFades(const std::string& tone) {
  AudioMixer mixer;
  AudioClip clip = Clip("a", tone, 0, 0, 3);
  clip.fade_in = kRate;
  clip.fade_out = kRate;
  mixer.SetClips({clip});
  const auto out = RenderAll(mixer, 3);
  CHECK(Rms(out, 0, 0.05) < 0.02);
  CHECK_NEAR(Rms(out, 0.48, 0.52), 0.2828 * 0.7071, 0.01);
  CHECK_NEAR(Rms(out, 1.2, 1.8), 0.2828, 0.005);
  CHECK(Rms(out, 2.95, 3) < 0.02);
}

// A voice makes the music quieter, ahead of its first word, and lets it back.
void TestMusicMakesRoomForVoice(const std::string& tone) {
  AudioMixer mixer;
  AudioClip music = Clip("music", tone, 0, 0, 6);
  music.role = trinity::kDucked;
  AudioClip voice = Clip("voice", tone, 2, 0, 1);
  voice.role = trinity::kLeading;
  voice.gain = 0;  // Only the music is measured.
  mixer.SetClips({music, voice});
  const auto out = RenderAll(mixer, 6);
  CHECK_NEAR(Rms(out, 0.2, 1.5), 0.2828, 0.005);
  CHECK_NEAR(Rms(out, 2.1, 2.9), 0.2828 * 0.25, 0.005);
  CHECK_NEAR(Rms(out, 4, 5), 0.2828, 0.005);
  CHECK(Rms(out, 1.84, 1.86) < 0.2);
}

void TestSpeedKeepsPitchAndLength(const std::string& tone) {
  for (double speed : {0.5, 1.5, 2.0}) {
    AudioMixer mixer;
    mixer.SetClips({Clip("a", tone, 0, 0, 3, speed)});
    const double length = 3 / speed;
    const auto out = RenderAll(mixer, length + 0.5);
    CHECK_NEAR(Frequency(out, 0.2, length - 0.2), 440, 10);
    CHECK_NEAR(Rms(out, 0.2, length - 0.2), 0.2828, 0.03);
    CHECK(Rms(out, length - 0.12, length - 0.05) > 0.15);
    CHECK_NEAR(Rms(out, length + 0.01, length + 0.5), 0, 1e-6);
  }
}

// A click 20 s into a 2x clip must be heard at 10 s: checks for drift.
void TestSpeedDoesNotDrift() {
  const auto path = WritePcm("trinity_click.pcm", 30, [](double t) {
    return t >= 20 && t < 20.1 ? 0.8 * std::sin(2 * M_PI * 1000 * t)
                               : 0.0;
  });
  AudioMixer mixer;
  mixer.SetClips({Clip("a", path, 0, 0, 30, 2)});
  const auto out = RenderAll(mixer, 15);
  int first = 0;
  while (first < 15 * kRate && std::abs(out[first * 2]) < 0.2) ++first;
  CHECK_NEAR(first / double(kRate), 10, 0.03);
}

void TestSeekMatchesPlayback(const std::string& steps) {
  AudioMixer a, b;
  a.SetClips({Clip("a", steps, 0, 0, 3)});
  b.SetClips({Clip("a", steps, 0, 0, 3)});
  const auto whole = RenderAll(a, 3);
  std::vector<float> part(1000 * 2);
  b.Render(70000, part.data(), 1000);
  for (int i = 0; i < 2000; ++i) CHECK(part[i] == whole[140000 + i]);
}

void TestVolumeChangeWhilePlaying(const std::string& tone) {
  // Changing volume must not restart a sped-up clip, which would click.
  AudioMixer changed, steady;
  AudioClip clip = Clip("a", tone, 0, 0, 5, 1.5);
  changed.SetClips({clip});
  steady.SetClips({clip});
  std::vector<float> x(1024 * 2), y(1024 * 2);
  for (int p = 0; p < 40; ++p) {
    if (p == 20) {
      clip.gain = 0.5f;
      changed.SetClips({clip});
    }
    changed.Render(p * 1024, x.data(), 1024);
    steady.Render(p * 1024, y.data(), 1024);
  }
  for (int i = 0; i < 2048; ++i) CHECK_NEAR(x[i], y[i] * 0.5, 1e-6);
}

void TestLoudMixStaysInRange(const std::string& tone) {
  AudioMixer mixer;
  std::vector<AudioClip> clips;
  for (int i = 0; i < 8; ++i) {
    clips.push_back(Clip(std::to_string(i), tone, 0, 0, 1));
  }
  mixer.SetClips(clips);
  for (float v : RenderAll(mixer, 1)) CHECK(std::abs(v) <= 1.0f);
}

void TestMissingFile(const std::string& tone) {
  AudioMixer mixer;
  CHECK(mixer.SetClips({Clip("a", "/no/such/file", 0, 0, 1),
                        Clip("b", tone, 0, 0, 1)}) == 1);
  CHECK(Rms(RenderAll(mixer, 1), 0, 1) > 0.2);
}

}  // namespace

int main() {
  const auto tone = WritePcm("trinity_tone.pcm", 6, Tone);
  const auto steps = WritePcm("trinity_steps.pcm", 3, [](double t) {
    return t < 1 ? 0.0 : Tone(t);
  });
  TestSpeedMap();
  TestPlacementAndTrim(steps);
  TestTracksAddUp(tone);
  TestFades(tone);
  TestMusicMakesRoomForVoice(tone);
  TestSpeedKeepsPitchAndLength(tone);
  TestSpeedDoesNotDrift();
  TestSeekMatchesPlayback(steps);
  TestVolumeChangeWhilePlaying(tone);
  TestLoudMixStaysInRange(tone);
  TestMissingFile(tone);
  std::printf(failures ? "mixer_test: %d checks failed\n"
                       : "mixer_test: all checks passed\n",
              failures);
  return failures ? 1 : 0;
}
