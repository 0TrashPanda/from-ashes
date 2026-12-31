#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>
#include <from-ashes:weather_clouds.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;
layout(location = 2) in vec4 Color;

layout(location = 0) out vec3 place;
layout(location = 1) out vec2 height;
layout(location = 2) out vec4 box;

void main() {
    place = Position + Origin.xyz;
    height = UV0;
    box = Color;

    // Farther than the land of the game all is drawn closer and smaller, the farther the more, or it would be cut off.
    float dist = length(place);
    float room = Distances.y - Distances.x;
    float scale = dist <= Distances.x ? 1.0 : (Distances.x + room * (1.0 - exp((Distances.x - dist) / room))) / dist;
    gl_Position = ProjMat * ModelViewMat * vec4(place * scale, 1.0);
}
