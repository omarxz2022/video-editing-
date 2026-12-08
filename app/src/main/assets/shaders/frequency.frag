#version 300 es
precision highp float;

in vec2 vTexCoord;
uniform sampler2D bitmap;
uniform vec2 openfl_TextureSize;
uniform float iTime;
uniform float uEffectMix;

uniform float fVBars;
uniform float fHSpacing;
uniform float intensity;

out vec4 fragColor;

void main() {
    vec2 uv = vTexCoord;
    vec4 baseCol = texture(bitmap, uv);
    vec3 backgroundColor = baseCol.rgb;

    float fHFreq = uv.x * 5.14;
    float squarewave = sign(sin(fHFreq * fVBars + iTime * 2.0) + 1.0 - fHSpacing);

    float x = floor(uv.x * fVBars) / max(fVBars, 1.0);
    float fSample = texture(bitmap, vec2(abs(2.0 * x - 1.0), 0.25 + 0.1 * sin(iTime * 3.0 + x * 6.0))).x;

    float fft = squarewave * fSample * 0.5 * intensity;
    vec3 color = mix(backgroundColor, vec3(1.0), step(abs(0.3 - uv.y), fft));

    vec4 effectCol = vec4(color, max(baseCol.a, step(abs(0.3 - uv.y), fft) * intensity));
    fragColor = mix(baseCol, effectCol, uEffectMix);
}
