#version 330
#extension GL_ARB_separate_shader_objects : require

// With the clouds in it, and before they were drawn. Where the two differ, there is a cloud.
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

void main() {
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    float depth = texelFetch(Sampler0, pixel, 0).r;
    if (depth == texelFetch(Sampler1, pixel, 0).r) {
        discard;
    }

    gl_FragDepth = depth;
}
