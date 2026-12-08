#version 300 es
precision highp float;

in vec2 vTexCoord;
uniform sampler2D bitmap;
uniform vec2 openfl_TextureSize;
uniform float iTime;
uniform float uEffectMix;

uniform float posX;
uniform float posY;
uniform float focusPower;

out vec4 fragColor;

const float focusDetail = 7.0;

void main() {
    vec2 uv = vTexCoord;
    vec4 baseCol = texture(bitmap, uv);
    vec2 pos = vec2(posX, posY);
    vec2 focus = uv - pos;

    vec4 outColor = vec4(0.0);
    float safeW = max(openfl_TextureSize.x, 1.0);
    for (int i = 0; i < 7; i++) {
        float power = 1.0 - focusPower * (1.0 / safeW) * float(i);
        outColor += texture(bitmap, clamp(focus * power + pos, 0.0, 1.0));
    }
    outColor *= 1.0 / focusDetail;
    fragColor = mix(baseCol, outColor, uEffectMix);
}
