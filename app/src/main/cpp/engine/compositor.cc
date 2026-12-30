#include "compositor.h"

#include <GLES2/gl2ext.h>

#include <algorithm>
#include <cmath>

#include "shaders.h"

namespace trinity {

namespace {

using Matrix = std::array<float, 16>;

constexpr Matrix kFlipY = {1, 0, 0, 0, 0, -1, 0, 0, 0, 0, 1, 0, 0, 1, 0, 1};
constexpr Matrix kIdentity = {1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1};
constexpr float kQuad[] = {-1, -1, 1, -1, -1, 1, 1, 1};

// Places a unit quad: half sizes in pixels, rotated about its own centre.
Matrix Place(float half_width, float half_height, float degrees, float x,
             float y, float canvas_width, float canvas_height) {
  const float radians = -degrees * static_cast<float>(M_PI) / 180;
  const float c = std::cos(radians), s = std::sin(radians);
  const float sx = 2 / canvas_width, sy = 2 / canvas_height;
  Matrix m{};
  m[0] = c * half_width * sx;
  m[1] = s * half_width * sy;
  m[4] = -s * half_height * sx;
  m[5] = c * half_height * sy;
  m[10] = 1;
  m[12] = x * 2 - 1;
  m[13] = 1 - y * 2;
  m[15] = 1;
  return m;
}

GLuint Compile(GLenum type, const std::string& source, std::string* error) {
  const GLuint shader = glCreateShader(type);
  const char* text = source.c_str();
  glShaderSource(shader, 1, &text, nullptr);
  glCompileShader(shader);
  GLint ok = 0;
  glGetShaderiv(shader, GL_COMPILE_STATUS, &ok);
  if (ok) return shader;
  char log[1024] = "";
  glGetShaderInfoLog(shader, sizeof(log), nullptr, log);
  *error = std::string("shader: ") + log;
  glDeleteShader(shader);
  return 0;
}

GLuint Link(const std::string& fragment, std::string* error) {
  const GLuint vs = Compile(GL_VERTEX_SHADER, kVertexShader, error);
  const GLuint fs = vs ? Compile(GL_FRAGMENT_SHADER, fragment, error) : 0;
  if (!fs) {
    if (vs) glDeleteShader(vs);
    return 0;
  }
  const GLuint program = glCreateProgram();
  glAttachShader(program, vs);
  glAttachShader(program, fs);
  glBindAttribLocation(program, 0, "aPosition");
  glLinkProgram(program);
  glDeleteShader(vs);
  glDeleteShader(fs);
  GLint ok = 0;
  glGetProgramiv(program, GL_LINK_STATUS, &ok);
  if (ok) return program;
  char log[1024] = "";
  glGetProgramInfoLog(program, sizeof(log), nullptr, log);
  *error = std::string("program: ") + log;
  glDeleteProgram(program);
  return 0;
}

std::string Fragment(const char* body, bool external) {
  return std::string(external ? kExternalHeader : "") + kPrecision +
         (external ? kExternalSampler : kFlatSampler) + kReadPicture + body;
}

std::string OfKind(const char* body, int kind) {
  return "#define KIND " + std::to_string(kind) + "\n" + kPrecision + body;
}

void Set(GLuint program, const char* name, float value) {
  glUniform1f(glGetUniformLocation(program, name), value);
}

void Set(GLuint program, const char* name, const std::array<float, 3>& v) {
  glUniform3f(glGetUniformLocation(program, name), v[0], v[1], v[2]);
}

void Set(GLuint program, const char* name, const Matrix& m) {
  glUniformMatrix4fv(glGetUniformLocation(program, name), 1, GL_FALSE,
                     m.data());
}

Matrix Multiply(const Matrix& a, const Matrix& b) {
  Matrix out{};
  for (int column = 0; column < 4; ++column) {
    for (int row = 0; row < 4; ++row) {
      for (int i = 0; i < 4; ++i) {
        out[column * 4 + row] += a[i * 4 + row] * b[column * 4 + i];
      }
    }
  }
  return out;
}

// Layer::uv counts y down, a quad and a SurfaceTexture count it up.
Matrix PartOf(const std::array<float, 6>& uv) {
  Matrix m = kIdentity;
  m[0] = uv[0];
  m[1] = -uv[2];
  m[4] = -uv[1];
  m[5] = uv[3];
  m[12] = uv[1] + uv[4];
  m[13] = 1 - uv[3] - uv[5];
  return m;
}

void BindPicture(GLuint program, const Layer& layer) {
  glActiveTexture(GL_TEXTURE0);
  glBindTexture(layer.external ? GL_TEXTURE_EXTERNAL_OES : GL_TEXTURE_2D,
                layer.texture);
  glUniform1i(glGetUniformLocation(program, "uTexture"), 0);
  Set(program, "uTransfer", static_cast<float>(layer.transfer));
  Set(program, "uTexMatrix",
      Multiply(layer.external ? layer.texture_matrix : kFlipY,
               PartOf(layer.uv)));
}

}  // namespace

GLuint Compositor::ByKind(std::map<int, GLuint>* programs, const char* shader,
                          int kind) {
  const auto known = programs->find(kind);
  if (known != programs->end()) return known->second;
  std::string error;
  const GLuint program = Link(OfKind(shader, kind), &error);
  // Kept by its own number, so that it is not tried again for every picture.
  if (!program) return (*programs)[kind] = Link(OfKind(shader, 0), &error);
  return (*programs)[kind] = program;
}

std::string Compositor::Init(bool support_external) {
  std::string error;
  for (int external = 0; external <= (support_external ? 1 : 0); ++external) {
    video_[external] = Link(Fragment(kVideoShader, external), &error);
    if (!video_[external]) break;
    overlay_[external] = Link(Fragment(kOverlayShader, external), &error);
    if (!overlay_[external]) break;
  }
  if (error.empty()) {
    gradient_ = Link(std::string(kPrecision) + kGradientShader, &error);
  }
  if (error.empty()) transitions_[0] = Link(OfKind(kTransitionShader, 0), &error);
  if (error.empty()) effects_[0] = Link(OfKind(kEffectShader, 0), &error);
  if (!error.empty()) {
    Release();
    return error;
  }
  const uint8_t white[4] = {255, 255, 255, 255};
  glGenTextures(1, &blank_);
  glBindTexture(GL_TEXTURE_2D, blank_);
  glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
  glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
  glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, 1, 1, 0, GL_RGBA, GL_UNSIGNED_BYTE,
               white);
  return "";
}

void Compositor::Release() {
  for (GLuint* program : {&video_[0], &video_[1], &overlay_[0], &overlay_[1],
                          &gradient_}) {
    if (*program) glDeleteProgram(*program);
    *program = 0;
  }
  for (auto* programs : {&transitions_, &effects_}) {
    for (const auto& [kind, program] : *programs) glDeleteProgram(program);
    programs->clear();
  }
  if (blank_) glDeleteTextures(1, &blank_);
  blank_ = 0;
  if (scene_textures_[0]) {
    glDeleteFramebuffers(3, scene_framebuffers_);
    glDeleteTextures(3, scene_textures_);
  }
  for (GLuint& texture : scene_textures_) texture = 0;
  scene_width_ = scene_height_ = 0;
}

void Compositor::Draw(const std::vector<Layer>& layers, int width,
                      int height) {
  width_ = std::max(1, width);
  height_ = std::max(1, height);
  glViewport(0, 0, width, height);
  glDisable(GL_DEPTH_TEST);
  glDisable(GL_SCISSOR_TEST);
  glClearColor(0, 0, 0, 1);
  glClear(GL_COLOR_BUFFER_BIT);
  glEnable(GL_BLEND);
  glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
  for (size_t i = 0; i < layers.size(); ++i) {
    const Layer& layer = layers[i];
    if (!layer.texture) continue;
    if (layer.kind == LayerKind::kMain) {
      const Layer* next = i + 1 < layers.size() ? &layers[i + 1] : nullptr;
      if (next && next->kind == LayerKind::kMain && next->transition &&
          next->texture) {
        DrawTransition(layer, *next);
        ++i;
      } else {
        DrawMain(layer);
      }
    } else {
      DrawOverlay(layer);
    }
  }
}

// An effect or a vignette needs the whole main picture first.
void Compositor::DrawMain(const Layer& layer) {
  if (layer.effect == 0 && layer.vignette <= 0.005f) {
    DrawPicture(layer);
    return;
  }
  GLint target = 0;
  glGetIntegerv(GL_FRAMEBUFFER_BINDING, &target);
  PrepareScenes();
  glBindFramebuffer(GL_FRAMEBUFFER, scene_framebuffers_[2]);
  glClear(GL_COLOR_BUFFER_BIT);
  DrawPicture(layer);
  glBindFramebuffer(GL_FRAMEBUFFER, static_cast<GLuint>(target));
  const GLuint program = ByKind(&effects_, kEffectShader, layer.effect);
  glUseProgram(program);
  glActiveTexture(GL_TEXTURE0);
  glBindTexture(GL_TEXTURE_2D, scene_textures_[2]);
  glUniform1i(glGetUniformLocation(program, "uTexture"), 0);
  Set(program, "uTime", layer.effect_seconds);
  Set(program, "uStrength", std::clamp(layer.effect_strength, 0.0f, 1.0f));
  Set(program, "uAspect", width_ / height_);
  Set(program, "uVignette", layer.vignette);
  Set(program, "uMvpMatrix", kIdentity);
  Set(program, "uTexMatrix", kIdentity);
  DrawQuad();
}

void Compositor::DrawPicture(const Layer& layer) {
  const float w = std::max(1.0f, layer.width);
  const float h = std::max(1.0f, layer.height);
  const float fill = std::max(width_ / w, height_ / h);
  const float fit = std::min(width_ / w, height_ / h);
  if (layer.mode == ScaleMode::kBlurBackground) {
    DrawVideoPass(layer,
                  Place(w * fill / 2, h * fill / 2, 0, 0.5f, 0.5f, width_,
                        height_),
                  true);
  } else if (layer.background && layer.background_width > 0 &&
             layer.background_height > 0) {
    DrawBackground(layer);
  } else {
    DrawGradient(layer);
  }
  const float scale = (layer.mode == ScaleMode::kFill ? fill : fit) *
                      std::clamp(layer.scale, 0.05f, 10.0f);
  DrawVideoPass(layer,
                Place(w * scale / 2, h * scale / 2, layer.rotation, layer.x,
                      layer.y, width_, height_),
                false);
}

void Compositor::PrepareScenes() {
  const int width = static_cast<int>(width_);
  const int height = static_cast<int>(height_);
  if (!scene_textures_[0]) {
    glGenTextures(3, scene_textures_);
    glGenFramebuffers(3, scene_framebuffers_);
  }
  if (width == scene_width_ && height == scene_height_) return;
  scene_width_ = width;
  scene_height_ = height;
  glActiveTexture(GL_TEXTURE0);
  for (int i = 0; i < 3; ++i) {
    glBindTexture(GL_TEXTURE_2D, scene_textures_[i]);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, width, height, 0, GL_RGBA,
                 GL_UNSIGNED_BYTE, nullptr);
    glBindFramebuffer(GL_FRAMEBUFFER, scene_framebuffers_[i]);
    glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D,
                           scene_textures_[i], 0);
  }
}

// Each side is drawn whole, with its own background, before the two are mixed.
void Compositor::DrawTransition(const Layer& from, const Layer& to) {
  GLint target = 0;
  glGetIntegerv(GL_FRAMEBUFFER_BINDING, &target);
  PrepareScenes();
  const Layer* sides[] = {&from, &to};
  for (int i = 0; i < 2; ++i) {
    glBindFramebuffer(GL_FRAMEBUFFER, scene_framebuffers_[i]);
    glClear(GL_COLOR_BUFFER_BIT);
    DrawMain(*sides[i]);
  }
  glBindFramebuffer(GL_FRAMEBUFFER, static_cast<GLuint>(target));
  const GLuint program = ByKind(&transitions_, kTransitionShader, to.transition);
  glUseProgram(program);
  for (int i = 0; i < 2; ++i) {
    glActiveTexture(GL_TEXTURE0 + i);
    glBindTexture(GL_TEXTURE_2D, scene_textures_[i]);
  }
  glUniform1i(glGetUniformLocation(program, "uFrom"), 0);
  glUniform1i(glGetUniformLocation(program, "uTo"), 1);
  Set(program, "uProgress", std::clamp(to.progress, 0.0f, 1.0f));
  Set(program, "uAspect", width_ / height_);
  Set(program, "uMvpMatrix", kIdentity);
  Set(program, "uTexMatrix", kIdentity);
  DrawQuad();
}

void Compositor::DrawBackground(const Layer& layer) {
  Layer picture;
  picture.kind = LayerKind::kOverlay;
  picture.texture = layer.background;
  picture.width = layer.background_width;
  picture.height = layer.background_height;
  // Overlays are measured by their width; this one covers the canvas.
  picture.scale = std::max(1.0f, height_ / width_ * picture.width / picture.height);
  DrawOverlay(picture);
}

void Compositor::DrawGradient(const Layer& layer) {
  glUseProgram(gradient_);
  Set(gradient_, "uMvpMatrix",
      Place(width_ / 2, height_ / 2, 0, 0.5f, 0.5f, width_, height_));
  Set(gradient_, "uTexMatrix", kFlipY);
  Set(gradient_, "uColorTop", layer.background_top);
  Set(gradient_, "uColorBottom", layer.background_bottom);
  DrawQuad();
}

void Compositor::DrawVideoPass(const Layer& layer, const Matrix& mvp,
                               bool blur_pass) {
  const GLuint program = video_[layer.external];
  if (!program) return;
  glUseProgram(program);
  BindPicture(program, layer);
  glActiveTexture(GL_TEXTURE1);
  glBindTexture(GL_TEXTURE_2D, layer.lut ? layer.lut : blank_);
  glUniform1i(glGetUniformLocation(program, "uLutTexture"), 1);
  Set(program, "uMvpMatrix", mvp);
  Set(program, "uHasLut", layer.lut ? 1.0f : 0.0f);
  Set(program, "uFilterIntensity", layer.filter_intensity);
  Set(program, "uBrightness", layer.brightness);
  Set(program, "uContrast", layer.contrast);
  Set(program, "uSaturation", layer.saturation);
  Set(program, "uWarmth", layer.warmth);
  Set(program, "uSharpen", layer.sharpen);
  Set(program, "uHighlights", layer.highlights);
  Set(program, "uShadows", layer.shadows);
  Set(program, "uGreenPink", layer.green_pink);
  Set(program, "uFade", layer.fade);
  Set(program, "uFallbackTint", layer.tint);
  Set(program, "uFallbackContrast", layer.filter_contrast);
  Set(program, "uFallbackSaturation", layer.filter_saturation);
  Set(program, "uFallbackBrightness", layer.filter_brightness);
  Set(program, "uOpacity",
      blur_pass ? 1.0f : std::clamp(layer.opacity, 0.0f, 1.0f));
  Set(program, "uIsBlurPass", blur_pass ? 1.0f : 0.0f);
  Set(program, "uBlurRadius",
      2.5f + std::clamp(layer.blur, 0.1f, 1.0f) * 11.0f);
  glUniform2f(glGetUniformLocation(program, "uTexelSize"), 1 / layer.width,
              1 / layer.height);
  DrawQuad();
}

void Compositor::DrawOverlay(const Layer& layer) {
  const GLuint program = overlay_[layer.external];
  if (!program || layer.width <= 0 || layer.height <= 0) return;
  const float w = width_ * layer.scale;
  const float h = w * layer.height / layer.width;
  glUseProgram(program);
  BindPicture(program, layer);
  Set(program, "uMvpMatrix",
      Place(w / 2, h / 2, layer.rotation, layer.x, layer.y, width_, height_));
  Set(program, "uOpacity", std::clamp(layer.opacity, 0.0f, 1.0f));
  glUniform2f(glGetUniformLocation(program, "uSize"), w, h);
  Set(program, "uRadius",
      std::min(layer.corner_radius * width_, std::min(w, h) / 2));
  DrawQuad();
}

void Compositor::DrawQuad() {
  glBindBuffer(GL_ARRAY_BUFFER, 0);
  glEnableVertexAttribArray(0);
  glVertexAttribPointer(0, 2, GL_FLOAT, GL_FALSE, 0, kQuad);
  glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
  glDisableVertexAttribArray(0);
}

}  // namespace trinity
