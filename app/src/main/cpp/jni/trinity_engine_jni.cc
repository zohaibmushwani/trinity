#include <jni.h>

#include <cstdint>
#include <string>
#include <utility>
#include <vector>

#include "../engine/audio_mixer.h"
#include "../engine/compositor.h"

// The numbers for each clip and layer arrive as flat arrays. The order here must
// match NativeEngine.kt, which checks the sizes through the *Stride functions.
namespace {

using trinity::AudioClip;
using trinity::AudioMixer;
using trinity::Compositor;
using trinity::Layer;

constexpr int kClipStride = 7;
constexpr int kLayerStride = 53;

template <typename T>
T* FromHandle(jlong handle) {
  return reinterpret_cast<T*>(static_cast<intptr_t>(handle));
}

template <typename T>
jlong ToHandle(T* pointer) {
  return static_cast<jlong>(reinterpret_cast<intptr_t>(pointer));
}

std::string ToString(JNIEnv* env, jobjectArray array, jsize index) {
  auto text = static_cast<jstring>(env->GetObjectArrayElement(array, index));
  if (text == nullptr) return {};
  const char* chars = env->GetStringUTFChars(text, nullptr);
  std::string result = chars != nullptr ? chars : "";
  if (chars != nullptr) env->ReleaseStringUTFChars(text, chars);
  env->DeleteLocalRef(text);
  return result;
}

void Copy(const float*& in, float* out, int count) {
  for (int i = 0; i < count; ++i) out[i] = *in++;
}

Layer ReadLayer(const float* in) {
  Layer layer;
  layer.kind = static_cast<trinity::LayerKind>(static_cast<int>(*in++));
  layer.texture = static_cast<GLuint>(*in++);
  layer.external = *in++ != 0;
  Copy(in, layer.texture_matrix.data(), 16);
  layer.width = *in++;
  layer.height = *in++;
  layer.x = *in++;
  layer.y = *in++;
  layer.scale = *in++;
  layer.rotation = *in++;
  layer.opacity = *in++;
  layer.corner_radius = *in++;
  layer.mode = static_cast<trinity::ScaleMode>(static_cast<int>(*in++));
  layer.blur = *in++;
  Copy(in, layer.background_top.data(), 3);
  Copy(in, layer.background_bottom.data(), 3);
  layer.lut = static_cast<GLuint>(*in++);
  layer.filter_intensity = *in++;
  layer.brightness = *in++;
  layer.contrast = *in++;
  layer.saturation = *in++;
  layer.warmth = *in++;
  layer.vignette = *in++;
  layer.sharpen = *in++;
  Copy(in, layer.tint.data(), 3);
  layer.filter_contrast = *in++;
  layer.filter_saturation = *in++;
  layer.filter_brightness = *in++;
  layer.effect = static_cast<int>(*in++);
  layer.effect_seconds = *in++;
  layer.transition = static_cast<int>(*in++);
  layer.progress = *in++;
  return layer;
}

}  // namespace

extern "C" {

#define TRINITY_JNI(type, name) \
  JNIEXPORT type JNICALL Java_com_trinity_sample_engine_NativeEngine_##name

TRINITY_JNI(jint, clipStride)(JNIEnv*, jobject) { return kClipStride; }
TRINITY_JNI(jint, layerStride)(JNIEnv*, jobject) { return kLayerStride; }

TRINITY_JNI(jlong, mixerCreate)(JNIEnv*, jobject) {
  return ToHandle(new AudioMixer());
}

TRINITY_JNI(void, mixerDestroy)(JNIEnv*, jobject, jlong handle) {
  delete FromHandle<AudioMixer>(handle);
}

// `speeds` holds one array per clip: position, speed, position, speed, ...
TRINITY_JNI(jint, mixerSetClips)
(JNIEnv* env, jobject, jlong handle, jobjectArray ids, jobjectArray paths,
 jdoubleArray numbers, jobjectArray speeds) {
  const jsize count = env->GetArrayLength(ids);
  std::vector<double> values(static_cast<size_t>(count) * kClipStride);
  env->GetDoubleArrayRegion(numbers, 0, static_cast<jsize>(values.size()),
                            values.data());
  if (env->ExceptionCheck()) return count;
  std::vector<AudioClip> clips;
  clips.reserve(count);
  for (jsize i = 0; i < count; ++i) {
    const double* in = values.data() + static_cast<size_t>(i) * kClipStride;
    auto points = static_cast<jfloatArray>(env->GetObjectArrayElement(speeds, i));
    std::vector<float> flat(env->GetArrayLength(points));
    env->GetFloatArrayRegion(points, 0, static_cast<jsize>(flat.size()),
                             flat.data());
    env->DeleteLocalRef(points);
    std::vector<trinity::SpeedPoint> curve;
    for (size_t p = 0; p + 1 < flat.size(); p += 2) {
      curve.push_back({flat[p], flat[p + 1]});
    }
    AudioClip clip;
    clip.id = ToString(env, ids, i);
    clip.pcm_path = ToString(env, paths, i);
    clip.timeline_start = static_cast<int64_t>(in[0]);
    clip.source_start = static_cast<int64_t>(in[1]);
    clip.speed = trinity::SpeedMap(in[2], std::move(curve));
    clip.gain = static_cast<float>(in[3]);
    clip.fade_in = static_cast<int64_t>(in[4]);
    clip.fade_out = static_cast<int64_t>(in[5]);
    clip.role = static_cast<int>(in[6]);
    clips.push_back(std::move(clip));
  }
  return FromHandle<AudioMixer>(handle)->SetClips(std::move(clips));
}

TRINITY_JNI(void, mixerRender)
(JNIEnv* env, jobject, jlong handle, jlong position, jshortArray out,
 jint frames) {
  const jsize samples = frames * trinity::kMixChannels;
  if (frames <= 0 || samples > env->GetArrayLength(out)) return;
  thread_local std::vector<int16_t> buffer;
  buffer.resize(samples);
  FromHandle<AudioMixer>(handle)->Render(position, buffer.data(), frames);
  env->SetShortArrayRegion(out, 0, samples, buffer.data());
}

TRINITY_JNI(jlong, compositorCreate)(JNIEnv*, jobject) {
  return ToHandle(new Compositor());
}

// Returns null, or a description of what failed.
TRINITY_JNI(jstring, compositorInit)
(JNIEnv* env, jobject, jlong handle, jboolean external) {
  const std::string error = FromHandle<Compositor>(handle)->Init(external);
  return error.empty() ? nullptr : env->NewStringUTF(error.c_str());
}

TRINITY_JNI(void, compositorDraw)
(JNIEnv* env, jobject, jlong handle, jfloatArray numbers, jint count,
 jint width, jint height) {
  const jsize size = count * kLayerStride;
  if (count < 0 || size > env->GetArrayLength(numbers)) return;
  std::vector<float> values(size);
  env->GetFloatArrayRegion(numbers, 0, size, values.data());
  std::vector<Layer> layers;
  layers.reserve(count);
  for (jint i = 0; i < count; ++i) {
    layers.push_back(ReadLayer(values.data() + i * kLayerStride));
  }
  FromHandle<Compositor>(handle)->Draw(layers, width, height);
}

// Must be called with the GL context current.
TRINITY_JNI(void, compositorDestroy)(JNIEnv*, jobject, jlong handle) {
  auto* compositor = FromHandle<Compositor>(handle);
  compositor->Release();
  delete compositor;
}

}  // extern "C"
