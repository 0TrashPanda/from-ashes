#ifndef FROM_ASHES_FADED_LAND_GLSL
#define FROM_ASHES_FADED_LAND_GLSL

// The land fades into the sky before it ends. The game knows one colour for that, but behind the last trees there may be a dark cloud. So
// what is behind them shines through as far as they have faded.

// How far, by the place of the land before the eyes. The game counts all sides alike, up and down as well.
float faded(vec3 land, float from, float until) {
    return clamp((max(length(land.xz), abs(land.y)) - from) / max(until - from, 1.0), 0.0, 1.0);
}

float ndc_depth(float depth) {
#ifdef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE
    return depth;
#else
    return depth * 2.0 - 1.0;
#endif
}

#endif
