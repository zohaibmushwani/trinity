#ifndef TRINITY_ENGINE_COMPOSITOR_H_
#define TRINITY_ENGINE_COMPOSITOR_H_

#include <GLES2/gl2.h>

#include <array>
#include <string>
#include <vector>

namespace trinity {

enum class LayerKind { kMain = 0, kOverlay = 1 };
// Same order as CanvasScaleMode in TrinityModels.kt.
enum class ScaleMode { kFill = 0, kFit = 1, kBlurBackground = 2 };

// One picture to draw. Layers are drawn in order, the first at the back.
struct Layer {
  LayerKind kind = LayerKind::kMain;
  GLuint texture = 0;
  bool external = false;  // True for a SurfaceTexture fed by a video decoder.
  std::array<float, 16> texture_matrix{};  // Used only when external.
  float width = 1;  // Picture size as displayed, after rotation.
  float height = 1;

  // Placement. x and y are the centre as a share of the canvas, from the top
  // left. For kMain, scale multiplies the fitted size. For kOverlay, scale is
  // the layer width as a share of the canvas width.
  float x = 0.5f;
  float y = 0.5f;
  float scale = 1;
  float rotation = 0;  // Degrees, clockwise.
  float opacity = 1;
  float corner_radius = 0;  // Share of the canvas width. kOverlay only.

  // The rest is for kMain only.
  ScaleMode mode = ScaleMode::kFill;
  float blur = 0.65f;
  std::array<float, 3> background_top{};
  std::array<float, 3> background_bottom{};
  GLuint lut = 0;  // 512x512 look-up table, or 0.
  float filter_intensity = 0;
  float brightness = 0, contrast = 1, saturation = 1;
  float warmth = 0, vignette = 0, sharpen = 0;
  std::array<float, 3> tint{1, 1, 1};
  float filter_contrast = 1, filter_saturation = 1, filter_brightness = 0;
  int effect = 0;  // GlEffectType.ordinal.
  float effect_seconds = 0;
  // Not 0 when this layer takes over from the kMain layer just before it.
  int transition = 0;  // TransitionPreset.ordinal.
  float progress = 0;  // 0 shows only the layer before, 1 only this one.
};

// Draws a finished frame into the current framebuffer. The preview and the
// video encoder both use it, so a saved video looks like its preview.
// All calls must be made on the thread that owns the GL context.
class Compositor {
 public:
  // Returns an empty string, or what went wrong.
  std::string Init(bool support_external);
  void Release();
  void Draw(const std::vector<Layer>& layers, int width, int height);

 private:
  void DrawMain(const Layer& layer);
  void DrawPicture(const Layer& layer);
  void DrawTransition(const Layer& from, const Layer& to);
  void PrepareScenes();
  void DrawOverlay(const Layer& layer);
  void DrawVideoPass(const Layer& layer, const std::array<float, 16>& mvp,
                     bool blur_pass);
  void DrawGradient(const Layer& layer);
  void DrawQuad();

  GLuint video_[2] = {0, 0};    // Indexed by Layer::external.
  GLuint overlay_[2] = {0, 0};
  GLuint gradient_ = 0;
  GLuint transition_ = 0;
  GLuint effect_ = 0;
  GLuint blank_ = 0;
  // 0 and 1 hold the two sides of a transition, 2 the picture an effect works
  // on. Made when first needed.
  GLuint scene_textures_[3] = {0, 0, 0};
  GLuint scene_framebuffers_[3] = {0, 0, 0};
  int scene_width_ = 0;
  int scene_height_ = 0;
  float width_ = 1;
  float height_ = 1;
};

}  // namespace trinity

#endif  // TRINITY_ENGINE_COMPOSITOR_H_
