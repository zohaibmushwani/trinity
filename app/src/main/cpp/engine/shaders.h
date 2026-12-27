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
uniform float uVignette;
uniform float uSharpen;

uniform vec3 uFallbackTint;
uniform float uFallbackContrast;
uniform float uFallbackSaturation;
uniform float uFallbackBrightness;

uniform int uEffectType;
uniform float uTime;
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

float hash12(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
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
    vec3 color;
    float t = uTime;

    // Effect Type IDs match GlEffectType.ordinal
    // 0:NONE 1:FLASH_WHITE 2:SPLIT_2 3:SPLIT_3 4:SPLIT_4 5:SPLIT_6 6:SPLIT_9
    // 7:MONO_SPLIT 8:BLUR_SPLIT 9:SOUL_SCALE 10:SHAKE 11:GLITCH 12:ZOOM_IN_OUT
    // 13:VINTAGE_70S 14:X_SIGNAL 15:RED_BLUE_VERTIGO
    if (uEffectType == 2) {
        vec2 s = vec2(uv.x, fract(uv.y * 2.0));
        color = sampleVideo(s);
    } else if (uEffectType == 3) {
        vec2 s = vec2(uv.x, fract(uv.y * 3.0));
        color = sampleVideo(s);
    } else if (uEffectType == 4) {
        vec2 s = fract(uv * 2.0);
        color = sampleVideo(s);
    } else if (uEffectType == 5) {
        vec2 s = vec2(fract(uv.x * 2.0), fract(uv.y * 3.0));
        color = sampleVideo(s);
    } else if (uEffectType == 6) {
        vec2 s = fract(uv * 3.0);
        color = sampleVideo(s);
    } else if (uEffectType == 7) {
        vec2 s = vec2(uv.x, fract(uv.y * 3.0));
        color = sampleVideo(s);
        float band = floor(uv.y * 3.0);
        if (band < 0.5 || band > 1.5) {
            float gray = dot(color, vec3(0.299, 0.587, 0.114));
            color = vec3(gray);
        }
    } else if (uEffectType == 8) {
        if (uv.y < 0.25 || uv.y > 0.75) {
            color = sampleBlurred(uv, 6.0);
        } else {
            color = sampleVideo(uv);
        }
    } else if (uEffectType == 9) {
        // Soul scale echoing ghost zoom
        float phase = fract(t * 1.4);
        float scale = 1.0 + phase * 0.65;
        vec2 ghostUv = (uv - 0.5) / scale + 0.5;
        vec3 base = sampleVideo(uv);
        vec3 ghost = sampleVideo(ghostUv);
        float alpha = (1.0 - phase) * 0.65;
        color = mix(base, ghost, alpha);
    } else if (uEffectType == 10) {
        // Shake RGB split + pulse zoom
        float pulse = fract(t * 2.2);
        float zoom = 1.0 + sin(pulse * 3.14159) * 0.16;
        vec2 zUv = (uv - 0.5) / zoom + 0.5;
        float shift = 0.015 * sin(pulse * 3.14159);
        float r = sampleVideo(zUv + vec2(shift, 0.0)).r;
        float g = sampleVideo(zUv).g;
        float b = sampleVideo(zUv - vec2(shift, 0.0)).b;
        color = vec3(r, g, b);
    } else if (uEffectType == 11) {
        // Glitch / skinNeedling scanline jitter + RGB drift
        float jitter = hash12(vec2(floor(uv.y * 28.0), floor(t * 18.0)));
        float offsetX = (jitter - 0.5) * 0.065 * step(0.62, jitter);
        float r = sampleVideo(uv + vec2(offsetX + 0.012, 0.0)).r;
        float g = sampleVideo(uv + vec2(offsetX, 0.0)).g;
        float b = sampleVideo(uv + vec2(offsetX - 0.012, 0.0)).b;
        color = vec3(r, g, b);
        float scan = 0.92 + 0.08 * sin(uv.y * 160.0 + t * 40.0);
        color *= scan;
    } else if (uEffectType == 12) {
        // Smooth zoom in/out breathing
        float zoom = 1.0 + (0.5 - 0.5 * cos(t * 3.14159 * 1.4)) * 0.35;
        vec2 zUv = (uv - 0.5) / zoom + 0.5;
        color = sampleVideo(zUv);
    } else if (uEffectType == 13) {
        // 70s VHS warm fade, jitter & subtle film grain
        float roll = sin(t * 6.0) * 0.004;
        vec2 vUv = uv + vec2(roll, 0.0);
        color = sampleVideo(vUv);
        float luma = dot(color, vec3(0.299, 0.587, 0.114));
        color = mix(vec3(luma), color, 0.72);
        color = color * vec3(1.12, 1.01, 0.84) + vec3(0.05, 0.02, -0.02);
        float grain = (hash12(uv * 240.0 + t * 13.0) - 0.5) * 0.08;
        color += grain;
        color *= (0.95 + 0.05 * sin(uv.y * 220.0));
    } else if (uEffectType == 14) {
        // X-Signal cyan/red horizontal drift
        float wave = sin(t * 14.0 + uv.y * 22.0) * 0.008;
        float r = sampleVideo(uv + vec2(wave + 0.018, 0.004)).r;
        float g = sampleVideo(uv + vec2(wave, 0.0)).g;
        float b = sampleVideo(uv - vec2(wave + 0.018, 0.004)).b;
        color = vec3(r, g, b);
    } else if (uEffectType == 15) {
        // Red/Blue Vertigo dual offset + subtle sway
        float sway = sin(t * 5.0) * 0.02;
        float r = sampleVideo(uv + vec2(sway + 0.02, 0.006)).r;
        float g = sampleVideo(uv).g;
        float b = sampleVideo(uv - vec2(sway + 0.02, 0.006)).b;
        color = vec3(r * 1.1, g * 0.92, b * 1.15);
    } else {
        color = sampleVideo(uv);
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
    }

    // Flash white overlay burst
    if (uEffectType == 1) {
        float flash = pow(max(0.0, sin(fract(t * 2.5) * 3.14159)), 2.2) * 0.85;
        color = mix(color, vec3(1.0), flash);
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

    // Vignette
    if (uVignette > 0.005) {
        vec2 d = vScreenUv - 0.5;
        float dist = length(d) * 1.42;
        float vig = 1.0 - smoothstep(0.45, 1.15, dist) * uVignette;
        color *= clamp(vig, 0.0, 1.0);
    }

    gl_FragColor = vec4(clamp(color, 0.0, 1.0) * uOpacity, uOpacity);
}
)";

}  // namespace trinity

#endif  // TRINITY_ENGINE_SHADERS_H_
