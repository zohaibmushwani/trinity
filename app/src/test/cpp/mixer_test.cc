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

double Db(double a, double b) { return 20 * std::log10(a / b); }

// How loud one frequency is, as the RMS of a sine.
double Partial(const std::vector<float>& x, double frequency, double from,
               double to) {
  double re = 0, im = 0, total = 0;
  const int a = int(from * kRate), n = int((to - from) * kRate);
  for (int i = 0; i < n; ++i) {
    const double w = 0.5 - 0.5 * std::cos(2 * M_PI * i / n);
    const double phase = 2 * M_PI * frequency * i / kRate;
    re += w * x[(a + i) * 2] * std::cos(phase);
    im += w * x[(a + i) * 2] * std::sin(phase);
    total += w;
  }
  return std::sqrt(2 * (re * re + im * im)) / total;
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
  CHECK_NEAR(SpeedMap::Constant(1, 100).timeline_length(), 0.01, 1e-9);
  CHECK_NEAR(SpeedMap::Constant(1, 1000).timeline_length(), 0.01, 1e-9);
  CHECK_NEAR(SpeedMap::Constant(1, 0.1f).timeline_length(), 10, 1e-6);
  CHECK_NEAR(SpeedMap::Constant(1, 0.01).timeline_length(), 10, 1e-6);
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

// Every speed the timeline allows, also far beyond what can be followed.
void TestSpeedWithoutKeepingPitch(const std::string& tone) {
  for (double wanted : {0.1, 0.5, 0.9, 2.0, 4.0, 10.0}) {
    AudioClip clip = Clip("a", tone, 0, 0, 5, wanted);
    clip.keep_pitch = false;
    const double speed = clip.speed.SpeedAt(0);
    const double length = 5 / speed;
    AudioMixer mixer;
    mixer.SetClips({clip});
    const auto out = RenderAll(mixer, length + 0.2, 997);
    const double to = std::min(length - 0.05, 8.0);
    CHECK_NEAR(Partial(out, 440 * speed, 0.05, to), 0.2828, 0.003);
    CHECK_NEAR(Rms(out, 0.05, to), 0.2828, 0.003);
    CHECK_NEAR(Rms(out, length + 0.01, length + 0.2), 0, 1e-6);
  }
}

void TestTapeHasNoFoldedSound() {
  const auto high = WritePcm("trinity_high.pcm", 4, [](double t) {
    return 0.4 * std::sin(2 * M_PI * 18000 * t);
  });
  AudioClip clip = Clip("a", high, 0, 0, 4, 2);
  clip.keep_pitch = false;
  AudioMixer mixer;
  mixer.SetClips({clip});
  // 36 kHz cannot be heard or stored; without a filter it would be 12 kHz.
  CHECK(Rms(RenderAll(mixer, 1.9), 0.1, 1.8) < 0.003);
}

void TestExtremeSpeedsStayStable(const std::string& tone) {
  for (double wanted : {0.1, 8.0, 12.0, 100.0}) {
    for (bool keep : {true, false}) {
      AudioClip clip = Clip("a", tone, 0, 0, 6, wanted);
      clip.keep_pitch = keep;
      const double speed = clip.speed.SpeedAt(0);
      const double length = 6 / speed;
      AudioMixer mixer;
      mixer.SetClips({clip});
      const auto out = RenderAll(mixer, length + 0.1);
      double peak = 0;
      for (float x : out) {
        CHECK(std::isfinite(x));
        peak = std::max(peak, double(std::abs(x)));
      }
      CHECK(peak < 0.5);
      if (keep) {
        // Heard until the end: neither too early nor cut off.
        CHECK(Rms(out, length * 0.05, length * 0.5) > 0.15);
        CHECK(Rms(out, length * 0.8, length * 0.95) > 0.15);
      }
      CHECK_NEAR(Rms(out, length + 0.005, length + 0.1), 0, 1e-6);
    }
  }
}

// Clicks far into the source are heard where the picture shows them.
void TestSoundStaysWithPicture() {
  const auto path = WritePcm("trinity_marks.pcm", 20, [](double t) {
    return std::fmod(t, 4) >= 3 && std::fmod(t, 4) < 3.05
               ? 0.8 * std::sin(2 * M_PI * 300 * t)
               : 0.0;
  });
  const std::vector<SpeedMap> speeds = {
      SpeedMap::Constant(20 * kRate, 0.1), SpeedMap::Constant(20 * kRate, 0.3),
      SpeedMap::Constant(20 * kRate, 3.0),
      SpeedMap(20 * kRate, {{0, 0.2}, {0.4, 5}, {0.7, 0.5}, {1, 10}})};
  for (const auto& speed : speeds) {
    for (bool keep : {true, false}) {
      AudioClip clip = Clip("a", path, 0, 0, 20);
      clip.speed = speed;
      clip.keep_pitch = keep;
      AudioMixer mixer;
      mixer.SetClips({clip});
      const auto out = RenderAll(mixer, speed.timeline_length() / kRate);
      for (double mark = 3; mark < 20; mark += 4) {
        const int from = int(speed.ToTimeline((mark - 1) * kRate));
        const int end = int(speed.ToTimeline((mark + 0.9) * kRate));
        int at = from;
        while (at < end && std::abs(out[at * 2]) < 0.2) ++at;
        const double late = (at - speed.ToTimeline(mark * kRate)) / kRate;
        // A twentieth of a second of the source, or of the video.
        const double slow = 1 / speed.SpeedAt(mark * kRate);
        if (std::abs(late) > 0.05 * std::max(1.0, slow)) {
          std::printf("mark %.0f at speed %.2f, keep %d: %.3f s late\n", mark,
                      1 / slow, keep, late);
          CHECK(false);
        }
      }
    }
  }
}

double BiggestStep(const std::vector<float>& x, double from, double to) {
  double step = 0;
  for (int i = int(from * kRate) + 1; i < int(to * kRate); ++i) {
    step = std::max(step, double(std::abs(x[i * 2] - x[(i - 1) * 2])));
  }
  return step;
}

void TestNoClicksInCurvesAndBlocks(const std::string& tone) {
  AudioClip clip = Clip("a", tone, 0, 0, 5);
  clip.speed = SpeedMap(5 * kRate, {{0, 0.5}, {0.5, 3}, {1, 0.4}});
  clip.keep_pitch = false;
  clip.envelope = {{0, 1}, {kRate, 0.2f}, {2 * kRate, 1}};
  const double length = clip.speed.timeline_length() / kRate;
  AudioMixer small, large;
  small.SetClips({clip});
  large.SetClips({clip});
  const auto a = RenderAll(small, length - 0.01, 64);
  const auto b = RenderAll(large, length - 0.01, 4096);
  for (size_t i = 0; i < a.size(); ++i) CHECK(a[i] == b[i]);
  // The steepest a sine of 0.4 at 3 x 440 Hz can be.
  CHECK(BiggestStep(a, 0, length - 0.02) < 0.4 * 2 * M_PI * 1320 / kRate * 1.02);
}

void TestTapeSeekMatchesPlayback(const std::string& tone) {
  AudioClip clip = Clip("a", tone, 0, 0, 5, 1.7);
  clip.keep_pitch = false;
  AudioMixer a, b;
  a.SetClips({clip});
  b.SetClips({clip});
  const auto whole = RenderAll(a, 2.5);
  std::vector<float> part(1000 * 2);
  b.Render(70001, part.data(), 1000);
  for (int i = 0; i < 2000; ++i) CHECK(part[i] == whole[140002 + i]);
}

void TestEnvelope(const std::string& tone) {
  AudioMixer mixer;
  AudioClip clip = Clip("a", tone, 1, 0, 5);
  clip.envelope = {{kRate, 1}, {2 * kRate, 0}, {3 * kRate, 0.5f}};
  mixer.SetClips({clip});
  const auto out = RenderAll(mixer, 6);
  CHECK(std::abs(Db(Rms(out, 1.2, 1.9), 0.2828)) < 0.1);
  CHECK(std::abs(Db(Rms(out, 2.49, 2.51), 0.2828 * 0.5)) < 0.5);
  // Smooth, not straight: a quarter of the way it has fallen by only 0.156.
  CHECK(std::abs(Db(Rms(out, 2.24, 2.26), 0.2828 * 0.844)) < 0.3);
  CHECK(Rms(out, 2.995, 3.005) < 0.001);
  CHECK(std::abs(Db(Rms(out, 4.2, 5.8), 0.1414)) < 0.1);
}

void TestLevelsMatchTheSettings(const std::string& tone) {
  for (float gain : {0.05f, 0.25f, 0.7f, 1.0f, 2.0f}) {
    AudioMixer mixer;
    AudioClip clip = Clip("a", tone, 0, 0, 3);
    clip.gain = gain;
    clip.group = 2;
    mixer.SetClips({clip});
    const auto out = RenderAll(mixer, 2.9);
    CHECK(std::abs(Db(Rms(out, 0.1, 2.8), 0.2828 * gain)) < 0.1);
    float levels[trinity::kGroups];
    mixer.Levels(levels);
    CHECK_NEAR(levels[2], 0.2828 * gain, 0.05);
    CHECK_NEAR(levels[0], 0, 1e-9);
  }
}

void TestDuckAmount(const std::string& tone) {
  for (float level : {0.0f, 0.1f, 0.5f, 1.0f}) {
    AudioMixer mixer;
    AudioClip music = Clip("music", tone, 0, 0, 5);
    music.role = trinity::kDucked;
    music.ducked_level = level;
    AudioClip voice = Clip("voice", tone, 2, 0, 1);
    voice.role = trinity::kLeading;
    voice.gain = 0;
    mixer.SetClips({music, voice});
    CHECK_NEAR(Rms(RenderAll(mixer, 5), 2.1, 2.9), 0.2828 * level, 0.002);
  }
}

// 0.4 at 300 % on a track at 200 %: 2.4, far over full scale.
void TestLimiterIsClean() {
  for (double frequency : {50.0, 440.0, 3000.0}) {
    const auto path = WritePcm("trinity_loud.pcm", 4, [&](double t) {
      return 0.4 * std::sin(2 * M_PI * frequency * t);
    });
    AudioMixer mixer;
    AudioClip clip = Clip("a", path, 0, 0, 4);
    clip.gain = 6;
    mixer.SetClips({clip});
    const auto out = RenderAll(mixer, 4);
    double peak = 0;
    for (float x : out) peak = std::max(peak, double(std::abs(x)));
    CHECK(peak <= trinity::Limiter::kCeiling + 1e-4);
    const double pure = Partial(out, frequency, 0.5, 3.5);
    CHECK(Db(pure, trinity::Limiter::kCeiling / std::sqrt(2)) > -0.5);
    // Overtones, which cutting off the tops would make.
    for (int n : {2, 3, 5}) CHECK(Partial(out, frequency * n, 0.5, 3.5) < pure * 0.003);
    // A steady sound stays steady.
    for (double t = 0.5; t < 3.4; t += 0.1) {
      CHECK(std::abs(Db(Rms(out, t, t + 0.1), pure)) < 0.2);
    }
  }
}

// A quiet pad under a loud drum: the pad must not jump up and down with it.
void TestLimiterDoesNotPump() {
  const auto drum = WritePcm("trinity_drum.pcm", 6, [](double t) {
    const double beat = std::fmod(t, 0.5);
    return t < 4 ? 0.95 * std::exp(-beat * 25) * std::sin(2 * M_PI * 60 * beat) : 0.0;
  });
  const auto pad = WritePcm("trinity_pad.pcm", 6, [](double t) {
    return 0.1 * std::sin(2 * M_PI * 2000 * t);
  });
  AudioMixer mixer;
  AudioClip hits = Clip("d", drum, 0, 0, 6);
  hits.gain = 1.6f;
  mixer.SetClips({hits, Clip("p", pad, 0, 0, 6)});
  const auto out = RenderAll(mixer, 6);
  double low = 1, high = 0;
  for (double t = 1; t < 3.9; t += 0.05) {
    const double level = Partial(out, 2000, t, t + 0.05);
    low = std::min(low, level);
    high = std::max(high, level);
  }
  CHECK(Db(high, low) < 3);
  // And it comes back fully.
  CHECK(std::abs(Db(Partial(out, 2000, 5.6, 5.9), 0.1 / std::sqrt(2))) < 0.3);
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
  TestSpeedWithoutKeepingPitch(tone);
  TestTapeHasNoFoldedSound();
  TestExtremeSpeedsStayStable(tone);
  TestSoundStaysWithPicture();
  TestNoClicksInCurvesAndBlocks(tone);
  TestTapeSeekMatchesPlayback(tone);
  TestEnvelope(tone);
  TestLevelsMatchTheSettings(tone);
  TestDuckAmount(tone);
  TestLimiterIsClean();
  TestLimiterDoesNotPump();
  std::printf(failures ? "mixer_test: %d checks failed\n"
                       : "mixer_test: all checks passed\n",
              failures);
  return failures ? 1 : 0;
}
