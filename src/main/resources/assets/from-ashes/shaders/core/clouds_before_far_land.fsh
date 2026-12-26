#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <from-ashes:far_land.glsl>

layout(location = 0) in float vertexDistance;
layout(location = 1) in vec4 vertexColor;

layout(location = 0) out vec4 fragColor;

// Like the clouds of vanilla, but the land of Distant Horizons can hide them.
void main() {
    vec4 color = vertexColor;
    color.a *= (1.0 - linear_fog_value(vertexDistance, 0.0, FogCloudsEnd)) * before_far_land(vertexDistance);
    if (color.a <= 0.002) {
        discard;
    }

    fragColor = color;
}
