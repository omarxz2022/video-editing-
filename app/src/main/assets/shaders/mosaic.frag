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
    vec4 baseCol = texture(bitmap, vTexCoord);
    if (strength <= 0.01) {
        fragColor = baseCol;
        return;
    }
    vec2 blocks = max(openfl_TextureSize, vec2(1.0)) / vec2(strength, strength);
    vec4 effectCol = texture(bitmap, clamp(floor(vTexCoord * blocks) / blocks, 0.0, 1.0));
    fragColor = mix(baseCol, effectCol, uEffectMix);
}
