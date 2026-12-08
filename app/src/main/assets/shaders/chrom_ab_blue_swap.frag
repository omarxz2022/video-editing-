#version 300 es
precision highp float;

in vec2 vTexCoord;
uniform sampler2D bitmap;
uniform vec2 openfl_TextureSize;
uniform float iTime;
uniform float uEffectMix;

uniform float strength;

out vec4 fragColor;

void main() {
    vec2 uv = vTexCoord;
    vec4 baseCol = texture(bitmap, uv);
    vec4 col = baseCol;
    col.r = texture(bitmap, clamp(vec2(uv.x + strength, uv.y), 0.0, 1.0)).r;
    col.g = texture(bitmap, clamp(vec2(uv.x - strength, uv.y), 0.0, 1.0)).g;
    col = col * (1.0 - strength * 0.5);
    col.a = baseCol.a;
    fragColor = mix(baseCol, col, uEffectMix);
}
