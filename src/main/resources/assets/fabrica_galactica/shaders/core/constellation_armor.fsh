#version 150

// The whole armor in one go: its skin, and the light over it. In Sampler1 the top half has the neon and,
// in alpha, the material; the bottom half has the relief.
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform mat4 ProjMat;
uniform vec4 ColorModulator;
uniform vec4 FogColor;
uniform float FogStart;
uniform float FogEnd;
uniform float GameTime;

in vec3 view;
in vec3 side;
in vec2 uv;
in vec4 state;
in vec3 lamp;
flat in vec3 first;
flat in vec3 second;

out vec4 fragColor;

const vec2 SIZE = vec2(512.0, 256.0);
const vec3 CYAN = vec3(0.25, 0.85, 1.0);
const vec3 VIOLET = vec3(0.52, 0.25, 1.0);
const vec3 MAGENTA = vec3(1.0, 0.36, 0.94);

float hash(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

float smoothNoise(vec2 p) {
    vec2 cell = floor(p);
    vec2 f = p - cell;
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(cell), hash(cell + vec2(1.0, 0.0)), f.x), mix(hash(cell + vec2(0.0, 1.0)), hash(cell + vec2(1.0, 1.0)), f.x), f.y);
}

// What the metal mirrors: a dark sky with a bright horizon and two strips of light passing by.
vec3 mirror(vec3 r, float time) {
    float up = r.y * 0.5 + 0.5;
    vec3 sky = mix(vec3(0.10, 0.03, 0.22), vec3(0.16, 0.42, 0.75), smoothstep(0.35, 1.0, up));
    float horizon = exp(-14.0 * (r.y - 0.12) * (r.y - 0.12));
    float strip = pow(max(0.0, sin(r.x * 3.2 + r.y * 1.7 - time * 0.9)), 18.0);
    float second = pow(max(0.0, sin(r.x * 2.1 - r.y * 2.6 + time * 0.55 + 2.0)), 26.0);
    return sky + horizon * vec3(0.55, 0.45, 0.85) + strip * vec3(1.0, 0.97, 0.92) * 1.5 + second * vec3(0.5, 0.95, 1.0) * 1.2;
}

// Trades the cyan and the magenta of the drawing for the chosen colors. Gold and the dark plates stay.
vec3 paint(vec3 c) {
    if (first + second == vec3(0.0)) {
        return c;
    }
    float top = max(c.r, max(c.g, c.b));
    float low = min(c.r, min(c.g, c.b));
    float gold = smoothstep(0.10, 0.30, (min(c.r, c.g) - c.b) / max(top, 0.001));
    float hue = clamp(0.5 + (c.r - c.g) / max(top - low, 0.001) * 0.5, 0.0, 1.0);
    vec3 color = mix(first, second, smoothstep(0.25, 0.75, hue));
    float white = low / max(top, 0.001);
    float vivid = smoothstep(0.10, 0.40, top - low);
    return mix(c, mix(color, vec3(1.0), white * white) * top, vivid * (1.0 - gold));
}

void main() {
    vec4 skin = texture(Sampler1, vec2(uv.x, uv.y * 0.5));
    float material = skin.a * 255.0;
    skin.rgb = paint(skin.rgb);
    if (material < 32.0) {
        discard;
    }
    float time = GameTime * 1200.0;
    vec3 eye = ProjMat[3][3] == 0.0 ? normalize(-view) : vec3(0.0, 0.0, 1.0);
    vec3 face = normalize(side);
    if (dot(face, eye) < 0.0) {
        face = -face;
    }

    // Which way the texture runs over this face.
    vec3 px = dFdx(view);
    vec3 py = dFdy(view);
    vec2 ux = dFdx(uv);
    vec2 uy = dFdy(uv);
    vec3 t = px * uy.y - py * ux.y;
    vec3 b = py * ux.x - px * uy.x;
    float turn = ux.x * uy.y - uy.x * ux.y;
    t = normalize(t * sign(turn) + 1.0e-9);
    b = normalize(b * sign(turn) + 1.0e-9);

    vec3 relief = texture(Sampler1, vec2(uv.x, uv.y * 0.5 + 0.5)).xyz * 2.0 - 1.0;
    vec3 n = normalize(face * max(relief.z, 0.05) + t * relief.x + b * relief.y);
    float facing = clamp(dot(n, eye), 0.0, 1.0);
    float edge = pow(1.0 - facing, 3.0);
    vec3 r = reflect(-eye, n);
    vec3 shine = mirror(r, time);
    vec3 key = normalize(vec3(-0.45, 0.75, 0.55));
    float glint = pow(max(0.0, dot(r, key)), 26.0);
    float lit = 0.45 + 0.55 * state.w;

    vec2 texel = uv * SIZE;
    vec2 cell = floor(texel);
    // A wave of energy running through the lines.
    float wave = 0.5 + 0.5 * sin((texel.x + texel.y * 1.6) * 0.14 - time * 4.2);
    wave = wave * wave * wave;
    bool own = first + second != vec3(0.0);
    vec3 cyan = own ? first : CYAN;
    vec3 magenta = own ? second : MAGENTA;
    vec3 violet = own ? mix(first, second, 0.5) * 0.8 : VIOLET;
    vec3 rim = mix(cyan, magenta, 0.5 + 0.5 * sin(time * 0.7 + view.y * 2.0 + face.x * 1.5));
    vec3 light;

    if (material > 224.0) {
        light = skin.rgb * (0.95 + 1.15 * wave + 0.8 * state.y) + vec3(0.75) * wave * wave;
    } else if (material > 160.0) {
        // Crystal: bright inside, clear edges, facets that flash.
        vec3 through = mirror(refract(-eye, n, 0.62), time * 1.4 + hash(cell) * 0.4);
        float breath = 0.7 + 0.3 * sin(time * 2.4 + texel.x * 0.05);
        float flash = pow(hash(cell + floor(time * 5.0) * 7.0), 34.0);
        float facet = 0.5 + 0.5 * dot(n, normalize(vec3(-0.75, 0.35, 0.55)));
        light = skin.rgb * (0.10 + 0.55 * facet * facet * breath + 0.45 * dot(through, vec3(0.33)) + 0.5 * state.y) + shine * edge * 0.6 + vec3(glint * 0.9 + flash * 1.3) + rim * edge * 0.7;
    } else if (material > 96.0) {
        light = shine * vec3(1.15, 0.72, 0.26) * 0.95 * lit + vec3(1.0, 0.86, 0.55) * glint * 1.5 + skin.rgb * (0.35 + 0.3 * wave);
    } else {
        light = skin.rgb * (0.34 + 0.42 * wave) + shine * vec3(0.62, 0.60, 1.0) * (0.24 + 0.9 * edge) * 0.8 * lit + vec3(0.6, 0.7, 1.0) * glint * 0.8;
        if (state.z > 0.5) {
            // A galaxy seen through the plates: the deeper the layer, the slower it follows.
            vec3 look = vec3(dot(eye, t), dot(eye, b), max(0.25, dot(eye, face)));
            vec2 slide = look.xy / look.z;
            float cloud = smoothNoise((texel - slide * 26.0) * 0.055 + vec2(time * 0.10, -time * 0.06));
            cloud *= smoothNoise((texel - slide * 18.0) * 0.12 - vec2(time * 0.05, 0.0));
            light += mix(violet, cyan, smoothNoise((texel - slide * 30.0) * 0.03 + 9.0)) * smoothstep(0.20, 0.70, cloud) * 0.42;
            for (int i = 0; i < 3; i++) {
                float deep = 6.0 + 9.0 * float(i);
                vec2 star = floor(texel - slide * deep) + float(i) * 57.0;
                float seed = hash(star);
                float twinkle = 0.45 + 0.55 * sin(time * (1.5 + seed * 3.0) + seed * 90.0);
                light += mix(vec3(1.0), seed > 0.997 ? magenta : cyan, 0.45) * step(0.9925, seed) * twinkle * (1.15 - 0.28 * float(i));
            }
        }
        light += rim * edge * 0.7;
    }
    float far = length(view);
    float fog = far <= FogStart ? 1.0 : far < FogEnd ? smoothstep(FogEnd, FogStart, far) : 0.0;
    vec3 color = paint(texture(Sampler0, uv).rgb) * lamp + light * (0.12 + 0.88 * state.x) * (1.0 + 0.9 * state.y);
    fragColor = vec4(mix(FogColor.rgb, color * ColorModulator.rgb, fog), 1.0);
}
