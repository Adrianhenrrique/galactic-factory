#version 150

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform sampler2D Sampler2;
uniform vec3 Light0_Direction;
uniform vec3 Light1_Direction;

out vec3 view;
out vec3 side;
out vec2 uv;
// Power, surge, detail and how lit the place is.
out vec4 state;
out vec3 lamp;
// The two colors the owner chose. All zero is the factory look.
flat out vec3 first;
flat out vec3 second;

vec3 unpack(int c) {
    c &= 65535;
    return vec3(float(c >> 11 & 31) / 31.0, float(c >> 5 & 63) / 63.0, float(c & 31) / 31.0);
}

void main() {
    vec4 at = ModelViewMat * vec4(Position, 1.0);
    gl_Position = ProjMat * at;
    view = at.xyz;
    side = mat3(ModelViewMat) * Normal;
    uv = UV0;
    // The same light the game gives to any other armor.
    float sun = max(0.0, dot(Light0_Direction, Normal)) + max(0.0, dot(Light1_Direction, Normal));
    lamp = min(1.0, sun * 0.6 + 0.4) * texelFetch(Sampler2, UV2 / 16, 0).rgb;
    first = unpack(UV1.x);
    second = unpack(UV1.y);
    state = vec4(Color.rgb, max(UV2.x, UV2.y) / 240.0);
}
