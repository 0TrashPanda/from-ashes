#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>
#include <minecraft:fullscreen_triangle.glsl>

// From a place on the screen to one before the eyes.
layout(location = 0) flat out mat4 back;

void main() {
#ifdef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE
    gl_Position = vec4(fullscreen_triangle_position(), 0.0, 1.0);
#else
    gl_Position = vec4(fullscreen_triangle_position(), -1.0, 1.0);
#endif
    back = inverse(ProjMat * ModelViewMat);
}
