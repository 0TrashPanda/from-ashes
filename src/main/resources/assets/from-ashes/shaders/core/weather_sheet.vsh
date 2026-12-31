#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;
layout(location = 2) in vec4 Color;

layout(location = 0) out float trueDistance;
layout(location = 1) out vec4 vertexColor;
layout(location = 2) out vec3 place;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);

    // Far sheets are drawn closer than they are, so the real distance comes along.
    trueDistance = UV0.x;
    vertexColor = Color;
    place = Position;
}
