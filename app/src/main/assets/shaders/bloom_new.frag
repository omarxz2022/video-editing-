#version 300 es
precision highp float;

in vec2 vTexCoord;
uniform sampler2D bitmap;
uniform vec2 openfl_TextureSize;
uniform float iTime;
uniform float uEffectMix;

uniform float Threshold;
uniform float Intensity;
uniform float MipBias;

out vec4 fragColor;

vec4 blendBloom(in vec2 Coord, in float mipBias) {
    vec2 iResolution = max(openfl_TextureSize, vec2(1.0));
    vec2 TexelSize = mipBias / iResolution.xy;
    vec4 Color = texture(bitmap, Coord);

    Color += texture(bitmap, clamp(Coord + vec2(TexelSize.x, TexelSize.y), 0.0, 1.0));
    Color += texture(bitmap, clamp(Coord + vec2(TexelSize.x / 2.0, TexelSize.y / 2.0), 0.0, 1.0));
    Color += texture(bitmap, clamp(Coord + vec2(TexelSize.x / 3.0, TexelSize.y / 3.0), 0.0, 1.0));
    Color += texture(bitmap, clamp(Coord + vec2(TexelSize.x / 4.0, TexelSize.y / 4.0), 0.0, 1.0));
    Color += texture(bitmap, clamp(Coord + vec2(TexelSize.x / 5.0, TexelSize.y / 5.0), 0.0, 1.0));
    Color += texture(bitmap, clamp(Coord + vec2(TexelSize.x / 6.0, TexelSize.y / 6.0), 0.0, 1.0));
    Color += texture(bitmap, clamp(Coord + vec2(-TexelSize.x, TexelSize.y), 0.0, 1.0));
    Color += texture(bitmap, clamp(Coord + vec2(-TexelSize.x / 2.0, TexelSize.y / 2.0), 0.0, 1.0));
    Color += texture(bitmap, clamp(Coord + vec2(-TexelSize.x / 3.0, TexelSize.y / 3.0), 0.0, 1.0));
    Color += texture(bitmap, clamp(Coord + vec2(-TexelSize.x / 4.0, TexelSize.y / 4.0), 0.0, 1.0));
    Color += texture(bitmap, clamp(Coord + vec2(-TexelSize.x / 5.0, TexelSize.y / 5.0), 0.0, 1.0));
    Color += texture(bitmap, clamp(Coord + vec2(-TexelSize.x / 6.0, TexelSize.y / 6.0), 0.0, 1.0));
    Color += texture(bitmap, clamp(Coord + vec2(TexelSize.x, -TexelSize.y), 0.0, 1.0));
    Color += texture(bitmap, clamp(Coord + vec2(TexelSize.x / 2.0, -TexelSize.y / 2.0), 0.0, 1.0));
    Color += texture(bitmap, clamp(Coord + vec2(TexelSize.x / 3.0, -TexelSize.y / 3.0), 0.0, 1.0));
    Color += texture(bitmap, clamp(Coord + vec2(TexelSize.x / 4.0, -TexelSize.y / 4.0), 0.0, 1.0));
    Color += texture(bitmap, clamp(Coord + vec2(TexelSize.x / 5.0, -TexelSize.y / 5.0), 0.0, 1.0));
    Color += texture(bitmap, clamp(Coord + vec2(-TexelSize.x / 6.0, -TexelSize.y / 6.0), 0.0, 1.0));
    Color += texture(bitmap, clamp(Coord + vec2(-TexelSize.x, -TexelSize.y), 0.0, 1.0));
    Color += texture(bitmap, clamp(Coord + vec2(-TexelSize.x / 2.0, -TexelSize.y / 2.0), 0.0, 1.0));
    Color += texture(bitmap, clamp(Coord + vec2(-TexelSize.x / 3.0, -TexelSize.y / 3.0), 0.0, 1.0));
    Color += texture(bitmap, clamp(Coord + vec2(-TexelSize.x / 4.0, -TexelSize.y / 4.0), 0.0, 1.0));
    Color += texture(bitmap, clamp(Coord + vec2(-TexelSize.x / 5.0, -TexelSize.y / 5.0), 0.0, 1.0));
    Color += texture(bitmap, clamp(Coord + vec2(TexelSize.x / 6.0, -TexelSize.y / 6.0), 0.0, 1.0));

    return Color / 24.0;
}

void main() {
    vec2 uv = vTexCoord;
    vec4 Color = texture(bitmap, uv);
    float safeThresh = clamp(Threshold, 0.0, 0.98);
    vec4 Highlight = clamp(blendBloom(uv, MipBias) - safeThresh, 0.0, 1.0) * (1.0 / (1.0 - safeThresh));
    vec4 effectCol = 1.0 - (1.0 - Color) * (1.0 - Highlight * Intensity);
    fragColor = mix(Color, effectCol, uEffectMix);
}
