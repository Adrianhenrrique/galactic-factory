#version 150

uniform sampler2D World;
uniform sampler2D Hand;
uniform mat4 ProjMat;

in vec4 vertexColor;
in float depth;

out vec4 fragColor;

void main() {
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    // The held item is drawn squeezed against the camera, closer than anything in the world can be.
    if (texelFetch(Hand, pixel, 0).r < 0.56) {
        discard;
    }
    float scene = texelFetch(World, pixel, 0).r * 2.0 - 1.0;
    float behind = depth - ProjMat[3][2] / (scene + ProjMat[2][2]);
    // Shader packs shift the image by part of a pixel each frame, so the depth is never exact.
    if (behind > 0.01 + 0.003 * depth) {
        discard;
    }
    fragColor = vertexColor;
}
