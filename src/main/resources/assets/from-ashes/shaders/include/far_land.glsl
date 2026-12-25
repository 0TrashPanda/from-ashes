#ifndef FROM_ASHES_FAR_LAND_GLSL
#define FROM_ASHES_FAR_LAND_GLSL

// How deep the land of Distant Horizons is. TextureMat turns a place in that picture into one before the eyes.
uniform sampler2D Sampler0;

// 0 behind the far land and 1 before it. Softly, so that no line shows where a cloud touches a hill.
float before_far_land(float dist) {
    vec2 place = gl_FragCoord.xy / vec2(textureSize(Sampler0, 0));
    float depth = texture(Sampler0, place).r;
    // Nothing was drawn at either end of the range.
    if (depth <= 0.0 || depth >= 1.0) {
        return 1.0;
    }

    vec4 land = TextureMat * vec4(place, depth, 1.0);
    float landDistance = length(land.xyz) / max(abs(land.w), 1.0e-9);
    float soft = 3.0 + 0.03 * dist;
    return smoothstep(-soft, soft, landDistance - dist);
}

#endif
