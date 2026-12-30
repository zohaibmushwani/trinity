package com.trinity.sample.camera

/**
 * The shaders of the backdrop stage, for OpenGL ES 2. Places are 0..1 from the top left corner of the picture. The small
 * pictures are [SIDE] pixels wide and high whatever the shape of the camera's picture is, because that is what the finder
 * of people looks at.
 */
internal object BackdropShaders {
    const val SIDE = 256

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
        varying vec2 spot;
        varying vec2 fullSpot;
    """

    /** The camera's picture made small: the average of eight spots, which are averages of four pixels each. */
    const val SHRINK = PRECISE + """
        uniform sampler2D picture;
        uniform vec2 step;
        void main() {
            vec3 sum = vec3(0.0);
            for (int y = 0; y < 4; y++) for (int x = 0; x < 2; x++)
                sum += texture2D(picture, fullSpot + step * (vec2(float(x), float(y)) / vec2(2.0, 4.0) + vec2(-0.25, -0.375))).rgb;
            gl_FragColor = vec4(sum * 0.125, 1.0);
        }
    """

    /** A movement is kept in two bytes, in small pixels. */
    private const val MOVES = """
        const float side = 256.0;
        vec2 unpackMove(vec4 kept) { return (kept.xy * 255.0 - 128.0) / 4.0; }
        vec4 packMove(vec2 move) { return vec4((floor(clamp(move, -31.5, 31.5) * 4.0 + 0.5) + 128.0) / 255.0, 0.0, 1.0); }
    """

    /**
     * Where each part of [now] was in [before]: looks at places all around, first far and coarse, then from [guess] on near
     * and fine. Where nothing tells one place from another, as on a wall, it did not move.
     */
    const val MOVE = PRECISE + MOVES + """
        uniform sampler2D now;
        uniform sampler2D before;
        uniform sampler2D guess;
        uniform float hasGuess;
        uniform float reach;
        float differenceAt(vec2 move) {
            float sum = 0.0;
            for (int y = 0; y < 4; y++) for (int x = 0; x < 4; x++) {
                vec2 at = spot + (vec2(float(x), float(y)) - 1.5) * (hasGuess > 0.5 ? 3.3 : 6.6) / side;
                vec3 away = abs(texture2D(now, at).rgb - texture2D(before, at + move / side).rgb);
                sum += min(away.r + away.g + away.b, 0.5);
            }
            return sum / 16.0;
        }
        void main() {
            vec2 start = hasGuess > 0.5 ? unpackMove(texture2D(guess, spot)) : vec2(0.0);
            vec2 best = start;
            float least = differenceAt(start) - 0.006;
            for (int y = -3; y <= 3; y++) for (int x = -3; x <= 3; x++) {
                vec2 move = start + vec2(float(x), float(y)) * reach;
                float difference = differenceAt(move) + length(move - start) * 0.0015;
                if (difference < least) { least = difference; best = move; }
            }
            gl_FragColor = packMove(best);
        }
    """

    /** Takes for every part the movement that agrees best with those around it, so that a single wrong one has no say. */
    const val AGREE = PRECISE + MOVES + """
        uniform sampler2D moves;
        uniform vec2 step;
        void main() {
            vec4 best = vec4(0.0);
            float least = 1000.0;
            for (int i = 0; i < 9; i++) {
                vec4 mine = texture2D(moves, spot + vec2(mod(float(i), 3.0) - 1.0, floor(float(i) / 3.0) - 1.0) * step);
                float sum = 0.0;
                for (int y = -2; y <= 2; y++) for (int x = -2; x <= 2; x++)
                    sum += distance(mine.xy, texture2D(moves, spot + vec2(float(x), float(y)) * step).xy);
                if (sum < least) { least = sum; best = mine; }
            }
            gl_FragColor = best;
        }
    """

    /**
     * Brings [mask], which belongs to [before], to where things are in [now]: every spot asks the spots around its place of
     * then, and those of its own colour have the say. This also draws the edge of the mask along the edge in the picture.
     */
    const val FOLLOW = PRECISE + MOVES + """
        uniform sampler2D now;
        uniform sampler2D before;
        uniform sampler2D mask;
        uniform sampler2D moves;
        void main() {
            vec3 color = texture2D(now, spot).rgb;
            vec2 move = unpackMove(texture2D(moves, spot)) / side;
            float sum = 0.0;
            float weights = 0.0;
            for (int i = 0; i < 40; i++) {
                float away = sqrt((float(i) + 0.5) / 40.0);
                float turn = float(i) * 2.39996;
                vec2 at = spot + move + vec2(cos(turn), sin(turn)) * away * 9.0 / side;
                vec3 other = texture2D(before, at).rgb - color;
                float weight = exp(-dot(other, other) * 200.0 - away * away * 1.5);
                sum += texture2D(mask, at).r * weight;
                weights += weight;
            }
            // The spot itself, if it still looks like then, knows better than all others.
            vec3 itself = texture2D(before, spot + move).rgb - color;
            float loyal = 0.02 + 2.0 * exp(-dot(itself, itself) * 100.0);
            float share = (sum + texture2D(mask, spot + move).r * loyal) / (weights + loyal);
            gl_FragColor = vec4(color, share);
        }
    """

    /** Puts what the finder says now together with what was known, so that the edge does not tremble. */
    const val REMEMBER = PRECISE + """
        uniform sampler2D known;
        uniform sampler2D found;
        uniform float isFirst;
        void main() {
            // The finder is seldom less than half sure of a person, but often of a chair.
            float fresh = smoothstep(0.3, 0.9, texture2D(found, spot).r);
            float old = texture2D(known, spot).a;
            float change = abs(fresh - old);
            float trust = max(isFirst, mix(0.4, 1.0, smoothstep(0.15, 0.5, change)));
            float share = mix(old, fresh, trust);
            gl_FragColor = vec4(share, share, share, share);
        }
    """

    /** What surely belongs to the person ([isPerson] 1) or to the room (0), with how sure in the alpha. */
    const val SORT = PRECISE + """
        uniform sampler2D known;
        uniform float isPerson;
        void main() {
            vec4 here = texture2D(known, spot);
            float sure = mix(1.0 - smoothstep(0.02, 0.12, here.a), smoothstep(0.88, 0.98, here.a), isPerson);
            gl_FragColor = vec4(here.rgb * sure, sure);
        }
    """

    /** How far the colours that are sure are from [mean] around them: little on a plain wall, much on a bookshelf. */
    const val STRAY = PRECISE + """
        uniform sampler2D known;
        uniform sampler2D mean;
        uniform float isPerson;
        void main() {
            vec4 here = texture2D(known, spot);
            float sure = mix(1.0 - smoothstep(0.02, 0.12, here.a), smoothstep(0.88, 0.98, here.a), isPerson);
            float away = min(length(here.rgb - texture2D(mean, spot).rgb) * 2.0, 1.0);
            gl_FragColor = vec4(vec3(away) * sure, sure);
        }
    """

    /** Spreads what is sure over the spots that are not. */
    const val SPREAD = PRECISE + """
        uniform sampler2D sorted;
        void main() {
            vec4 sum = vec4(0.0001);
            float share = 1.0;
            for (int i = 1; i < 8; i++) {
                sum += texture2D(sorted, spot, float(i)) * share;
                share *= 0.2;
            }
            gl_FragColor = vec4(sum.rgb / sum.a, 1.0);
        }
    """

    /** The room alone, for the lens: spots of the person have no weight, so that their colour does not run into the blur. */
    const val ROOM = PRECISE + """
        uniform sampler2D picture;
        uniform sampler2D known;
        uniform vec2 step;
        void main() {
            vec3 color = (texture2D(picture, fullSpot + step).rgb + texture2D(picture, fullSpot - step).rgb +
                texture2D(picture, fullSpot + vec2(step.x, -step.y)).rgb + texture2D(picture, fullSpot + vec2(-step.x, step.y)).rgb) * 0.25;
            float free = 1.0 - smoothstep(0.02, 0.3, texture2D(known, spot).a);
            gl_FragColor = vec4(color * free, free);
        }
    """

    /**
     * What a wide open lens makes of the room: every spot is the average of a disc around it, of light and not of colour
     * numbers, and bright lights win, so that they become discs. [wide] is how far it reaches to the side and up.
     */
    const val LENS = PRECISE + """
        uniform sampler2D room;
        uniform sampler2D spread;
        uniform vec2 wide;
        void main() {
            vec3 far = texture2D(spread, spot).rgb;
            vec4 sum = vec4(far * far, 1.0) * 0.02;
            for (int i = 0; i < 32; i++) {
                float turn = float(i) * 2.39996;
                vec4 there = texture2D(room, spot + vec2(cos(turn), sin(turn)) * sqrt((float(i) + 0.5) / 32.0) * wide);
                vec3 color = there.rgb / max(there.a, 0.004);
                float light = dot(color, vec3(0.3, 0.6, 0.1));
                light *= light;
                sum += vec4(color * color, 1.0) * there.a * (0.4 + 5.0 * light * light * light);
            }
            gl_FragColor = vec4(sqrt(sum.rgb / sum.a), 1.0);
        }
    """

    /** Closes the gaps between the spots that [LENS] looked at. */
    const val EVEN = PRECISE + """
        uniform sampler2D picture;
        uniform vec2 wide;
        void main() {
            vec3 sum = texture2D(picture, spot).rgb;
            for (int i = 0; i < 12; i++) {
                float turn = float(i) * 2.39996;
                sum += texture2D(picture, spot + vec2(cos(turn), sin(turn)) * sqrt((float(i) + 0.5) / 12.0) * wide).rgb;
            }
            gl_FragColor = vec4(sum / 13.0, 1.0);
        }
    """

    /** How much of each spot is the person, in full size, and the person's own colour there on the new background. */
    const val COMPOSE = PRECISE + """
        uniform sampler2D picture;
        uniform sampler2D known;
        uniform sampler2D person;
        uniform sampler2D room;
        uniform sampler2D personStray;
        uniform sampler2D roomStray;
        uniform sampler2D backdrop;
        uniform float flip;
        uniform float amount;
        void main() {
            vec3 color = texture2D(picture, fullSpot).rgb;
            float rough = texture2D(known, spot).a;
            vec3 mine = texture2D(person, spot).rgb;
            vec3 behind = texture2D(room, spot).rgb;
            float share = rough;
            float trust = 0.0;
            if (rough > 0.02 && rough < 0.98) {
                float stray = (texture2D(personStray, spot).r + texture2D(roomStray, spot).r) * 0.5;
                float exactness = 200.0 / (1.0 + stray * stray * 1500.0);
                float sum = rough * 0.05;
                float weights = 0.05;
                for (int i = 0; i < 12; i++) {
                    float turn = float(i) * 2.39996;
                    vec4 other = texture2D(known, spot + vec2(cos(turn), sin(turn)) * sqrt((float(i) + 0.5) / 12.0) * 2.5 / 256.0);
                    vec3 away = other.rgb - color;
                    float weight = exp(-dot(away, away) * exactness);
                    sum += other.a * weight;
                    weights += weight;
                }
                rough = sum / weights;
                vec3 between = mine - behind;
                float apart = dot(between, between);
                float exact = clamp(dot(color - behind, between) / (apart + 0.002), 0.0, 1.0);
                float isEdge = smoothstep(0.03, 0.2, rough) * (1.0 - smoothstep(0.8, 0.97, rough));
                trust = smoothstep(1.5, 4.0, sqrt(apart) / (stray + 0.03));
                share = mix(rough, exact, isEdge * trust);
            }
            share = smoothstep(0.1, 0.97, share);
            vec3 behindNow = texture2D(backdrop, vec2(mix(spot.x, 1.0 - spot.x, flip), spot.y)).rgb;
            vec3 cleaned = clamp(color - (1.0 - share) * behind, 0.0, share);
            vec3 pulled = mix(color, mine, 1.0 - share) * share;
            vec3 own = mix(pulled, cleaned, trust);
            gl_FragColor = vec4(mix(color, own + (1.0 - share) * behindNow, amount), 1.0);
        }
    """
}
