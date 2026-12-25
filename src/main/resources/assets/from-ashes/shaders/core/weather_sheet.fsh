#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

// How deep the land of Distant Horizons is. TextureMat turns a place in that picture into one before the eyes.
uniform sampler2D Sampler0;

layout(location = 0) in float trueDistance;
layout(location = 1) in vec4 vertexColor;

layout(location = 0) out vec4 fragColor;

void main() {
    vec2 place = gl_FragCoord.xy / vec2(textureSize(Sampler0, 0));
    float depth = texture(Sampler0, place).r;
    float alpha = vertexColor.a;
    // Nothing was drawn at either end of the range.
    if (depth > 0.0 && depth < 1.0) {
        vec4 land = TextureMat * vec4(place, depth, 1.0);
        float landDistance = length(land.xyz) / max(abs(land.w), 1.0e-9);
        // Softly, so that no line shows where a sheet cuts through a hill.
        float soft = 3.0 + 0.03 * trueDistance;
        alpha *= smoothstep(-soft, soft, landDistance - trueDistance);
    }

    if (alpha <= 0.002) {
        discard;
    }

    fragColor = vec4(vertexColor.rgb, alpha) * ColorModulator;
}
