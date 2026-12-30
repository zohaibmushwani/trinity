// Host tests for the picture compositor. They draw off screen with Mesa.
#include <algorithm>
#include <cmath>
#include <cstdio>
#include <cstdlib>
#include <vector>

#include "../../main/cpp/engine/compositor.h"
#include "host_gl.h"

using trinity::Compositor;
using trinity::Layer;
using trinity::LayerKind;
using trinity::ScaleMode;

namespace {

constexpr int kWidth = 90;
constexpr int kHeight = 160;
int failures = 0;

void Expect(const char* what, Pixel got, int r, int g, int b,
            int tolerance = 3) {
  if (std::abs(got.r - r) > tolerance || std::abs(got.g - g) > tolerance ||
      std::abs(got.b - b) > tolerance || got.a != 255) {
    ++failures;
    std::printf("FAILED %s: got %d,%d,%d,%d expected %d,%d,%d\n", what, got.r,
                got.g, got.b, got.a, r, g, b);
  }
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
  if (!SetUpGl(kWidth, kHeight)) {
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

  // The live camera draws from a texture whose first row is the lowest, and
  // the front camera's sides are swapped.
  const GLuint corner = Picture(10, 20, [](int x, int y) {
    return x < 5 && y < 10 ? Pixel{0, 0, 255, 255} : Pixel{255, 255, 0, 255};
  });
  Layer live = Main(corner, 90, 160);
  live.uv = {1, 0, 0, -1, 0, 1};
  draw({live});
  Expect("the live picture stands upright", At(0.2, 0.8), 0, 0, 255);
  Expect("the live picture stands upright", At(0.2, 0.2), 255, 255, 0);
  live.uv = {-1, 0, 0, -1, 1, 1};
  draw({live});
  Expect("the front camera is a mirror", At(0.8, 0.8), 0, 0, 255);
  Expect("the front camera is a mirror", At(0.2, 0.8), 255, 255, 0);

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

  // The other dials, on the greys of a picture.
  const auto grey = [&](int light, float highlights, float shadows, float fade) {
    Layer layer = Main(Solid(4, 4, {light, light, light, 255}), 9, 16);
    layer.highlights = highlights;
    layer.shadows = shadows;
    layer.fade = fade;
    draw({layer});
    return At(0.5, 0.5).r;
  };
  const auto check = [&](const char* what, bool ok) {
    if (ok) return;
    ++failures;
    std::printf("FAILED %s\n", what);
  };
  check("no dial changes nothing", std::abs(grey(100, 0, 0, 0) - 100) <= 1);
  check("shadows get lighter", grey(60, 0, 0.5f, 0) > 85);
  check("shadows get darker", grey(60, 0, -0.5f, 0) < 40);
  check("shadows leave bright parts", std::abs(grey(230, 0, 0.5f, 0) - 230) < 6);
  check("highlights get darker", grey(200, -0.5f, 0, 0) < 180);
  check("highlights leave dark parts", std::abs(grey(30, 0.5f, 0, 0) - 30) < 5);
  check("fade lifts black", grey(0, 0, 0, 1) > 40);
  int last = -1;
  for (int light = 0; light <= 255; light += 15) {
    const int now = grey(light, -0.5f, -0.5f, 0);
    check("darker stays darker", now >= last);
    last = now;
  }
  Layer pinker = Main(Solid(4, 4, {120, 120, 120, 255}), 9, 16);
  pinker.green_pink = 0.5f;
  draw({pinker});
  Expect("pinker", At(0.5, 0.5), 126, 105, 126);
  pinker.green_pink = -0.5f;
  draw({pinker});
  Expect("greener", At(0.5, 0.5), 114, 135, 114);

  Layer blurred = Main(red, 160, 90, ScaleMode::kBlurBackground);
  draw({blurred});
  const Pixel background = At(0.5, 0.05);
  if (background.r < 60 || background.r > 180 || background.g > 30) {
    ++failures;
    std::printf("FAILED blurred background: %d,%d,%d\n", background.r,
                background.g, background.b);
  }
  Expect("blur keeps the picture sharp", At(0.5, 0.5), 200, 20, 20);

  // A picture with detail everywhere, to see what an effect changes.
  const GLuint busy = Picture(160, 160, [](int x, int y) {
    const bool light = (x / 10 + y / 10) % 2 == 0;
    return Pixel{static_cast<unsigned char>(light ? 220 : 40 + x / 2),
                 static_cast<unsigned char>(60 + y),
                 static_cast<unsigned char>(light ? 90 : 200), 255};
  });
  // How much of the frame differs from the picture without the effect.
  const auto changed = [&](int effect, float seconds, float strength) {
    Layer layer = Main(busy, 160, 160);
    draw({layer});
    std::vector<Pixel> before;
    for (int i = 0; i < 400; ++i) before.push_back(At((i % 20 + 0.5) / 20, (i / 20 + 0.5) / 20));
    layer.effect = effect;
    layer.effect_seconds = seconds;
    layer.effect_strength = strength;
    draw({layer});
    int different = 0;
    for (int i = 0; i < 400; ++i) {
      const Pixel p = At((i % 20 + 0.5) / 20, (i / 20 + 0.5) / 20);
      const Pixel& q = before[i];
      if (std::abs(p.r - q.r) + std::abs(p.g - q.g) + std::abs(p.b - q.b) > 6) ++different;
    }
    return different;
  };
  // Copies and mirrors are either there or not.
  const auto has_strength = [](int effect) {
    return !((effect >= 2 && effect <= 6) || effect == 21 || effect == 22);
  };
  for (int effect = 0; effect <= trinity::kLastEffect; ++effect) {
    Layer layer = Main(top_blue, 90, 160);
    layer.effect = effect;
    layer.effect_seconds = 1.3f;
    draw({layer});
    const Pixel p = At(0.5, 0.1);
    if (p.r + p.g + p.b < 25) {
      ++failures;
      std::printf("FAILED effect %d is black\n", effect);
    }
    int most = 0;
    for (const float seconds : {0.1f, 0.4f, 1.3f}) most = std::max(most, changed(effect, seconds, 1));
    if ((most >= 8) != (effect > 0)) {
      ++failures;
      std::printf("FAILED effect %d changes %d of 400 points\n", effect, most);
    }
    // Three cells of black and white stay three cells. Pixels are never gone.
    if (has_strength(effect) && effect != 7 && effect != 20 && changed(effect, 0.4f, 0) > 0) {
      ++failures;
      std::printf("FAILED effect %d at strength 0 still shows\n", effect);
    }
  }
  if (changed(20, 0, 0) >= changed(20, 0, 1)) {
    ++failures;
    std::printf("FAILED pixels do not grow with the strength\n");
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

  // Only a part of a picture is seen. Four corners, four colours.
  const GLuint corners = Picture(20, 20, [](int x, int y) {
    if (y < 10) return x < 10 ? Pixel{255, 0, 0, 255} : Pixel{0, 255, 0, 255};
    return x < 10 ? Pixel{0, 0, 255, 255} : Pixel{255, 255, 255, 255};
  });
  Layer part = Main(corners, 90, 160);
  part.uv = {0.5f, 0, 0, 0.5f, 0.5f, 0};
  draw({part});
  Expect("crop shows the top right part", At(0.1, 0.1), 0, 255, 0);
  Expect("crop shows the top right part", At(0.9, 0.9), 0, 255, 0);
  part.uv = {-1, 0, 0, 1, 1, 0};
  draw({part});
  Expect("mirrored", At(0.1, 0.1), 0, 255, 0);
  Expect("mirrored", At(0.1, 0.9), 255, 255, 255);
  part.uv = {0, 1, -1, 0, 0, 1};
  draw({part});
  Expect("a quarter turn to the right", At(0.1, 0.1), 0, 0, 255);
  Expect("a quarter turn to the right", At(0.9, 0.1), 255, 0, 0);
  Layer small = Overlay(corners, 0.5, 0.5, 0.8);
  small.uv = {0.5f, 0, 0, 0.5f, 0, 0.5f};
  draw({Main(red, 9, 16), small});
  Expect("an overlay is cropped too", At(0.5, 0.5), 0, 0, 255);

  Layer behind = Main(red, 160, 90, ScaleMode::kFit);
  behind.background = top_blue;
  behind.background_width = 10;
  behind.background_height = 20;
  draw({behind});
  Expect("a picture is behind the video", At(0.02, 0.02), 0, 0, 255);
  Expect("a picture is behind the video", At(0.98, 0.98), 255, 255, 0);
  Expect("the video is on top of it", At(0.5, 0.5), 200, 20, 20);

  // ClipReverser draws a picture into a texture and that one again, turned
  // over, because a drawn texture starts with its lowest row.
  GLuint kept = 0, kept_target = 0;
  GLint screen = 0;
  glGetIntegerv(GL_FRAMEBUFFER_BINDING, &screen);
  glGenTextures(1, &kept);
  glBindTexture(GL_TEXTURE_2D, kept);
  for (const GLenum name : {GL_TEXTURE_MIN_FILTER, GL_TEXTURE_MAG_FILTER}) {
    glTexParameteri(GL_TEXTURE_2D, name, GL_LINEAR);
  }
  for (const GLenum name : {GL_TEXTURE_WRAP_S, GL_TEXTURE_WRAP_T}) {
    glTexParameteri(GL_TEXTURE_2D, name, GL_CLAMP_TO_EDGE);
  }
  glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, kWidth, kHeight, 0, GL_RGBA,
               GL_UNSIGNED_BYTE, nullptr);
  glGenFramebuffers(1, &kept_target);
  glBindFramebuffer(GL_FRAMEBUFFER, kept_target);
  glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D,
                         kept, 0);
  draw({Main(top_blue, 90, 160)});
  glBindFramebuffer(GL_FRAMEBUFFER, static_cast<GLuint>(screen));
  Layer again = Main(kept, 90, 160);
  again.uv = {1, 0, 0, -1, 0, 1};
  draw({again});
  Expect("a kept picture stays upright", At(0.5, 0.1), 0, 0, 255);
  Expect("a kept picture stays upright", At(0.5, 0.9), 255, 255, 0);
  glDeleteFramebuffers(1, &kept_target);
  glDeleteTextures(1, &kept);

  // Each transition starts with only the first picture and ends with only the
  // second. Backgrounds belong to their picture.
  Layer to = Main(top_blue, 90, 160);
  for (int kind = 1; kind <= trinity::kLastTransition; ++kind) {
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
  halfway(14);
  Expect("slide down comes from above", At(0.5, 0.2), 255, 255, 0);
  Expect("slide down pushes down", At(0.5, 0.75), 200, 20, 20);
  halfway(17);
  Expect("the clock starts on the right", At(0.9, 0.3), 0, 0, 255);
  Expect("the clock ends on the left", At(0.1, 0.3), 200, 20, 20);
  halfway(18);
  Expect("doors go to the left", At(0.1, 0.5), 200, 20, 20);
  Expect("doors go to the right", At(0.9, 0.5), 200, 20, 20);
  halfway(20);
  Expect("the heart is open in the middle", At(0.5, 0.4), 0, 0, 255);
  Expect("the heart leaves the corners", At(0.03, 0.97), 200, 20, 20);
  // Every one shows something of its own on the way.
  for (int kind = 1; kind <= trinity::kLastTransition; ++kind) {
    halfway(kind);
    int neither = 0;
    for (int i = 0; i < 100; ++i) {
      const Pixel p = At((i % 10 + 0.5) / 10, (i / 10 + 0.5) / 10);
      const bool is_first = p.r > 190 && p.g < 30 && p.b < 30;
      if (!is_first) ++neither;
    }
    if (neither == 0) {
      ++failures;
      std::printf("FAILED transition %d shows nothing on the way\n", kind);
    }
  }
  to.transition = 2;
  draw({Main(0, 9, 16), to});
  Expect("without the first picture the second is whole", At(0.5, 0.1), 0, 0,
         255);
  draw({Main(red, 9, 16), to, Overlay(green, 0.5, 0.5, 0.2)});
  Expect("text stays on top", At(0.5, 0.5), 20, 200, 20);

  // HDR video. The colours wanted are worked out from BT.2100 on their own, not
  // with the shader.
  struct Hdr {
    int transfer;
    Pixel in;
    int r, g, b;
  };
  for (const Hdr& c : {Hdr{1, {128, 128, 128, 255}, 136, 136, 136},
                       Hdr{1, {191, 191, 191, 255}, 237, 237, 237},
                       Hdr{1, {255, 255, 255, 255}, 255, 255, 255},
                       Hdr{1, {160, 90, 60, 255}, 205, 82, 59},
                       Hdr{1, {0, 0, 0, 255}, 0, 0, 0},
                       Hdr{2, {148, 148, 148, 255}, 237, 237, 237},
                       Hdr{2, {100, 100, 100, 255}, 107, 107, 107},
                       Hdr{2, {140, 90, 70, 255}, 241, 33, 35},
                       Hdr{0, {160, 90, 60, 255}, 160, 90, 60}}) {
    Layer video = Main(Solid(9, 16, c.in), 9, 16);
    video.transfer = c.transfer;
    draw({video});
    Expect("HDR as the main video", At(0.5, 0.5), c.r, c.g, c.b);
    Layer small = Overlay(video.texture, 0.5, 0.5, 0.5);
    small.transfer = c.transfer;
    draw({Main(red, 9, 16), small});
    Expect("HDR on top", At(0.5, 0.5), c.r, c.g, c.b);
  }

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
