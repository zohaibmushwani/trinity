// Draws a photo with every colour dial, effect and transition, to look at them.
// look_sheet <from.ppm> <to.ppm> <folder> [width height]
#include <cstdio>
#include <cstdlib>
#include <fstream>
#include <string>
#include <vector>

#include "../../main/cpp/engine/compositor.h"
#include "host_gl.h"

using trinity::Layer;

namespace {

struct Photo {
  GLuint texture = 0;
  int width = 0, height = 0;
};

Photo Load(const char* path) {
  std::ifstream file(path, std::ios::binary);
  std::string kind;
  int most = 0;
  Photo photo;
  file >> kind >> photo.width >> photo.height >> most;
  file.get();
  std::vector<unsigned char> data(photo.width * photo.height * 3);
  file.read(reinterpret_cast<char*>(data.data()), data.size());
  if (kind != "P6" || !file) {
    std::printf("Cannot read %s\n", path);
    std::exit(1);
  }
  photo.texture = Picture(photo.width, photo.height, [&](int x, int y) {
    const unsigned char* p = &data[(y * photo.width + x) * 3];
    return Pixel{p[0], p[1], p[2], 255};
  });
  return photo;
}

void Save(const std::string& path, int width, int height) {
  std::vector<unsigned char> data(width * height * 4);
  glReadPixels(0, 0, width, height, GL_RGBA, GL_UNSIGNED_BYTE, data.data());
  std::ofstream file(path, std::ios::binary);
  file << "P6 " << width << " " << height << " 255\n";
  for (int y = height - 1; y >= 0; --y) {
    for (int x = 0; x < width; ++x) {
      file.write(reinterpret_cast<char*>(&data[(y * width + x) * 4]), 3);
    }
  }
}

}  // namespace

int main(int count, char** words) {
  if (count < 4) return 2;
  const int width = count > 5 ? std::atoi(words[4]) : 180;
  const int height = count > 5 ? std::atoi(words[5]) : 320;
  if (!SetUpGl(width, height)) return 2;
  trinity::Compositor compositor;
  const std::string error = compositor.Init(false);
  if (!error.empty()) {
    std::printf("%s\n", error.c_str());
    return 1;
  }
  const Photo photos[] = {Load(words[1]), Load(words[2])};
  const auto main_layer = [&](int i) {
    Layer layer;
    layer.texture = photos[i].texture;
    layer.width = photos[i].width;
    layer.height = photos[i].height;
    return layer;
  };
  const auto draw = [&](const std::string& name, const std::vector<Layer>& layers) {
    compositor.Draw(layers, width, height);
    Save(std::string(words[3]) + "/" + name + ".ppm", width, height);
  };
  const std::pair<const char*, float Layer::*> dials[] = {
      {"highlights", &Layer::highlights}, {"shadows", &Layer::shadows},
      {"greenpink", &Layer::green_pink},  {"fade", &Layer::fade},
      {"warmth", &Layer::warmth}};
  for (const auto& [name, dial] : dials) {
    for (int side = -1; side <= 1; ++side) {
      Layer layer = main_layer(0);
      layer.*dial = side * 0.5f;
      if (dial == &Layer::fade) layer.fade = (side + 1) * 0.5f;
      draw(std::string("dial_") + name + "_" + std::to_string(side + 1), {layer});
    }
  }
  for (int kind = 1; kind <= trinity::kLastEffect; ++kind) {
    const float times[] = {0.2f, 0.75f, 1.3f, 2.1f};
    for (int i = 0; i < 4; ++i) {
      Layer layer = main_layer(0);
      layer.effect = kind;
      layer.effect_seconds = times[i];
      draw("effect_" + std::to_string(kind) + "_" + std::to_string(i), {layer});
    }
  }
  for (int kind = 1; kind <= trinity::kLastTransition; ++kind) {
    for (int step = 0; step <= 6; ++step) {
      Layer to = main_layer(1);
      to.transition = kind;
      to.progress = step / 6.0f;
      draw("transition_" + std::to_string(kind) + "_" + std::to_string(step), {main_layer(0), to});
    }
  }
}
