#ifndef TRINITY_ENGINE_COMPOSITOR_H_
#define TRINITY_ENGINE_COMPOSITOR_H_

#include <GLES2/gl2.h>

#include <array>
#include <map>
#include <string>
#include <vector>

namespace trinity {

enum class LayerKind { kMain = 0, kOverlay = 1 };
// Same order as CanvasScaleMode in TrinityModels.kt.
enum class ScaleMode { kFill = 0, kFit = 1, kBlurBackground = 2 };

// The last of GlEffectType and TransitionPreset that the shaders know.
constexpr int kLastEffect = 30;
constexpr int kLastTransition = 21;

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
  float highlights = 0, shadows = 0, green_pink = 0, fade = 0;
  std::array<float, 3> tint{1, 1, 1};
  float filter_contrast = 1, filter_saturation = 1, filter_brightness = 0;
  int effect = 0;  // GlEffectType.ordinal.
  float effect_seconds = 0;
  float effect_strength = 1;
  // Not 0 when this layer takes over from the kMain layer just before it.
  int transition = 0;  // TransitionPreset.ordinal.
  float progress = 0;  // 0 shows only the layer before, 1 only this one.
  // The part of the picture that is seen, for both kinds. Shares from the top
  // left: source_x = uv[0] * x + uv[1] * y + uv[4], source_y = uv[2] * x +
  // uv[3] * y + uv[5]. width and height above are the size of that part.
  std::array<float, 6> uv{1, 0, 0, 1, 0, 0};
  // A picture behind the video instead of the colours, or 0. kMain only.
  GLuint background = 0;
  float background_width = 0;
  float background_height = 0;
  // How the texture keeps its light: 0 as screens do, 1 HLG, 2 PQ.
  int transfer = 0;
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
  void DrawBackground(const Layer& layer);
  void DrawGradient(const Layer& layer);
  void DrawQuad();
  // Falls back to the plain kind 0 if a phone cannot run [kind].
  static GLuint ByKind(std::map<int, GLuint>* programs, const char* shader,
                       int kind);

  GLuint video_[2] = {0, 0};    // Indexed by Layer::external.
  GLuint overlay_[2] = {0, 0};
  GLuint gradient_ = 0;
  // By kind, linked when first needed.
  std::map<int, GLuint> transitions_;
  std::map<int, GLuint> effects_;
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
