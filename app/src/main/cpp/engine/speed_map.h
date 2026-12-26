#ifndef TRINITY_ENGINE_SPEED_MAP_H_
#define TRINITY_ENGINE_SPEED_MAP_H_

#include <vector>

namespace trinity {

// A point on a speed curve. `position` is the share of the source already
// played (0..1). `speed` is the playback rate there.
struct SpeedPoint {
  double position;
  double speed;
};

// Converts between time on the timeline and time in the source for one clip.
//
// The curve is linear in 1/speed between points, which is the same rule that
// MediaClip.effectiveDurationMs and ClipTimeMap.kt use, so a clip always ends
// exactly where the timeline says it does.
class SpeedMap {
 public:
  // Units are up to the caller: the mixer uses frames, tests use seconds.
  SpeedMap(double source_length, std::vector<SpeedPoint> points);
  static SpeedMap Constant(double source_length, double speed);

  double source_length() const { return source_length_; }
  double timeline_length() const { return timeline_length_; }
  bool is_unity() const { return unity_; }

  double ToSource(double timeline_offset) const;
  double ToTimeline(double source_offset) const;
  double SpeedAt(double source_offset) const;

  bool operator==(const SpeedMap& other) const;

 private:
  double source_length_;
  double timeline_length_ = 0;
  bool unity_ = false;
  std::vector<SpeedPoint> points_;
  std::vector<double> starts_;  // Timeline time at which each point is reached.
};

}  // namespace trinity

#endif  // TRINITY_ENGINE_SPEED_MAP_H_
