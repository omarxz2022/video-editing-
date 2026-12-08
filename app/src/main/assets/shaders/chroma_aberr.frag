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
    vec4 col;
    col.r = texture(bitmap, clamp(vec2(uv.x + 0.01 * strength, uv.y), 0.0, 1.0)).r;
    col.g = baseCol.g;
    col.b = texture(bitmap, clamp(vec2(uv.x - 0.01 * strength, uv.y), 0.0, 1.0)).b;
    col.a = max(baseCol.a, max(
        texture(bitmap, clamp(vec2(uv.x + 0.01 * strength, uv.y), 0.0, 1.0)).a,
        texture(bitmap, clamp(vec2(uv.x - 0.01 * strength, uv.y), 0.0, 1.0)).a
    ));
    fragColor = mix(baseCol, col, uEffectMix);
}
