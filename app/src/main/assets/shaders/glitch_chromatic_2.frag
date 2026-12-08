#version 300 es
precision highp float;

in vec2 vTexCoord;
uniform sampler2D bitmap;
uniform vec2 openfl_TextureSize;
uniform float iTime;
uniform float uEffectMix;

uniform float density;

out vec4 fragColor;

float randomNoise(float x, float y) {
    return fract(sin(dot(vec2(x, y), vec2(12.9898, 78.233))) * 43758.5453);
}

void main() {
    vec2 uv = vTexCoord;
    vec4 baseCol = texture(bitmap, uv);

    float splitAmountX = density * (randomNoise(floor(iTime * 30.0), 1.0) * 2.0 - 1.0);
    float splitAmountY = density * (randomNoise(floor(iTime * 30.0), 0.5) * 2.0 - 1.0);

    vec4 ColorR = texture(bitmap, clamp(vec2(uv.x + splitAmountX, uv.y + splitAmountY), 0.0, 1.0));
    vec4 ColorG = baseCol;
    vec4 ColorB = texture(bitmap, clamp(vec2(uv.x - splitAmountX, uv.y - splitAmountY), 0.0, 1.0));

    vec4 effectCol = vec4(ColorR.r, ColorG.g, ColorB.b, baseCol.a);
    fragColor = mix(baseCol, effectCol, uEffectMix);
}
