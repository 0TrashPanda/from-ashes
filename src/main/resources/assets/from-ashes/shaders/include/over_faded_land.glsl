#ifndef FROM_ASHES_OVER_FADED_LAND_GLSL
#define FROM_ASHES_OVER_FADED_LAND_GLSL

#include <from-ashes:faded_land.glsl>

// How deep the land of the game is. ModelOffset says from where until where it fades.
uniform sampler2D Sampler0;

// How much of a thing in this direction is seen: all of it before the sky and before the land, and as much as the land has faded behind it.
float over_faded_land(vec3 direction, mat4 projection, mat4 view) {
    float depth = texelFetch(Sampler0, ivec2(gl_FragCoord.xy), 0).r;
    if (depth <= 0.0 || depth <= gl_FragCoord.z) {
        return 1.0;
    }

    float ahead = projection[3][2] / (ndc_depth(depth) + projection[2][2]);
    vec3 ray = normalize(direction);
    float straight = -dot(vec3(view[0][2], view[1][2], view[2][2]), ray);
    float fade = faded(ray * ahead / max(straight, 0.01), ModelOffset.x, ModelOffset.y);
    // The land has already taken on the bright sky by this much, so a bit more of it has to go.
    return fade * (2.0 - fade);
}

#endif
