#ifndef TRINITY_ENGINE_SHADERS_H_
#define TRINITY_ENGINE_SHADERS_H_

// GLSL ES 2.0 sources. Every fragment shader writes premultiplied alpha.

namespace trinity {

constexpr char kVertexShader[] = R"(
attribute vec2 aPosition;
uniform mat4 uMvpMatrix;
uniform mat4 uTexMatrix;
varying vec2 vTexCoord;
varying vec2 vScreenUv;
void main() {
  gl_Position = uMvpMatrix * vec4(aPosition, 0.0, 1.0);
  vScreenUv = aPosition * 0.5 + 0.5;
  vTexCoord = (uTexMatrix * vec4(vScreenUv, 0.0, 1.0)).xy;
}
)";

// Prepended to every fragment shader. The mediump fallback is for old GPUs
// without high precision in fragment shaders.
constexpr char kPrecision[] = R"(
#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
)";

constexpr char kExternalHeader[] =
    "#extension GL_OES_EGL_image_external : require\n";
constexpr char kExternalSampler[] = "uniform samplerExternalOES uTexture;\n";
constexpr char kFlatSampler[] = "uniform sampler2D uTexture;\n";

// How every picture is read. uTransfer says how the video keeps its light: 0 as
// screens do, 1 as HLG and 2 as PQ, the two ways of HDR video. Those are turned
// into what they look like on an ordinary screen: 203 nits, the white of paper,
// comes close to white, and all that is brighter is squeezed in above it.
constexpr char kReadPicture[] = R"(
uniform float uTransfer;
vec3 fromHdr(vec3 c) {
  vec3 light;
  if (uTransfer < 1.5) {
    vec3 scene = mix(c * c / 3.0, (exp((c - 0.55991073) / 0.17883277) + 0.28466892) / 12.0, step(0.5, c));
    float y = dot(scene, vec3(0.2627, 0.6780, 0.0593));
    light = scene * pow(max(y, 0.0001), 0.2) * 4.926;
  } else {
    vec3 p = pow(c, vec3(1.0 / 78.84375));
    light = pow(max(p - 0.8359375, 0.0) / (18.8515625 - 18.6875 * p), vec3(1.0 / 0.15930176)) * 49.26;
  }
  // From the wide colours of HDR (BT.2020) to those of ordinary video (BT.709).
  light = max(mat3(1.6605, -0.1246, -0.0182, -0.5876, 1.1329, -0.1006, -0.0728, -0.0083, 1.1187) * light, 0.0);
  float most = max(light.r, max(light.g, light.b));
  if (most > 0.7) {
    float over = (most - 0.7) / 0.3;
    light *= (0.7 + 0.3 * over * (1.0 + over / 198.4) / (1.0 + over)) / most;
  }
  return pow(clamp(light, 0.0, 1.0), vec3(1.0 / 2.2));
}
vec4 readPicture(vec2 uv) {
  vec4 c = texture2D(uTexture, uv);
  return uTransfer < 0.5 ? c : vec4(fromHdr(c.rgb), c.a);
}
)";

constexpr char kGradientShader[] = R"(
varying vec2 vScreenUv;
uniform vec3 uColorTop;
uniform vec3 uColorBottom;
void main() {
  gl_FragColor = vec4(mix(uColorBottom, uColorTop, vScreenUv.y), 1.0);
}
)";

// Mixes two finished pictures. y goes up. KIND is TransitionPreset.ordinal, as
// in kEffectShader. At progress 0 only the first is seen, at 1 only the second.
constexpr char kTransitionShader[] = R"(
uniform sampler2D uFrom;
uniform sampler2D uTo;
uniform float uProgress;
uniform float uAspect;  // Width divided by height.
varying vec2 vScreenUv;

vec3 from(vec2 uv) { return texture2D(uFrom, uv).rgb; }
vec3 to(vec2 uv) { return texture2D(uTo, uv).rgb; }

// Seen through a turn and a zoom about the middle.
vec2 turned(vec2 uv, float angle, float zoom) {
  vec2 p = (uv - 0.5) * vec2(uAspect, 1.0) / zoom;
  float c = cos(angle), s = sin(angle);
  p = vec2(c * p.x - s * p.y, s * p.x + c * p.y);
  return p / vec2(uAspect, 1.0) + 0.5;
}

float hash12(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }

// Soft random hills between 0 and 1.
float hills(vec2 p) {
  vec2 cell = floor(p), f = fract(p);
  f = f * f * (3.0 - 2.0 * f);
  return mix(mix(hash12(cell), hash12(cell + vec2(1.0, 0.0)), f.x),
             mix(hash12(cell + vec2(0.0, 1.0)), hash12(cell + vec2(1.0, 1.0)), f.x), f.y);
}

vec3 softened(sampler2D picture, vec2 uv, float radius) {
  vec3 sum = texture2D(picture, uv).rgb;
  for (int i = 0; i < 12; i++) {
    float a = float(i) * 2.4;
    vec2 d = vec2(cos(a), sin(a) * uAspect) * radius * sqrt((float(i) + 1.0) / 12.0);
    sum += texture2D(picture, clamp(uv + d, 0.0, 1.0)).rgb;
  }
  return sum / 13.0;
}

// The two pictures side by side, seen from [x] on, smeared while it moves fast.
vec3 whip(vec2 uv, float x, float side, float speed) {
  vec3 sum = vec3(0.0);
  for (int i = 0; i < 12; i++) {
    float at = side * (uv.x - 0.5) + 0.5 + x + (float(i) - 5.5) / 11.0 * speed;
    vec2 seen = vec2(side * (fract(clamp(at, 0.0, 1.9999)) - 0.5) + 0.5, uv.y);
    sum += at < 1.0 ? from(seen) : to(seen);
  }
  return sum / 12.0;
}

void main() {
  vec2 uv = vScreenUv;
  float p = uProgress;
  float e = p * p * (3.0 - 2.0 * p);
  vec3 color;
#if KIND == 1  // Through black
  color = p < 0.5 ? from(uv) * (1.0 - 2.0 * p) : to(uv) * (2.0 * p - 1.0);
#elif KIND == 3  // Slide
  color = uv.x + e < 1.0 ? from(uv + vec2(e, 0.0)) : to(uv + vec2(e - 1.0, 0.0));
#elif KIND == 4  // Zoom
  color = mix(from(turned(uv, 0.0, 1.0 + e * 1.4)), to(uv), smoothstep(0.35, 0.85, p));
#elif KIND == 5  // Flash
  color = p < 0.5 ? mix(from(uv), vec3(1.0), 2.0 * p) : mix(vec3(1.0), to(uv), 2.0 * p - 1.0);
#elif KIND == 6  // Slide up
  color = uv.y >= e ? from(uv - vec2(0.0, e)) : to(uv + vec2(0.0, 1.0 - e));
#elif KIND == 7  // Wipe
  float edge = e * 1.1 - 0.05;
  color = mix(to(uv), from(uv), smoothstep(edge - 0.05, edge + 0.05, uv.x));
#elif KIND == 8  // Circle
  float far = length(vec2(uAspect, 1.0)) * 0.5;
  float d = length((uv - 0.5) * vec2(uAspect, 1.0)) / far;
  float edge = e * 1.06 - 0.03;
  color = mix(to(uv), from(uv), smoothstep(edge - 0.03, edge + 0.03, d));
#elif KIND == 9  // Spin
  // The zoom is always large enough to keep the corners out of sight.
  float zoom = 1.0 + 1.6 * sin(p * 3.14159265);
  vec3 a = from(turned(uv, p * 1.5707963, zoom));
  vec3 b = to(turned(uv, (p - 1.0) * 1.5707963, zoom));
  color = mix(a, b, smoothstep(0.42, 0.58, p));
#elif KIND == 10  // Blur
  float radius = 0.09 * sin(p * 3.14159265);
  color = mix(softened(uFrom, uv, radius), softened(uTo, uv, radius), smoothstep(0.3, 0.7, p));
#elif KIND == 11  // Glitch
  float power = sin(p * 3.14159265);
  float tick = floor(p * 14.0);
  float row = floor(uv.y * 18.0);
  float jump = hash12(vec2(row, tick)) - 0.5;
  jump *= step(0.45, hash12(vec2(tick, row + 40.0))) * 0.30 * power;
  float apart = 0.03 * power;
  // Each stripe changes at a moment of its own.
  bool is_new = p > 0.12 + 0.76 * hash12(vec2(floor(uv.y * 9.0), 7.0));
  vec2 a = vec2(fract(uv.x + jump + apart), uv.y);
  vec2 b = vec2(fract(uv.x + jump), uv.y);
  vec2 c = vec2(fract(uv.x + jump - apart), uv.y);
  if (power < 0.001) a = b = c = uv;
  color = is_new ? vec3(to(a).r, to(b).g, to(c).b) : vec3(from(a).r, from(b).g, from(c).b);
#elif KIND == 12 || KIND == 13  // Whip to the left or to the right
  float fast = e * e * (3.0 - 2.0 * e);
  color = whip(uv, fast, KIND == 12 ? 1.0 : -1.0, 0.5 * sin(p * 3.14159265) * sin(p * 3.14159265));
#elif KIND == 14  // Slide down
  color = uv.y < 1.0 - e ? from(uv + vec2(0.0, e)) : to(uv - vec2(0.0, 1.0 - e));
#elif KIND == 15  // Twirl: turns while it rushes in, and out again
  float back = 1.0 - e;
  vec3 a = from(clamp(turned(uv, 1.2 * e, 1.0 + 2.6 * e), 0.0, 1.0));
  vec3 b = to(clamp(turned(uv, -1.2 * back, 1.0 + 2.6 * back), 0.0, 1.0));
  color = mix(a, b, smoothstep(0.42, 0.58, p));
#elif KIND == 16  // Pixels
  float side = 0.11 * sin(p * 3.14159265);
  vec2 ratio = vec2(uAspect, 1.0);
  vec2 at = side < 0.003 ? uv : clamp(((floor((uv - 0.5) * ratio / side) + 0.5) * side) / ratio + 0.5, 0.0, 1.0);
  color = mix(from(at), to(at), smoothstep(0.42, 0.58, p));
#elif KIND == 17  // Clock hand
  vec2 d = (uv - 0.5) * vec2(uAspect, 1.0);
  float turn = fract(atan(d.x, d.y) / 6.2831853);
  float hand = e * 1.02 - 0.01;
  color = mix(to(uv), from(uv), smoothstep(hand - 0.01, hand + 0.01, turn));
#elif KIND == 18  // Doors
  float open = e * 0.501;
  float off = uv.x - 0.5;
  if (abs(off) < open) {
    // The room behind comes closer and gets lighter.
    color = to((uv - 0.5) / (1.0 + 0.25 * (1.0 - e)) + 0.5) * mix(0.35, 1.0, e);
    color *= 1.0 - 0.5 * (1.0 - e) * smoothstep(open - 0.08, open, abs(off));
  } else {
    color = from(uv - vec2(sign(off) * open, 0.0));
  }
#elif KIND == 19  // Burn
  vec2 q = uv * vec2(uAspect, 1.0);
  float paper = 0.55 * hills(q * 4.0) + 0.3 * hills(q * 11.0 + 3.0) + 0.15 * hills(q * 31.0);
  paper = clamp((paper - 0.5) * 1.7 + 0.5, 0.0, 1.0);
  float left = paper - mix(-0.2, 1.1, p);
  vec3 old = from(uv) * mix(vec3(0.12, 0.05, 0.02), vec3(1.0), smoothstep(0.02, 0.16, left));
  color = left > 0.0 ? old : to(uv);
  float heat = 1.0 - smoothstep(0.0, left > 0.0 ? 0.045 : 0.07, abs(left));
  color += vec3(1.0, 0.45, 0.08) * heat + vec3(0.6, 0.5, 0.25) * heat * heat * heat;
#elif KIND == 20  // Heart
  float size = pow(p, 1.7) * length(vec2(uAspect, 1.0)) * 0.95;
  vec2 q = (uv - 0.5) * vec2(uAspect, 1.0) / max(size, 0.0001);
  float round1 = dot(q, q) - 1.0;
  float heart = round1 * round1 * round1 - q.x * q.x * q.y * q.y * q.y;
  if (size < 0.001 || round1 > 3.0) heart = 1.0;
  color = mix(to(uv), from(uv), smoothstep(-0.02, 0.02, heart));
  color = mix(color, vec3(1.0, 0.36, 0.52), (1.0 - smoothstep(0.0, 0.10, abs(heart))) * (1.0 - e) * 0.9);
#elif KIND == 21  // Glow
  float where1 = uv.x * 0.8 + uv.y * 0.2;
  float light = mix(-0.35, 1.35, e);
  float far = where1 - light;
  float glow = exp(-far * far * 14.0) * sin(p * 3.14159265);
  color = mix(to(uv), from(uv), smoothstep(-0.18, 0.18, far));
  color = 1.0 - (1.0 - color) * (1.0 - clamp(vec3(1.0, 0.62, 0.25) * glow * 1.3, 0.0, 1.0));
  color += vec3(0.5, 0.45, 0.4) * glow * glow;
#else  // Blend
  color = mix(from(uv), to(uv), p);
#endif
  gl_FragColor = vec4(color, 1.0);
}
)";

// Effects and vignette. They work on the finished main picture, background
// included, so they always cover the whole frame and are never sideways.
// KIND is GlEffectType.ordinal. Each kind is a program of its own, so a phone
// never runs the lines of another one.
constexpr char kEffectShader[] = R"(
uniform sampler2D uTexture;
uniform float uTime;
uniform float uAspect;    // Width divided by height.
uniform float uStrength;  // 0 to 1.
uniform float uVignette;
varying vec2 vScreenUv;

vec3 pick(vec2 uv) { return texture2D(uTexture, clamp(uv, 0.0, 1.0)).rgb; }

// Zoomed about the middle, so that shifted colours never smear the edges.
vec2 zoomed(vec2 uv, float zoom) { return (uv - 0.5) / zoom + 0.5; }

// A grid of copies. Each cell shows the middle of the picture, never squashed.
vec2 cell(vec2 uv, float columns, float rows) {
  vec2 local = fract(min(uv, 0.9999) * vec2(columns, rows)) - 0.5;
  vec2 keep = vec2(min(1.0, rows / columns), min(1.0, columns / rows));
  return local * keep + 0.5;
}

vec3 blurred(vec2 uv) {
  vec2 radius = vec2(0.028, 0.028 * uAspect);
  vec3 sum = pick(uv);
  for (int i = 0; i < 8; i++) {
    float a = float(i) * 0.7853982;
    vec2 d = vec2(cos(a), sin(a)) * radius;
    sum += pick(uv + d) + pick(uv + d * 0.5);
  }
  return sum / 17.0;
}

vec3 split(vec2 uv, float dx, float dy) {
  return vec3(pick(uv + vec2(dx, dy)).r, pick(uv).g, pick(uv - vec2(dx, dy)).b);
}

float hash12(vec2 p) {
  return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
}

float grey(vec3 c) { return dot(c, vec3(0.299, 0.587, 0.114)); }

// The frame measured by its shorter side, so that round things stay round and
// have the same size in every shape of video.
vec2 square(vec2 uv) {
  return uAspect < 1.0 ? uv * vec2(1.0, 1.0 / uAspect) : uv * vec2(uAspect, 1.0);
}

vec2 unsquare(vec2 p) {
  return uAspect < 1.0 ? p * vec2(1.0, uAspect) : p / vec2(uAspect, 1.0);
}

vec3 rainbow(float turn) {
  return clamp(abs(fract(turn + vec3(0.0, 0.667, 0.333)) * 6.0 - 3.0) - 1.0, 0.0, 1.0);
}

float lightAt(vec2 uv, float dx, float dy) { return grey(pick(uv + unsquare(vec2(dx, dy)))); }

// How strongly the picture changes here, and in which direction.
vec2 edgeAt(vec2 uv, float d) {
  float a = lightAt(uv, -d, -d), b = lightAt(uv, d, d);
  float c = lightAt(uv, -d, d), e = lightAt(uv, d, -d);
  return vec2(e + b - a - c, c + b - a - e);
}

// Specks as thick as the grain of film, new 24 times a second.
float grain(vec2 uv) {
  vec2 spot = floor(square(uv) * 420.0);
  return hash12(spot + floor(mod(uTime, 7.0) * 24.0) * vec2(3.7, 9.1)) - 0.5;
}

void main() {
  vec2 uv = vScreenUv;
  float t = uTime;
  float k = uStrength;
  vec3 plain = pick(uv);
  vec3 color = plain;
#if KIND == 1  // Flash
  float flash = pow(max(0.0, sin(fract(t * 2.5) * 3.14159)), 2.2) * 0.85;
  color = mix(plain, vec3(1.0), flash * k);
#elif KIND == 2  // Two to nine copies
  color = pick(cell(uv, 1.0, 2.0));
#elif KIND == 3
  color = pick(cell(uv, 1.0, 3.0));
#elif KIND == 4
  color = pick(cell(uv, 2.0, 2.0));
#elif KIND == 5
  color = pick(cell(uv, 2.0, 3.0));
#elif KIND == 6
  color = pick(cell(uv, 3.0, 3.0));
#elif KIND == 7  // Three copies, two of them grey
  color = pick(cell(uv, 1.0, 3.0));
  if (abs(uv.y - 0.5) > 0.1667) color = mix(color, vec3(grey(color)), k);
#elif KIND == 8  // Blurred above and below
  if (abs(uv.y - 0.5) > 0.25) color = mix(plain, blurred(zoomed(uv, 1.3)) * 0.85, k);
#elif KIND == 9  // Soul
  float phase = fract(t * 1.4);
  color = mix(plain, pick(zoomed(uv, 1.0 + phase * 0.65)), (1.0 - phase) * 0.65 * k);
#elif KIND == 10  // Shake
  float beat = sin(fract(t * 2.2) * 3.14159) * k;
  color = split(zoomed(uv, 1.0 + 0.04 * k + beat * 0.14), 0.015 * beat, 0.0);
#elif KIND == 11  // Glitch
  float jitter = hash12(vec2(floor(uv.y * 28.0), floor(t * 18.0)));
  float shift = (jitter - 0.5) * 0.065 * step(0.62, jitter) * k;
  color = split(zoomed(uv, 1.0 + 0.1 * k) + vec2(shift, 0.0), 0.012 * k, 0.0);
  color *= 1.0 - k * (0.08 - 0.08 * sin(uv.y * 160.0 + t * 40.0));
#elif KIND == 12  // Zoom
  color = pick(zoomed(uv, 1.0 + (0.5 - 0.5 * cos(t * 3.14159 * 1.4)) * 0.35 * k));
#elif KIND == 13  // Seventies
  color = pick(zoomed(uv, 1.02) + vec2(sin(t * 6.0) * 0.004, 0.0));
  color = mix(vec3(grey(color)), color, 0.72);
  color = color * vec3(1.12, 1.01, 0.84) + vec3(0.05, 0.02, -0.02);
  color += grain(uv) * 0.12;
  color *= 0.95 + 0.05 * sin(uv.y * 220.0);
  color = mix(plain, color, k);
#elif KIND == 14  // Bad signal
  float wave = sin(t * 14.0 + uv.y * 22.0) * 0.008;
  color = split(zoomed(uv, 1.0 + 0.08 * k), (wave + 0.018) * k, 0.004 * k);
#elif KIND == 15  // Vertigo
  color = split(zoomed(uv, 1.0 + 0.1 * k), (sin(t * 5.0) * 0.02 + 0.02) * k, 0.006 * k);
  color *= mix(vec3(1.0), vec3(1.1, 0.92, 1.15), k);
#elif KIND == 16  // Film grain
  color += grain(uv) * 0.42 * k * (1.0 - 0.6 * grey(plain));
#elif KIND == 17  // Old film
  float tick = floor(mod(t, 60.0) * 12.0);
  vec2 weave = (vec2(hash12(vec2(tick, 1.0)), hash12(vec2(tick, 2.0))) - 0.5) * 0.008;
  vec3 old = vec3(grey(pick(zoomed(uv, 1.03) + weave)));
  old = pow(old, vec3(0.9)) * vec3(1.0, 0.88, 0.68) + vec3(0.04, 0.025, 0.0);
  for (int i = 0; i < 3; i++) {
    float n = float(i);
    float x = hash12(vec2(floor(tick / 4.0), n + 5.0));
    float on = step(0.45, hash12(vec2(tick, n + 9.0)));
    old += (0.22 - 0.4 * step(0.5, fract(x * 7.0))) * on * (1.0 - smoothstep(0.0005, 0.0022, abs(uv.x - x)));
    vec2 dust = vec2(hash12(vec2(tick, n + 20.0)), hash12(vec2(tick, n + 30.0)));
    float far = length(square(uv - dust)) + 0.004 * sin(atan(uv.y - dust.y, uv.x - dust.x) * 3.0 + n);
    old *= 1.0 - 0.75 * step(0.5, hash12(vec2(tick, n + 40.0))) * (1.0 - smoothstep(0.004, 0.009, far));
  }
  old += grain(uv) * 0.16;
  old *= 0.9 + 0.12 * hash12(vec2(tick, 3.0));
  old *= 1.0 - 0.75 * smoothstep(0.45, 1.05, length(uv - 0.5) * 1.42);
  color = mix(plain, old, k);
#elif KIND == 18  // Light leak
  vec2 a = uv - vec2(0.02 + 0.10 * sin(t * 0.9), 0.72 + 0.2 * sin(t * 0.6));
  vec2 b = uv - vec2(1.02 + 0.08 * sin(t * 0.7 + 2.0), 0.25 + 0.22 * cos(t * 0.5));
  float glowA = exp(-dot(a * vec2(2.6, 1.7), a * vec2(2.6, 1.7)) * 2.2);
  float glowB = exp(-dot(b * vec2(2.4, 1.5), b * vec2(2.4, 1.5)) * 2.6);
  vec3 leak = vec3(1.0, 0.45, 0.12) * glowA + vec3(1.0, 0.2, 0.38) * glowB;
  leak += vec3(1.0, 0.85, 0.5) * (glowA * glowA * glowA * 0.6 + glowB * glowB * glowB * 0.4);
  leak *= 0.85 + 0.15 * sin(t * 3.1);
  color = 1.0 - (1.0 - plain) * (1.0 - clamp(leak * k, 0.0, 1.0));
#elif KIND == 19  // Rainbow edges
  vec2 edge = edgeAt(uv, 0.0035);
  float line = smoothstep(0.12, 0.55, length(edge));
  float around = atan(edge.y, edge.x) / 6.2831853;
  vec3 neon = rainbow(around + square(uv).y * 0.6 - t * 0.35);
  color = mix(plain, plain * 0.45, k) + neon * line * 1.1 * k;
#elif KIND == 20  // Pixels
  float side = mix(1.0 / 160.0, 1.0 / 26.0, k);
  vec2 middle = (floor(square(uv) / side) + 0.5) * side;
  color = pick(unsquare(middle));
#elif KIND == 21  // Mirror
  color = pick(vec2(0.5 - abs(uv.x - 0.5), uv.y));
#elif KIND == 22  // Kaleidoscope
  vec2 from = square(uv - 0.5);
  float turn = atan(from.y, from.x) + t * 0.25;
  float slice = 1.0471976;
  turn = abs(mod(turn, slice) - slice * 0.5) - t * 0.12;
  vec2 seen = vec2(cos(turn), sin(turn)) * length(from) * 0.8;
  // Beyond the edge it folds back in, so there is always a picture.
  seen = unsquare(seen) + 0.5;
  color = pick(1.0 - abs(1.0 - mod(seen, 2.0)));
#elif KIND == 23  // Heartbeat
  float at = fract(t * 1.15);
  float thump = exp(-at * 9.0) * smoothstep(0.0, 0.05, at);
  thump += 0.65 * exp(-(at - 0.26) * 9.0) * smoothstep(0.26, 0.31, at);
  color = pick(zoomed(uv, 1.0 + 0.24 * thump * k));
  float rim = smoothstep(0.35, 1.05, length(uv - 0.5) * 1.42);
  color = mix(color, vec3(0.85, 0.04, 0.12), rim * (0.16 + 0.75 * thump) * k);
#elif KIND == 24  // Strobe, below three flashes a second
  float dark = smoothstep(0.44, 0.5, fract(t * 2.8)) * (1.0 - smoothstep(0.94, 1.0, fract(t * 2.8)));
  color = mix(plain * (1.0 + 0.18 * k), plain * vec3(0.22, 0.20, 0.30), dark * k);
#elif KIND == 25  // Snow
  float white = 0.0;
  for (int i = 0; i < 5; i++) {
    float n = float(i);
    float size = 11.0 - n * 1.9;
    vec2 p = square(uv) * size;
    p.y += t * (1.5 + n * 0.12);
    p.x += sin(t * 0.7 + n * 2.0) * 0.35 + n * 3.3;
    vec2 id = floor(p);
    float seed = hash12(id + n * 17.0);
    vec2 spot = vec2(0.25 + 0.5 * seed, 0.25 + 0.5 * fract(seed * 31.0));
    spot.x += 0.14 * sin(t * 1.6 + seed * 40.0);
    float r = 0.05 + 0.09 * fract(seed * 57.0);
    white += step(0.35, fract(seed * 91.0)) * (1.0 - smoothstep(r * 0.25, r, length(fract(p) - spot))) * (0.55 + 0.1 * n);
  }
  color = mix(plain, plain * vec3(0.92, 0.97, 1.05), k);
  color = mix(color, vec3(1.0), clamp(white, 0.0, 0.95) * k);
#elif KIND == 26  // Rain
  float wet = 0.0;
  for (int i = 0; i < 4; i++) {
    float n = float(i);
    vec2 p = square(uv);
    p.x += p.y * 0.12;
    p *= vec2(30.0 - n * 5.0, 2.6 - n * 0.35);
    float column = floor(p.x);
    p.y += t * (6.5 + n * 0.8) + hash12(vec2(column, n)) * 9.0;
    float seed = hash12(vec2(column + n * 31.0, floor(p.y)));
    float along = fract(p.y);
    float drop = smoothstep(0.0, 0.06, along) * (1.0 - smoothstep(0.1, 0.55, along));
    float across = 1.0 - smoothstep(0.03, 0.10 + 0.02 * n, abs(fract(p.x) - 0.5));
    wet += step(0.45, seed) * drop * across * (0.35 + 0.12 * n);
  }
  color = mix(plain, mix(vec3(grey(plain)), plain, 0.7) * vec3(0.72, 0.80, 0.92), k);
  color += vec3(0.75, 0.85, 1.0) * wet * k;
#elif KIND == 27  // Sparkle
  vec3 shine = vec3(0.0);
  for (int i = 0; i < 3; i++) {
    float n = float(i);
    float size = 4.0 + n * 2.6;
    vec2 p = square(uv) * size + n * 7.3;
    vec2 id = floor(p);
    float beat = t * (0.9 + 0.2 * n) + hash12(id + n) * 5.0;
    float seed = hash12(id + floor(beat) * 1.7 + n * 13.0);
    vec2 d = fract(p) - vec2(0.3 + 0.4 * seed, 0.3 + 0.4 * fract(seed * 23.0));
    float life = sin(fract(beat) * 3.14159);
    float reach = (0.30 + 0.14 * fract(seed * 11.0)) * life;
    // Four thin rays, and a small bright middle.
    float ray = max(0.0, 1.0 - abs(d.x) / reach) * exp(-abs(d.y) * 60.0) + max(0.0, 1.0 - abs(d.y) / reach) * exp(-abs(d.x) * 60.0);
    float core = exp(-dot(d, d) * 900.0);
    shine += step(0.42, seed) * life * (ray * ray * 0.9 + core) * mix(vec3(1.0), rainbow(seed * 9.0), 0.22);
  }
  float soft = smoothstep(0.55, 1.0, grey(plain));
  color = plain * (1.0 + 0.12 * soft * k) + shine * 1.2 * k;
#elif KIND == 28  // Fish eye
  vec2 out2 = square(uv - 0.5);
  float most = length(square(vec2(0.5)));
  float r2 = dot(out2, out2) / (most * most);
  // The corners stay in the corners, so nothing empty comes into sight.
  color = pick((uv - 0.5) * mix(1.0, 0.42 + 0.58 * r2, k) + 0.5);
  color *= 1.0 - 0.35 * k * smoothstep(0.55, 1.0, r2);
#elif KIND == 29  // Night vision
  float light = pow(grey(plain), 0.75) * 1.15 + grain(uv) * 0.3;
  light *= 0.88 + 0.12 * sin(uv.y * 420.0 + t * 8.0);
  vec3 green = vec3(0.14, 1.0, 0.32) * light + vec3(0.0, 0.05, 0.015);
  vec2 lens = square(uv - 0.5);
  green *= 1.0 - 0.85 * smoothstep(0.42, 0.92, length(lens) / max(1.0, length(square(vec2(0.5))) * 1.1));
  color = mix(plain, green, k);
#elif KIND == 30  // Comic
  float ink = smoothstep(0.22, 0.5, length(edgeAt(uv, 0.0028)));
  // Steps of light, not of each colour, so that a pale wall gets no blotches.
  float level = max(grey(plain), 0.02);
  vec3 flat3 = plain * (floor(pow(level, 0.8) * 4.0 + 0.6) / 4.0 / level);
  flat3 = clamp(mix(vec3(grey(flat3)), flat3, 1.5), 0.0, 1.0);
  vec2 q = square(uv) * 74.0;
  q = vec2(q.x * 0.866 - q.y * 0.5, q.x * 0.5 + q.y * 0.866);
  float dot1 = length(fract(q) - 0.5);
  float shade = 1.0 - grey(plain);
  flat3 *= 1.0 - 0.42 * (1.0 - smoothstep(shade * 0.62 - 0.08, shade * 0.62 + 0.04, dot1)) * step(0.35, shade);
  color = mix(plain, flat3 * (1.0 - ink), k);
#endif
  if (uVignette > 0.005) {
    float dist = length(vScreenUv - 0.5) * 1.42;
    color *= clamp(1.0 - smoothstep(0.45, 1.15, dist) * uVignette, 0.0, 1.0);
  }
  gl_FragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
}
)";

// Text, stickers, images and picture-in-picture: no colour changes.
constexpr char kOverlayShader[] = R"(
uniform float uOpacity;
uniform vec2 uSize;    // Layer size in pixels.
uniform float uRadius; // Corner radius in pixels.
varying vec2 vTexCoord;
varying vec2 vScreenUv;
void main() {
  vec2 edge = abs(vScreenUv - 0.5) * uSize - (uSize * 0.5 - uRadius);
  float distance = length(max(edge, 0.0)) - uRadius;
  float inside = uRadius > 0.0 ? clamp(0.5 - distance, 0.0, 1.0) : 1.0;
  gl_FragColor = readPicture(vTexCoord) * uOpacity * inside;
}
)";

// Main video: filters, colour changes and effects.
constexpr char kVideoShader[] = R"(uniform sampler2D uLutTexture;
uniform float uHasLut;
uniform float uFilterIntensity;

uniform float uBrightness;
uniform float uContrast;
uniform float uSaturation;
uniform float uWarmth;
uniform float uSharpen;
uniform float uHighlights;
uniform float uShadows;
uniform float uGreenPink;
uniform float uFade;

uniform vec3 uFallbackTint;
uniform float uFallbackContrast;
uniform float uFallbackSaturation;
uniform float uFallbackBrightness;

uniform float uOpacity;
uniform float uIsBlurPass;
uniform float uBlurRadius;
uniform vec2 uTexelSize;

varying vec2 vTexCoord;
varying vec2 vScreenUv;

vec3 sampleVideo(vec2 uv) {
    vec2 safeUv = clamp(uv, 0.0, 1.0);
    return readPicture(safeUv).rgb;
}

vec3 sampleBlurred(vec2 uv, float radius) {
    vec2 off = max(uTexelSize, vec2(0.002)) * radius;
    vec3 sum = sampleVideo(uv) * 0.22;
    sum += sampleVideo(uv + vec2(off.x, 0.0)) * 0.12;
    sum += sampleVideo(uv - vec2(off.x, 0.0)) * 0.12;
    sum += sampleVideo(uv + vec2(0.0, off.y)) * 0.12;
    sum += sampleVideo(uv - vec2(0.0, off.y)) * 0.12;
    sum += sampleVideo(uv + vec2(off.x, off.y) * 1.4) * 0.075;
    sum += sampleVideo(uv + vec2(-off.x, off.y) * 1.4) * 0.075;
    sum += sampleVideo(uv + vec2(off.x, -off.y) * 1.4) * 0.075;
    sum += sampleVideo(uv + vec2(-off.x, -off.y) * 1.4) * 0.075;
    return sum;
}

// Standard 512x512 8x8 3D LUT lookup with smooth trilinear-style blue blend
vec3 applyLut512(vec3 color) {
    float blueColor = clamp(color.b, 0.0, 1.0) * 63.0;
    float slice0 = floor(blueColor);
    float slice1 = min(63.0, slice0 + 1.0);

    vec2 quad0 = vec2(mod(slice0, 8.0), floor(slice0 / 8.0));
    vec2 quad1 = vec2(mod(slice1, 8.0), floor(slice1 / 8.0));

    vec2 texPos0;
    texPos0.x = (quad0.x * 0.125) + 0.5 / 512.0 + ((0.125 - 1.0 / 512.0) * clamp(color.r, 0.0, 1.0));
    texPos0.y = (quad0.y * 0.125) + 0.5 / 512.0 + ((0.125 - 1.0 / 512.0) * clamp(color.g, 0.0, 1.0));

    vec2 texPos1;
    texPos1.x = (quad1.x * 0.125) + 0.5 / 512.0 + ((0.125 - 1.0 / 512.0) * clamp(color.r, 0.0, 1.0));
    texPos1.y = (quad1.y * 0.125) + 0.5 / 512.0 + ((0.125 - 1.0 / 512.0) * clamp(color.g, 0.0, 1.0));

    vec3 c0 = texture2D(uLutTexture, texPos0).rgb;
    vec3 c1 = texture2D(uLutTexture, texPos1).rgb;
    return mix(c0, c1, fract(blueColor));
}

void main() {
    if (uIsBlurPass > 0.5) {
        vec3 blurred = sampleBlurred(vTexCoord, uBlurRadius);
        // Subtle vignette + dimming so foreground frame stands out crisply
        vec2 d = vScreenUv - 0.5;
        float vig = 1.0 - dot(d, d) * 0.65;
        blurred *= clamp(vig * 0.72, 0.25, 0.85);
        gl_FragColor = vec4(blurred * uOpacity, uOpacity);
        return;
    }

    vec2 uv = vTexCoord;
    vec3 color = sampleVideo(uv);
    if (uSharpen > 0.01) {
        vec2 tex = max(uTexelSize, vec2(0.0015));
        vec3 blur = (
            sampleVideo(uv + vec2(tex.x, 0.0)) +
            sampleVideo(uv - vec2(tex.x, 0.0)) +
            sampleVideo(uv + vec2(0.0, tex.y)) +
            sampleVideo(uv - vec2(0.0, tex.y))
        ) * 0.25;
        color = clamp(color + (color - blur) * (uSharpen * 1.4), 0.0, 1.0);
    }

    // Apply real 512x512 RGB LUT or fallback tint curve
    if (uHasLut > 0.5) {
        vec3 lutCol = applyLut512(color);
        color = mix(color, lutCol, clamp(uFilterIntensity, 0.0, 1.0));
    } else {
        vec3 tinted = color * uFallbackTint + uFallbackBrightness;
        tinted = (tinted - 0.5) * uFallbackContrast + 0.5;
        float l = dot(tinted, vec3(0.299, 0.587, 0.114));
        tinted = mix(vec3(l), tinted, uFallbackSaturation);
        color = mix(color, clamp(tinted, 0.0, 1.0), clamp(uFilterIntensity, 0.0, 1.0));
    }

    // User color adjustments
    color += uBrightness;
    color = (color - 0.5) * uContrast + 0.5;
    float luma = dot(color, vec3(0.299, 0.587, 0.114));
    color = mix(vec3(luma), color, uSaturation);
    // Warmth shifts red up / blue down
    color.r += uWarmth * 0.18;
    color.b -= uWarmth * 0.18;
    color += vec3(0.05, -0.12, 0.05) * uGreenPink;
    // Black and white stay where they are; the parts near them move the most.
    color = clamp(color, 0.0, 1.0);
    float light = dot(color, vec3(0.299, 0.587, 0.114));
    float moved = light + 1.8 * light * (1.0 - light) * (uShadows * (1.0 - light) + uHighlights * light);
    color *= moved / max(light, 0.004);
    color = mix(color, color * 0.72 + 0.2, uFade);

    gl_FragColor = vec4(clamp(color, 0.0, 1.0) * uOpacity, uOpacity);
}
)";

}  // namespace trinity

#endif  // TRINITY_ENGINE_SHADERS_H_
