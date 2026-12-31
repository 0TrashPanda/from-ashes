#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#ifdef FADED_LAND
#include <minecraft:projection.glsl>
#include <from-ashes:over_faded_land.glsl>
#else
#include <from-ashes:far_land.glsl>
#endif

layout(location = 0) in float trueDistance;
layout(location = 1) in vec4 vertexColor;
layout(location = 2) in vec3 place;

layout(location = 0) out vec4 fragColor;

void main() {
#ifdef FADED_LAND
    float alpha = vertexColor.a * over_faded_land(place, ProjMat, ModelViewMat);
#else
    float alpha = vertexColor.a * before_far_land(trueDistance);
#endif
    if (alpha <= 0.002) {
        discard;
    }

    fragColor = vec4(vertexColor.rgb, alpha) * ColorModulator;
}
