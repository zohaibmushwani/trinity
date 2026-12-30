// The part of OpenGL ES that the face stage uses, for HostGles.kt: runs the
// real Kotlin code and its shaders on this computer, with Mesa.
#define GL_GLEXT_PROTOTYPES
#include <GLES3/gl3.h>
#include <jni.h>

#include <string>
#include <vector>

#include "host_gl.h"

#define FN(result, name, ...)                                        \
  extern "C" JNIEXPORT result JNICALL Java_com_trinity_sample_HostGl_##name( \
      JNIEnv* env, jobject __VA_OPT__(, ) __VA_ARGS__)
#define CALL1(name) \
  FN(void, name, jint a) { gl##name(a); }
#define CALL2(name) \
  FN(void, name, jint a, jint b) { gl##name(a, b); }
#define GEN(name) \
  FN(void, name, jint n, jintArray ids) { \
    std::vector<GLuint> made(n);          \
    gl##name(n, made.data());             \
    env->SetIntArrayRegion(ids, 0, n, reinterpret_cast<jint*>(made.data())); \
  }
#define DELETE(name) \
  FN(void, name, jint n, jintArray ids) { \
    std::vector<GLuint> gone(n);          \
    env->GetIntArrayRegion(ids, 0, n, reinterpret_cast<jint*>(gone.data())); \
    gl##name(n, gone.data());             \
  }

static void* At(JNIEnv* env, jobject buffer) {
  return buffer ? env->GetDirectBufferAddress(buffer) : nullptr;
}

FN(jboolean, start, jint w, jint h) { return SetUpGl(w, h); }
FN(jint, error) { return glGetError(); }

CALL1(ActiveTexture) CALL1(Clear) CALL1(CompileShader) CALL1(DeleteProgram)
CALL1(DeleteShader) CALL1(Disable) CALL1(DisableVertexAttribArray)
CALL1(Enable) CALL1(EnableVertexAttribArray) CALL1(GenerateMipmap)
CALL1(LinkProgram) CALL1(UseProgram)
CALL2(AttachShader) CALL2(BindBuffer) CALL2(BindFramebuffer)
CALL2(BindTexture) CALL2(BlendFunc) CALL2(Uniform1i)
GEN(GenBuffers) GEN(GenFramebuffers) GEN(GenTextures)
DELETE(DeleteBuffers) DELETE(DeleteFramebuffers) DELETE(DeleteTextures)

FN(jint, CreateProgram) { return glCreateProgram(); }
FN(jint, CreateShader, jint type) { return glCreateShader(type); }
FN(void, BlendFuncSeparate, jint a, jint b, jint c, jint d) { glBlendFuncSeparate(a, b, c, d); }
FN(void, Viewport, jint a, jint b, jint c, jint d) { glViewport(a, b, c, d); }
FN(void, ColorMask, jboolean r, jboolean g, jboolean b, jboolean a) { glColorMask(r, g, b, a); }
FN(void, ClearColor, jfloat r, jfloat g, jfloat b, jfloat a) { glClearColor(r, g, b, a); }
FN(void, DrawArrays, jint mode, jint first, jint count) { glDrawArrays(mode, first, count); }
FN(void, TexParameteri, jint a, jint b, jint c) { glTexParameteri(a, b, c); }
FN(void, FramebufferTexture2D, jint a, jint b, jint c, jint d, jint e) { glFramebufferTexture2D(a, b, c, d, e); }
FN(void, BufferData, jint target, jint size, jobject data, jint usage) { glBufferData(target, size, At(env, data), usage); }
FN(void, TexImage2D, jint t, jint l, jint i, jint w, jint h, jint b, jint f, jint type, jobject data) {
  glTexImage2D(t, l, i, w, h, b, f, type, At(env, data));
}
FN(void, Uniform1f, jint at, jfloat a) { glUniform1f(at, a); }
FN(void, Uniform2f, jint at, jfloat a, jfloat b) { glUniform2f(at, a, b); }
FN(void, Uniform3f, jint at, jfloat a, jfloat b, jfloat c) { glUniform3f(at, a, b, c); }
FN(void, VertexAttribPointer, jint at, jint size, jint type, jboolean n, jint stride, jobject data, jint from) {
  // Android starts at the position of the buffer.
  glVertexAttribPointer(at, size, type, n, stride, static_cast<char*>(At(env, data)) + from);
}
FN(void, ReadPixels, jint x, jint y, jint w, jint h, jint f, jint t, jobject data) {
  glReadPixels(x, y, w, h, f, t, At(env, data));
}
FN(void, BindAttribLocation, jint program, jint at, jstring name) {
  const char* text = env->GetStringUTFChars(name, nullptr);
  glBindAttribLocation(program, at, text);
  env->ReleaseStringUTFChars(name, text);
}
FN(jint, GetUniformLocation, jint program, jstring name) {
  const char* text = env->GetStringUTFChars(name, nullptr);
  const jint at = glGetUniformLocation(program, text);
  env->ReleaseStringUTFChars(name, text);
  return at;
}
FN(void, ShaderSource, jint shader, jstring source) {
  const char* text = env->GetStringUTFChars(source, nullptr);
  glShaderSource(shader, 1, &text, nullptr);
  env->ReleaseStringUTFChars(source, text);
}
FN(jint, GetProgramiv, jint id, jint what) { GLint v = 0; glGetProgramiv(id, what, &v); return v; }
FN(jint, GetShaderiv, jint id, jint what) { GLint v = 0; glGetShaderiv(id, what, &v); return v; }
FN(jint, GetIntegerv, jint what) { GLint v[4] = {0}; glGetIntegerv(what, v); return v[0]; }
FN(jstring, GetString, jint what) { return env->NewStringUTF(reinterpret_cast<const char*>(glGetString(what))); }
FN(jstring, GetProgramInfoLog, jint id) { char log[2000] = ""; glGetProgramInfoLog(id, sizeof log, nullptr, log); return env->NewStringUTF(log); }
FN(jstring, GetShaderInfoLog, jint id) { char log[2000] = ""; glGetShaderInfoLog(id, sizeof log, nullptr, log); return env->NewStringUTF(log); }

FN(jlong, FenceSync, jint what, jint flags) { return reinterpret_cast<jlong>(glFenceSync(what, flags)); }
FN(jint, ClientWaitSync, jlong sync, jint flags, jlong wait) { return glClientWaitSync(reinterpret_cast<GLsync>(sync), flags, wait); }
FN(void, DeleteSync, jlong sync) { glDeleteSync(reinterpret_cast<GLsync>(sync)); }
FN(void, ReadPixelsLater, jint x, jint y, jint w, jint h, jint f, jint t, jint at) {
  glReadPixels(x, y, w, h, f, t, reinterpret_cast<void*>(static_cast<intptr_t>(at)));
}
FN(jobject, MapBufferRange, jint target, jint from, jint size, jint access) {
  void* data = glMapBufferRange(target, from, size, access);
  return data ? env->NewDirectByteBuffer(data, size) : nullptr;
}
FN(jboolean, UnmapBuffer, jint target) { return glUnmapBuffer(target); }
