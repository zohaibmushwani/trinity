#include "speed_map.h"

#include <algorithm>
#include <cmath>

namespace trinity {

namespace {
// Same as SLOWEST and FASTEST in SpeedLimits.kt. The points arrive as floats.
constexpr double kMinSpeed = 0.1f;
constexpr double kMaxSpeed = 100.0f;

double ClampSpeed(double speed) {
  if (!std::isfinite(speed) || speed <= 0) return 1.0;
  return std::clamp(speed, kMinSpeed, kMaxSpeed);
}
}  // namespace

SpeedMap::SpeedMap(double source_length, std::vector<SpeedPoint> points)
    : source_length_(std::max(0.0, source_length)), points_(std::move(points)) {
  if (points_.empty()) points_.push_back({0.0, 1.0});
  for (auto& p : points_) {
    p.position = std::clamp(p.position, 0.0, 1.0);
    p.speed = ClampSpeed(p.speed);
  }
  std::stable_sort(points_.begin(), points_.end(),
                   [](const SpeedPoint& a, const SpeedPoint& b) {
                     return a.position < b.position;
                   });
  if (points_.front().position > 0) {
    points_.insert(points_.begin(), {0.0, points_.front().speed});
  }
  if (points_.back().position < 1) {
    points_.push_back({1.0, points_.back().speed});
  }
  unity_ = true;
  starts_.push_back(0);
  for (size_t i = 0; i < points_.size(); ++i) {
    if (std::abs(points_[i].speed - 1.0) > 1e-6) unity_ = false;
    if (i == 0) continue;
    const double span =
        (points_[i].position - points_[i - 1].position) * source_length_;
    starts_.push_back(starts_.back() + span * 0.5 *
                                           (1.0 / points_[i - 1].speed +
                                            1.0 / points_[i].speed));
  }
  timeline_length_ = starts_.back();
}

SpeedMap SpeedMap::Constant(double source_length, double speed) {
  return SpeedMap(source_length, {{0.0, speed}, {1.0, speed}});
}

double SpeedMap::ToSource(double t) const {
  if (t <= 0) return 0;
  if (t >= timeline_length_) return source_length_;
  size_t i = 1;
  while (i + 1 < starts_.size() && t >= starts_[i]) ++i;
  const double from = points_[i - 1].position * source_length_;
  const double span = points_[i].position * source_length_ - from;
  if (span <= 0) return from;
  // Solve w0*x + k*x^2 = dt, where w is 1/speed and k is half its slope.
  const double w0 = 1.0 / points_[i - 1].speed;
  const double k = (1.0 / points_[i].speed - w0) / (2 * span);
  const double dt = t - starts_[i - 1];
  const double x =
      std::abs(k) < 1e-15
          ? dt / w0
          : 2 * dt / (w0 + std::sqrt(std::max(0.0, w0 * w0 + 4 * k * dt)));
  return from + std::clamp(x, 0.0, span);
}

double SpeedMap::ToTimeline(double s) const {
  if (s <= 0) return 0;
  if (s >= source_length_) return timeline_length_;
  size_t i = 1;
  while (i + 1 < points_.size() && s >= points_[i].position * source_length_) {
    ++i;
  }
  const double from = points_[i - 1].position * source_length_;
  const double span = points_[i].position * source_length_ - from;
  if (span <= 0) return starts_[i - 1];
  const double x = s - from;
  const double w0 = 1.0 / points_[i - 1].speed;
  const double k = (1.0 / points_[i].speed - w0) / (2 * span);
  return starts_[i - 1] + w0 * x + k * x * x;
}

double SpeedMap::SpeedAt(double s) const {
  if (source_length_ <= 0) return points_.front().speed;
  const double p = std::clamp(s / source_length_, 0.0, 1.0);
  for (size_t i = 1; i < points_.size(); ++i) {
    if (p > points_[i].position) continue;
    const double span = points_[i].position - points_[i - 1].position;
    const double u = span <= 0 ? 1.0 : (p - points_[i - 1].position) / span;
    const double w0 = 1.0 / points_[i - 1].speed;
    const double w1 = 1.0 / points_[i].speed;
    return 1.0 / (w0 + (w1 - w0) * u);
  }
  return points_.back().speed;
}

bool SpeedMap::operator==(const SpeedMap& other) const {
  if (source_length_ != other.source_length_ ||
      points_.size() != other.points_.size()) {
    return false;
  }
  for (size_t i = 0; i < points_.size(); ++i) {
    if (points_[i].position != other.points_[i].position ||
        points_[i].speed != other.points_[i].speed) {
      return false;
    }
  }
  return true;
}

}  // namespace trinity
