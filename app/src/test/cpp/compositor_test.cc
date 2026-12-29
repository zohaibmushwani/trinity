// Host tests for the picture compositor. They draw off screen with Mesa.
#define EGL_EGLEXT_PROTOTYPES
#include <EGL/egl.h>
#include <EGL/eglext.h>

#include <cmath>
#include <cstdio>
#include <cstdlib>
#include <functional>
#include <vector>

#include "../../main/cpp/engine/compositor.h"

using trinity::Compositor;
using trinity::Layer;
using trinity::LayerKind;
using trinity::ScaleMode;

namespace {

constexpr int kWidth = 90;
constexpr int kHeight = 160;
int failures = 0;

struct Pixel {
  int r, g, b, a;
};

void Expect(const char* what, Pixel got, int r, int g, int b,
            int tolerance = 3) {
  if (std::abs(got.r - r) > tolerance || std::abs(got.g - g) > tolerance ||
      std::abs(got.b - b) > tolerance || got.a != 255) {
    ++failures;
    std::printf("FAILED %s: got %d,%d,%d,%d expected %d,%d,%d\n", what, got.r,
                got.g, got.b, got.a, r, g, b);
  }
}

bool SetUpGl() {
  const EGLDisplay display = eglGetPlatformDisplay(
      EGL_PLATFORM_SURFACELESS_MESA, EGL_DEFAULT_DISPLAY, nullptr);
  if (!eglInitialize(display, nullptr, nullptr)) return false;
  eglBindAPI(EGL_OPENGL_ES_API);
  const EGLint config_attributes[] = {EGL_SURFACE_TYPE, EGL_PBUFFER_BIT,
                                      EGL_RENDERABLE_TYPE, EGL_OPENGL_ES2_BIT,
                                      EGL_NONE};
  EGLConfig config;
  EGLint count = 0;
  eglChooseConfig(display, config_attributes, &config, 1, &count);
  const EGLint context_attributes[] = {EGL_CONTEXT_CLIENT_VERSION, 2, EGL_NONE};
  const EGLContext context =
      eglCreateContext(display, config, EGL_NO_CONTEXT, context_attributes);
  if (!eglMakeCurrent(display, EGL_NO_SURFACE, EGL_NO_SURFACE, context)) {
    return false;
  }
  GLuint texture, framebuffer;
  glGenTextures(1, &texture);
  glBindTexture(GL_TEXTURE_2D, texture);
  glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, kWidth, kHeight, 0, GL_RGBA,
               GL_UNSIGNED_BYTE, nullptr);
  glGenFramebuffers(1, &framebuffer);
  glBindFramebuffer(GL_FRAMEBUFFER, framebuffer);
  glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D,
                         texture, 0);
  return glCheckFramebufferStatus(GL_FRAMEBUFFER) == GL_FRAMEBUFFER_COMPLETE;
}

// Makes a picture whose first row is the top, as an Android Bitmap is.
GLuint Picture(int width, int height,
               const std::function<Pixel(int x, int y)>& color) {
  std::vector<uint8_t> data;
  for (int y = 0; y < height; ++y) {
    for (int x = 0; x < width; ++x) {
      const Pixel p = color(x, y);
      for (int v : {p.r, p.g, p.b, p.a}) data.push_back(uint8_t(v));
    }
  }
  GLuint texture;
  glGenTextures(1, &texture);
  glBindTexture(GL_TEXTURE_2D, texture);
  glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
  glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
  glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
  glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
  glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, width, height, 0, GL_RGBA,
               GL_UNSIGNED_BYTE, data.data());
  return texture;
}

GLuint Solid(int width, int height, Pixel p) {
  return Picture(width, height, [p](int, int) { return p; });
}

// x and y are shares of the canvas from the top left.
Pixel At(float x, float y) {
  uint8_t p[4];
  glReadPixels(int(x * kWidth), int((1 - y) * kHeight), 1, 1, GL_RGBA,
               GL_UNSIGNED_BYTE, p);
  return {p[0], p[1], p[2], p[3]};
}

Layer Main(GLuint texture, float width, float height,
           ScaleMode mode = ScaleMode::kFill) {
  Layer layer;
  layer.texture = texture;
  layer.width = width;
  layer.height = height;
  layer.mode = mode;
  return layer;
}

Layer Overlay(GLuint texture, float x, float y, float scale) {
  Layer layer;
  layer.kind = LayerKind::kOverlay;
  layer.texture = texture;
  layer.width = 10;
  layer.height = 10;
  layer.x = x;
  layer.y = y;
  layer.scale = scale;
  return layer;
}

}  // namespace

int main() {
  if (!SetUpGl()) {
    std::printf("compositor_test: no GL on this machine\n");
    return 2;
  }
  Compositor compositor;
  const std::string error = compositor.Init(true);
  if (!error.empty()) {
    std::printf("FAILED to start: %s\n", error.c_str());
    return 1;
  }
  const auto draw = [&](std::vector<Layer> layers) {
    compositor.Draw(layers, kWidth, kHeight);
  };
  const GLuint red = Solid(10, 10, {200, 20, 20, 255});
  const GLuint green = Solid(10, 10, {20, 200, 20, 255});
  const GLuint top_blue = Picture(10, 20, [](int, int y) {
    return y < 10 ? Pixel{0, 0, 255, 255} : Pixel{255, 255, 0, 255};
  });

  draw({});
  Expect("empty project is black", At(0.5, 0.5), 0, 0, 0);

  draw({Main(red, 100, 100)});
  Expect("fill covers the canvas", At(0.02, 0.02), 200, 20, 20);

  Layer fit = Main(red, 160, 90, ScaleMode::kFit);
  fit.background_top = {1, 1, 1};
  fit.background_bottom = {0, 0, 1};
  draw({fit});
  Expect("fit shows the picture", At(0.5, 0.5), 200, 20, 20);
  Expect("fit shows background at top", At(0.5, 0.01), 254, 254, 255, 5);
  Expect("fit shows background at bottom", At(0.5, 0.99), 2, 2, 255, 5);

  draw({Main(top_blue, 90, 160)});
  Expect("picture is the right way up", At(0.5, 0.1), 0, 0, 255);
  Expect("picture is the right way up", At(0.5, 0.9), 255, 255, 0);

  Layer turned = Main(top_blue, 90, 160);
  turned.rotation = 180;
  draw({turned});
  Expect("180 degree turn", At(0.5, 0.1), 255, 255, 0);
  turned.rotation = 90;
  turned.scale = 2;
  draw({turned});
  Expect("90 degrees is clockwise", At(0.95, 0.5), 0, 0, 255);

  draw({Main(red, 9, 16), Overlay(green, 0.25, 0.25, 0.2)});
  Expect("overlay is placed from the top left", At(0.25, 0.25), 20, 200, 20);
  Expect("overlay does not spread", At(0.5, 0.25), 200, 20, 20);
  Expect("overlay does not spread", At(0.25, 0.75), 200, 20, 20);

  draw({Main(red, 9, 16), Overlay(green, 0.5, 0.5, 0.4),
        Overlay(red, 0.5, 0.5, 0.2)});
  Expect("last layer is on top", At(0.5, 0.5), 200, 20, 20);
  Expect("lower layer shows around it", At(0.34, 0.5), 20, 200, 20);

  Layer half = Overlay(green, 0.5, 0.5, 0.4);
  half.opacity = 0.5f;
  draw({Main(red, 9, 16), half});
  Expect("half see-through", At(0.5, 0.5), 110, 110, 20);

  Layer round = Overlay(green, 0.5, 0.5, 0.8);
  round.corner_radius = 0.4f;
  draw({Main(red, 9, 16), round});
  Expect("rounded corner is cut", At(0.13, 0.295), 200, 20, 20);
  Expect("rounded middle is kept", At(0.5, 0.5), 20, 200, 20);

  // White text at half cover: premultiplied, as Android draws it.
  draw({Main(red, 9, 16),
        Overlay(Solid(4, 4, {128, 128, 128, 128}), 0.5, 0.5, 0.4)});
  Expect("soft text edges are not dark", At(0.5, 0.5), 227, 138, 138);

  // A look-up table that swaps red and blue.
  const GLuint lut = Picture(512, 512, [](int x, int y) {
    const int blue = (y / 64) * 8 + x / 64;
    return Pixel{blue * 255 / 63, (y % 64) * 255 / 63, (x % 64) * 255 / 63,
                 255};
  });
  Layer filtered = Main(red, 9, 16);
  filtered.lut = lut;
  filtered.filter_intensity = 1;
  draw({filtered});
  Expect("filter is applied", At(0.5, 0.5), 20, 20, 200, 5);
  filtered.filter_intensity = 0;
  draw({filtered});
  Expect("filter at zero changes nothing", At(0.5, 0.5), 200, 20, 20);

  Layer bright = Main(red, 9, 16);
  bright.brightness = 0.2f;
  draw({bright});
  Expect("brightness", At(0.5, 0.5), 251, 71, 71);

  Layer blurred = Main(red, 160, 90, ScaleMode::kBlurBackground);
  draw({blurred});
  const Pixel background = At(0.5, 0.05);
  if (background.r < 60 || background.r > 180 || background.g > 30) {
    ++failures;
    std::printf("FAILED blurred background: %d,%d,%d\n", background.r,
                background.g, background.b);
  }
  Expect("blur keeps the picture sharp", At(0.5, 0.5), 200, 20, 20);

  for (int effect = 0; effect <= 15; ++effect) {
    Layer layer = Main(top_blue, 90, 160);
    layer.effect = effect;
    layer.effect_seconds = 1.3f;
    draw({layer});
    const Pixel p = At(0.5, 0.1);
    if (p.r + p.g + p.b < 60) {
      ++failures;
      std::printf("FAILED effect %d is black\n", effect);
    }
  }
  // Effects cover the whole frame, background included, and stay upright.
  Layer wide = Main(red, 160, 90, ScaleMode::kFit);
  wide.background_top = wide.background_bottom = {0, 0, 0};
  wide.effect = 2;  // Two copies, one above the other.
  draw({wide});
  Expect("split fills the top half", At(0.5, 0.25), 200, 20, 20);
  Expect("split fills the bottom half", At(0.5, 0.75), 200, 20, 20);
  Layer halves = Main(top_blue, 90, 160);
  halves.effect = 2;
  draw({halves});
  Expect("each copy is upright", At(0.5, 0.1), 0, 0, 255);
  Expect("each copy is upright", At(0.5, 0.4), 255, 255, 0);
  Expect("each copy is upright", At(0.5, 0.6), 0, 0, 255);
  Expect("each copy is upright", At(0.5, 0.9), 255, 255, 0);
  Layer dark = Main(red, 160, 90, ScaleMode::kFit);
  dark.background_top = dark.background_bottom = {0, 1, 0};
  dark.vignette = 1;
  draw({dark});
  if (At(0.02, 0.02).g > 120) {
    ++failures;
    std::printf("FAILED vignette reaches the corners of the frame\n");
  }

  // Each transition starts with only the first picture and ends with only the
  // second. Backgrounds belong to their picture.
  Layer to = Main(top_blue, 90, 160);
  for (int kind = 1; kind <= 9; ++kind) {
    to.transition = kind;
    to.progress = 0;
    draw({Main(red, 9, 16), to});
    Expect("transition starts", At(0.5, 0.1), 200, 20, 20);
    Expect("transition starts at the edge", At(0.98, 0.98), 200, 20, 20);
    Expect("transition starts at the edge", At(0.02, 0.02), 200, 20, 20);
    to.progress = 1;
    draw({Main(red, 9, 16), to});
    Expect("transition ends", At(0.5, 0.1), 0, 0, 255);
    Expect("transition ends at the edge", At(0.98, 0.98), 255, 255, 0);
    Expect("transition ends at the edge", At(0.02, 0.02), 0, 0, 255);
  }
  to.progress = 0.5f;
  const auto halfway = [&](int kind) {
    to.transition = kind;
    draw({Main(red, 9, 16), to});
  };
  halfway(1);
  Expect("fade is black in the middle", At(0.5, 0.5), 0, 0, 0);
  halfway(2);
  Expect("dissolve mixes evenly", At(0.5, 0.1), 100, 10, 138);
  halfway(3);
  Expect("slide pushes to the left", At(0.25, 0.1), 200, 20, 20);
  Expect("slide comes from the right", At(0.75, 0.1), 0, 0, 255);
  halfway(5);
  Expect("flash is white in the middle", At(0.5, 0.5), 255, 255, 255);
  halfway(6);
  Expect("slide up pushes up", At(0.5, 0.25), 200, 20, 20);
  Expect("slide up comes from below", At(0.5, 0.6), 0, 0, 255);
  halfway(7);
  Expect("wipe starts at the left", At(0.1, 0.1), 0, 0, 255);
  Expect("wipe ends at the right", At(0.9, 0.1), 200, 20, 20);
  halfway(8);
  Expect("circle opens in the middle", At(0.5, 0.45), 0, 0, 255);
  Expect("circle leaves the corners", At(0.05, 0.02), 200, 20, 20);
  to.transition = 2;
  draw({Main(0, 9, 16), to});
  Expect("without the first picture the second is whole", At(0.5, 0.1), 0, 0,
         255);
  draw({Main(red, 9, 16), to, Overlay(green, 0.5, 0.5, 0.2)});
  Expect("text stays on top", At(0.5, 0.5), 20, 200, 20);

  if (const GLenum gl_error = glGetError(); gl_error != GL_NO_ERROR) {
    ++failures;
    std::printf("FAILED GL error 0x%x\n", gl_error);
  }
  compositor.Release();
  std::printf(failures ? "compositor_test: %d checks failed\n"
                       : "compositor_test: all checks passed\n",
              failures);
  return failures ? 1 : 0;
}
