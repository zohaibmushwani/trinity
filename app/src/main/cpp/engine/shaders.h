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

constexpr char kGradientShader[] = R"(
varying vec2 vScreenUv;
uniform vec3 uColorTop;
uniform vec3 uColorBottom;
void main() {
  gl_FragColor = vec4(mix(uColorBottom, uColorTop, vScreenUv.y), 1.0);
}
)";

// Mixes two finished pictures. y goes up. The cards in TransitionPanel.kt draw
// the same movements for choosing.
constexpr char kTransitionShader[] = R"(
uniform sampler2D uFrom;
uniform sampler2D uTo;
uniform int uKind;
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

void main() {
  vec2 uv = vScreenUv;
  float p = uProgress;
  float e = p * p * (3.0 - 2.0 * p);
  vec3 color;
  // Same order as TransitionPreset: 1 fade through black, 2 dissolve, 3 slide,
  // 4 zoom, 5 flash, 6 slide up, 7 wipe, 8 circle, 9 spin.
  if (uKind == 1) {
    color = p < 0.5 ? from(uv) * (1.0 - 2.0 * p) : to(uv) * (2.0 * p - 1.0);
  } else if (uKind == 3) {
    color = uv.x + e < 1.0 ? from(uv + vec2(e, 0.0)) : to(uv + vec2(e - 1.0, 0.0));
  } else if (uKind == 4) {
    color = mix(from(turned(uv, 0.0, 1.0 + e * 1.4)), to(uv), smoothstep(0.35, 0.85, p));
  } else if (uKind == 5) {
    color = p < 0.5 ? mix(from(uv), vec3(1.0), 2.0 * p) : mix(vec3(1.0), to(uv), 2.0 * p - 1.0);
  } else if (uKind == 6) {
    color = uv.y >= e ? from(uv - vec2(0.0, e)) : to(uv + vec2(0.0, 1.0 - e));
  } else if (uKind == 7) {
    float edge = e * 1.1 - 0.05;
    color = mix(to(uv), from(uv), smoothstep(edge - 0.05, edge + 0.05, uv.x));
  } else if (uKind == 8) {
    float far = length(vec2(uAspect, 1.0)) * 0.5;
    float d = length((uv - 0.5) * vec2(uAspect, 1.0)) / far;
    float edge = e * 1.06 - 0.03;
    color = mix(to(uv), from(uv), smoothstep(edge - 0.03, edge + 0.03, d));
  } else if (uKind == 9) {
    // The zoom is always large enough to keep the corners out of sight.
    float zoom = 1.0 + 1.6 * sin(p * 3.14159265);
    vec3 a = from(turned(uv, p * 1.5707963, zoom));
    vec3 b = to(turned(uv, (p - 1.0) * 1.5707963, zoom));
    color = mix(a, b, smoothstep(0.42, 0.58, p));
  } else {
    color = mix(from(uv), to(uv), p);
  }
  gl_FragColor = vec4(color, 1.0);
}
)";

// Effects and vignette. They work on the finished main picture, background
// included, so they always cover the whole frame and are never sideways.
constexpr char kEffectShader[] = R"(
uniform sampler2D uTexture;
uniform int uEffectType;
uniform float uTime;
uniform float uAspect;  // Width divided by height.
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

void main() {
  vec2 uv = vScreenUv;
  float t = uTime;
  vec3 color;
  // GlEffectType.ordinal: 0 none, 1 flash, 2..6 split in 2, 3, 4, 6, 9,
  // 7 mono split, 8 blur split, 9 soul, 10 shake, 11 glitch, 12 zoom,
  // 13 70s, 14 x-signal, 15 vertigo.
  if (uEffectType == 1) {
    float flash = pow(max(0.0, sin(fract(t * 2.5) * 3.14159)), 2.2) * 0.85;
    color = mix(pick(uv), vec3(1.0), flash);
  } else if (uEffectType == 2) {
    color = pick(cell(uv, 1.0, 2.0));
  } else if (uEffectType == 3) {
    color = pick(cell(uv, 1.0, 3.0));
  } else if (uEffectType == 4) {
    color = pick(cell(uv, 2.0, 2.0));
  } else if (uEffectType == 5) {
    color = pick(cell(uv, 2.0, 3.0));
  } else if (uEffectType == 6) {
    color = pick(cell(uv, 3.0, 3.0));
  } else if (uEffectType == 7) {
    color = pick(cell(uv, 1.0, 3.0));
    if (abs(uv.y - 0.5) > 0.1667) color = vec3(grey(color));
  } else if (uEffectType == 8) {
    color = abs(uv.y - 0.5) > 0.25 ? blurred(zoomed(uv, 1.3)) * 0.85 : pick(uv);
  } else if (uEffectType == 9) {
    float phase = fract(t * 1.4);
    color = mix(pick(uv), pick(zoomed(uv, 1.0 + phase * 0.65)), (1.0 - phase) * 0.65);
  } else if (uEffectType == 10) {
    float beat = sin(fract(t * 2.2) * 3.14159);
    color = split(zoomed(uv, 1.04 + beat * 0.14), 0.015 * beat, 0.0);
  } else if (uEffectType == 11) {
    float jitter = hash12(vec2(floor(uv.y * 28.0), floor(t * 18.0)));
    float shift = (jitter - 0.5) * 0.065 * step(0.62, jitter);
    color = split(zoomed(uv, 1.1) + vec2(shift, 0.0), 0.012, 0.0);
    color *= 0.92 + 0.08 * sin(uv.y * 160.0 + t * 40.0);
  } else if (uEffectType == 12) {
    color = pick(zoomed(uv, 1.0 + (0.5 - 0.5 * cos(t * 3.14159 * 1.4)) * 0.35));
  } else if (uEffectType == 13) {
    color = pick(zoomed(uv, 1.02) + vec2(sin(t * 6.0) * 0.004, 0.0));
    color = mix(vec3(grey(color)), color, 0.72);
    color = color * vec3(1.12, 1.01, 0.84) + vec3(0.05, 0.02, -0.02);
    color += (hash12(uv * 240.0 + t * 13.0) - 0.5) * 0.08;
    color *= 0.95 + 0.05 * sin(uv.y * 220.0);
  } else if (uEffectType == 14) {
    float wave = sin(t * 14.0 + uv.y * 22.0) * 0.008;
    color = split(zoomed(uv, 1.08), wave + 0.018, 0.004);
  } else if (uEffectType == 15) {
    color = split(zoomed(uv, 1.1), sin(t * 5.0) * 0.02 + 0.02, 0.006) * vec3(1.1, 0.92, 1.15);
  } else {
    color = pick(uv);
  }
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
  gl_FragColor = texture2D(uTexture, vTexCoord) * uOpacity * inside;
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
    return texture2D(uTexture, safeUv).rgb;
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

    gl_FragColor = vec4(clamp(color, 0.0, 1.0) * uOpacity, uOpacity);
}
)";

}  // namespace trinity

#endif  // TRINITY_ENGINE_SHADERS_H_
