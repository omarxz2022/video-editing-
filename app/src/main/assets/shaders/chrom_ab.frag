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
    vec4 normal_map = baseCol;
    if (strength != 0.0) {
        vec2 red = texture(bitmap, clamp(vec2(uv.x + strength, uv.y), 0.0, 1.0)).ra;
        vec2 blue = texture(bitmap, clamp(vec2(uv.x - strength, uv.y), 0.0, 1.0)).ba;
        normal_map.rb = vec2(red.x, blue.x);
        normal_map.a = clamp(normal_map.a + ((red.y - normal_map.a) * red.x) + ((blue.y - normal_map.a) * blue.x), 0.0, 1.0);
    }
    fragColor = mix(baseCol, normal_map, uEffectMix);
}
