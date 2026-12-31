#ifndef FROM_ASHES_WEATHER_CLOUDS_GLSL
#define FROM_ASHES_WEATHER_CLOUDS_GLSL

layout(std140) uniform WeatherClouds {
    // Colour of a fully lit cloud, and how little one sees through a white one.
    vec4 Light;
    vec4 Haze;
    // From the camera to where the corners are counted from.
    vec4 Origin;
    // Up to where all is where it is, the farthest place things are moved to, and between which distances clouds thin out.
    vec4 Distances;
    vec4 SunDirection;
    vec4 SunGlow;
    // Lightning: x and z from the camera, and how bright.
    vec4 Flashes[4];
};

#endif
