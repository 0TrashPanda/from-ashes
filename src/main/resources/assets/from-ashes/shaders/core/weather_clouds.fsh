#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <from-ashes:weather_clouds.glsl>
#ifdef FAR_LAND
#include <from-ashes:far_land.glsl>
#endif
#ifdef FADED_LAND
#include <minecraft:projection.glsl>
#include <from-ashes:over_faded_land.glsl>
#endif

layout(location = 0) in vec3 place;
layout(location = 1) in vec2 height;
layout(location = 2) in vec4 box;

layout(location = 0) out vec4 fragColor;

// Sides change their shade in storeys, so that they look stacked and not smeared.
const float STOREY = 12.0;

void main() {
    float under = box.r;
    int kind = int(box.g * 255.0 + 0.5);
    float dense = box.b;
    float dist = length(place);

    float tone;
    float sunny = 0.0;
    if (kind == 0) {
        tone = under;
    } else if (kind == 1) {
        // Hollows between the towers get less light.
        float up = clamp(height.x / height.y, 0.0, 1.0);
        tone = mix(1.0, mix(0.80, 1.0, smoothstep(0.35, 0.95, up)), dense);
        sunny = 0.25;
    } else {
        float storey = (floor(height.x / STOREY) + 0.5) * STOREY;
        float up = clamp(storey / height.y, 0.0, 1.0);
        // West and east are 2 and 3, north and south 4 and 5.
        sunny = kind == 2 ? max(0.0, -SunDirection.x) : kind == 3 ? max(0.0, SunDirection.x) : 0.0;
        float bright = (kind <= 3 ? 0.90 : 0.82) + 0.08 * sunny;
        tone = mix(under, bright, smoothstep(0.0, 0.62, up));
    }

    // The darker, the bluer.
    vec3 color = Light.rgb * tone * mix(vec3(0.93, 0.99, 1.10), vec3(1.0), smoothstep(0.35, 0.95, tone));
    // A low sun colours what looks towards it, and the clouds on its side of the sky. The backs stay cold and dark.
    float low = (1.0 - smoothstep(0.18, 0.50, SunDirection.y)) * smoothstep(-0.24, -0.04, SunDirection.y);
    if (low > 0.0) {
        float beside = 0.5 + 0.5 * dot(normalize(place.xz + 0.001), vec2(sign(SunDirection.x), 0.0));
        float faces = kind == 0 ? 0.85 : kind == 1 ? 0.6 : kind >= 4 ? 0.45 : sunny > 0.0 ? 1.0 : 0.0;
        vec3 warm = mix(vec3(1.12, 0.89, 0.54), vec3(1.32, 0.84, 0.48), 1.0 - smoothstep(0.0, 0.25, SunDirection.y));
        color *= mix(vec3(1.0), warm, low * faces * (0.7 + 0.3 * beside));
        color *= mix(vec3(1.0), vec3(0.80, 0.80, 0.86), low * (1.0 - faces) * (0.4 + 0.3 * (1.0 - beside)));
    }

    for (int i = 0; i < 4; i++) {
        vec2 off = place.xz - Flashes[i].xy;
        color += 0.9 * Flashes[i].z * exp(-dot(off, off) / 160000.0);
    }

    color = mix(color, Haze.rgb, 0.6 * smoothstep(0.0, 1.0, dist / Distances.w));
    float alpha = mix(Light.a, 1.0, dense) * (1.0 - smoothstep(Distances.z, Distances.w, dist));
#ifdef FAR_LAND
    alpha *= before_far_land(dist);
#endif
#ifdef FADED_LAND
    alpha *= over_faded_land(place, ProjMat, ModelViewMat);
#endif
    if (alpha <= 0.002) {
        discard;
    }

    fragColor = vec4(clamp(color, 0.0, 1.0), alpha);
}
