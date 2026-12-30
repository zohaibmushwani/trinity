package com.trinity.sample.camera

/** The shaders of the face stage, for OpenGL ES 2. Places are 0..1 from the top left corner of the picture. */
internal object FaceShaders {
    /** [up] is 1 for a target that has the bottom row first, like the camera's texture, and -1 for the small pictures. */
    const val PLACE = """
        attribute vec2 place;
        uniform float up;
        varying vec2 spot;
        varying vec2 fullSpot;
        void main() {
            spot = place;
            fullSpot = vec2(place.x, 1.0 - place.y);
            gl_Position = vec4(place.x * 2.0 - 1.0, (1.0 - place.y * 2.0) * up, 0.0, 1.0);
        }
    """

    private const val PRECISE = """
        #ifdef GL_FRAGMENT_PRECISION_HIGH
        precision highp float;
        #else
        precision mediump float;
        #endif
    """

    /** The picture as it is. */
    const val COPY = PRECISE + """
        uniform sampler2D picture;
        varying vec2 fullSpot;
        void main() { gl_FragColor = vec4(texture2D(picture, fullSpot).rgb, 1.0); }
    """

    /** The picture made small: the average of four spots, which are averages of four pixels each. */
    const val SHRINK = PRECISE + """
        uniform sampler2D picture;
        uniform vec2 step;
        varying vec2 fullSpot;
        void main() {
            vec3 sum = texture2D(picture, fullSpot + step).rgb + texture2D(picture, fullSpot - step).rgb +
                texture2D(picture, fullSpot + vec2(step.x, -step.y)).rgb + texture2D(picture, fullSpot + vec2(-step.x, step.y)).rgb;
            gl_FragColor = vec4(sum * 0.25, 1.0);
        }
    """

    /**
     * Smooths along one line, but only over what has nearly the same colour, so that edges stay. The second time it also
     * says how much a spot looks like the person's own skin, which keeps hair, glasses and the background out.
     */
    const val SMOOTH = PRECISE + """
        uniform sampler2D picture;
        uniform vec2 step;
        uniform vec3 skin;
        uniform float isLast;
        varying vec2 spot;
        vec4 sum;
        vec3 middle;
        void add(vec2 at, float weight) {
            vec3 color = texture2D(picture, at).rgb;
            vec3 away = color - middle;
            float same = weight * exp(-dot(away, away) * 90.0);
            sum += vec4(color * same, same);
        }
        void main() {
            middle = texture2D(picture, spot).rgb;
            sum = vec4(middle, 1.0);
            add(spot + step, 0.93); add(spot - step, 0.93);
            add(spot + step * 2.0, 0.75); add(spot - step * 2.0, 0.75);
            add(spot + step * 3.0, 0.52); add(spot - step * 3.0, 0.52);
            add(spot + step * 4.0, 0.31); add(spot - step * 4.0, 0.31);
            vec3 color = sum.rgb / sum.a;
            const vec3 light = vec3(0.299, 0.587, 0.114);
            float bright = dot(color, light);
            float wanted = max(dot(skin, light), 0.05);
            // The tint without the brightness, so that shade on a cheek is still skin.
            vec3 tint = color / max(bright, 0.04) - skin / wanted;
            float looksLikeSkin = (1.0 - smoothstep(0.05, 0.5, dot(tint, tint))) * smoothstep(0.3, 0.62, bright / wanted);
            gl_FragColor = vec4(color, mix(1.0, looksLikeSkin, isLast));
        }
    """

    /** The strength of the mask, for the alpha of a picture. */
    const val MASK_PLACE = """
        attribute vec3 place;
        varying float strength;
        void main() {
            strength = place.z;
            gl_Position = vec4(place.x * 2.0 - 1.0, place.y * 2.0 - 1.0, 0.0, 1.0);
        }
    """
    const val MASK = """
        precision mediump float;
        varying float strength;
        void main() { gl_FragColor = vec4(0.0, 0.0, 0.0, strength * strength * (3.0 - 2.0 * strength)); }
    """

    /**
     * Puts the better skin into the picture. Smooth: only the difference between the two small pictures is added, so the
     * finest detail of the large one stays, and a part of it is taken away with the rest. Bright: middle tones are lifted
     * most, by the same step on dark and on light skin; each spot is multiplied, so it keeps its colour and its detail,
     * and blotches come a little closer to the person's own skin colour.
     */
    const val SKIN = PRECISE + """
        uniform sampler2D picture;
        uniform sampler2D before;
        uniform sampler2D after;
        uniform sampler2D face;
        uniform vec3 skin;
        uniform float amount;
        uniform float bright;
        varying vec2 spot;
        varying vec2 fullSpot;
        void main() {
            vec3 color = texture2D(picture, fullSpot).rgb;
            vec3 small = texture2D(before, spot).rgb;
            vec4 smoothed = texture2D(after, spot);
            vec3 fine = (color - small) * (1.0 - 0.35 * amount);
            vec3 result = mix(color, smoothed.rgb + fine, smoothed.a * amount);
            const vec3 light = vec3(0.299, 0.587, 0.114);
            float own = max(dot(smoothed.rgb, light), 0.04);
            float usual = max(dot(skin, light), 0.04);
            float lifted = own + bright * (0.26 * own * (1.0 - own) + 0.16 * clamp(usual - own, 0.0, 0.25 * usual));
            vec3 even = clamp((skin / usual) / (smoothed.rgb / own), 0.8, 1.25);
            vec3 gain = lifted / own * mix(vec3(1.0), even, 0.3 * bright);
            // Lighter is the whole face, also round the eyes and the mouth, or they would get dark rings.
            vec3 tint = small / max(dot(small, light), 0.04) - skin / usual;
            float where = texture2D(face, spot).a * (1.0 - smoothstep(0.1, 0.7, dot(tint, tint))) * smoothstep(0.15, 0.6, own / usual);
            gl_FragColor = vec4(result * mix(vec3(1.0), gain, where), 1.0);
        }
    """

    /** [MakeupMesh]: where, how strong and on what, and by how much the picture is multiplied. */
    const val MAKEUP_PLACE = """
        attribute vec4 place;
        attribute vec3 gain;
        varying vec2 spot;
        varying vec2 fullSpot;
        varying vec2 look;
        varying vec3 change;
        void main() {
            spot = place.xy;
            fullSpot = vec2(place.x, 1.0 - place.y);
            look = place.zw;
            change = gain;
            gl_Position = vec4(place.x * 2.0 - 1.0, 1.0 - place.y * 2.0, 0.0, 1.0);
        }
    """

    /**
     * The colour to multiply the picture with, halved, because a colour cannot be more than 1. On the skin it leaves out
     * hair and background, on the lips it leaves out teeth, the dark of the mouth and the white of a shine.
     */
    const val MAKEUP = PRECISE + """
        uniform sampler2D picture;
        uniform sampler2D before;
        uniform vec3 skin;
        uniform vec3 lips;
        varying vec2 spot;
        varying vec2 fullSpot;
        varying vec2 look;
        varying vec3 change;
        const vec3 light = vec3(0.299, 0.587, 0.114);
        float vivid(vec3 color) {
            float most = max(color.r, max(color.g, color.b));
            return (most - min(color.r, min(color.g, color.b))) / max(most, 0.05);
        }
        void main() {
            float strength = look.x * look.x * (3.0 - 2.0 * look.x);
            if (look.y < 0.5) {
                vec3 color = texture2D(before, spot).rgb;
                float bright = dot(color, light);
                float wanted = max(dot(skin, light), 0.05);
                vec3 tint = color / max(bright, 0.04) - skin / wanted;
                strength *= (1.0 - smoothstep(0.1, 0.7, dot(tint, tint))) * smoothstep(0.2, 0.5, bright / wanted);
            } else if (look.y < 1.5) {
                vec3 color = texture2D(picture, fullSpot).rgb;
                strength *= smoothstep(0.25, 0.65, vivid(color) / max(vivid(lips), 0.08)) *
                    smoothstep(0.2, 0.45, dot(color, light) / max(dot(lips, light), 0.05));
            }
            gl_FragColor = vec4(mix(vec3(1.0), change, strength) * 0.5, 1.0);
        }
    """

    const val STICKER_PLACE = """
        attribute vec2 place;
        attribute vec2 inSheet;
        attribute vec2 tone;
        varying vec2 spot;
        varying vec2 look;
        void main() {
            spot = inSheet;
            look = tone;
            gl_Position = vec4(place.x * 2.0 - 1.0, 1.0 - place.y * 2.0, 0.0, 1.0);
        }
    """
    /** The drawings have their alpha already in their colours. */
    const val STICKER = """
        precision mediump float;
        uniform sampler2D sheet;
        varying vec2 spot;
        varying vec2 look;
        void main() { gl_FragColor = texture2D(sheet, spot) * vec4(vec3(look.y), 1.0) * look.x; }
    """
}
