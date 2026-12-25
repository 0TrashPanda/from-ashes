#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <from-ashes:far_land.glsl>

layout(location = 0) in float trueDistance;
layout(location = 1) in vec4 vertexColor;

layout(location = 0) out vec4 fragColor;

void main() {
    float alpha = vertexColor.a * before_far_land(trueDistance);
    if (alpha <= 0.002) {
        discard;
    }

    fragColor = vec4(vertexColor.rgb, alpha) * ColorModulator;
}
