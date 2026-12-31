#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>
#include <from-ashes:faded_land.glsl>

// The depth of the land that hides clouds and far rain. What has faded into the sky does not. The land of Distant Horizons does, which the
// game knows nothing about.
uniform sampler2D Sampler0;
#ifdef FAR_LAND
uniform sampler2D Sampler1;
#endif

layout(location = 0) flat in mat4 back;

void main() {
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    vec2 screen = gl_FragCoord.xy / vec2(textureSize(Sampler0, 0));
    float depth = texelFetch(Sampler0, pixel, 0).r;
    // ModelOffset: from where until where the land fades, and which picture this is.
    if (depth > 0.0 && ModelOffset.x < ModelOffset.y) {
        vec4 land = back * vec4(screen * 2.0 - 1.0, ndc_depth(depth), 1.0);
#ifdef FOR_PACK
        // A pack fades like this, and nothing can be drawn half with its programs. So the points go one by one, others in every picture.
        float share = max(length(land.xz), abs(land.y)) / (land.w * ModelOffset.y);
        float fade = 1.0 - exp(-3.0 * pow(share, 16.0));
        float order = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))) + ModelOffset.z);
        if (fade * (2.0 - fade) > 0.02 + 0.96 * order) {
            depth = 0.0;
        }
#else
        if (faded(land.xyz / land.w, ModelOffset.x, ModelOffset.y) > 0.002) {
            depth = 0.0;
        }
#endif
    }

#ifdef FAR_LAND
    float far = texelFetch(Sampler1, pixel, 0).r;
    if (far > 0.0 && far < 1.0) {
        vec4 land = TextureMat * vec4(screen, far, 1.0);
        // Farther than the game can see it still hides the sky, so never 0.
        vec4 there = ProjMat * vec4(land.xyz / land.w, 1.0);
#ifdef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE
        float now = there.z / there.w;
#else
        float now = there.z / there.w * 0.5 + 0.5;
#endif
        depth = max(depth, clamp(now, 1.0e-9, 1.0));
    }
#endif
#ifdef ONLY_FADED
    // All else is drawn already.
    if (depth > 0.0 || texelFetch(Sampler0, pixel, 0).r <= 0.0) {
        depth = 1.0;
    }
#endif
    gl_FragDepth = depth;
}
