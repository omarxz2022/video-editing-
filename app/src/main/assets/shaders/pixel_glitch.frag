#version 300 es
precision highp float;

in vec2 vTexCoord;
uniform sampler2D bitmap;
uniform sampler2D iChannel1;
uniform vec2 openfl_TextureSize;
uniform float iTime;
uniform float uEffectMix;

uniform float strength;
uniform float stepVal;

out vec4 fragColor;

void main() {
    float safeStep = max(stepVal, 1.0);
    float resScale = 0.1;
    vec2 uv = vTexCoord;
    vec4 baseCol = texture(bitmap, uv);

    float offset = texture(iChannel1, vec2(fract(iTime * 0.1), 0.0)).g;
    offset = floor(offset * 8.0) / 8.0;

    vec3 noiseBase = texture(iChannel1, vec2(uv.y * resScale, offset)).rgb;
    float staticNoise = texture(iChannel1, fract(uv * 1.3)).r;

    float noiseR = floor(noiseBase.r * safeStep) / safeStep;
    float noiseG = floor(noiseBase.g * safeStep) / safeStep;
    float noiseB = floor(noiseBase.b * safeStep) / safeStep;

    float timeNoise = texture(iChannel1, vec2(fract(iTime * 0.1), 0.0)).r * 0.7;
    if (timeNoise < 0.35) {
        timeNoise = 0.0;
    }

    float shift = 0.07 * timeNoise * strength;
    float r = texture(bitmap, clamp(uv + vec2(noiseR, 0.0) * shift, 0.0, 1.0)).r;
    float g = texture(bitmap, clamp(uv + vec2(noiseG, 0.0) * shift, 0.0, 1.0)).g;
    float b = texture(bitmap, clamp(uv + vec2(noiseB, 0.0) * shift, 0.0, 1.0)).b;

    vec3 color = vec3(r, g, b);
    vec4 effectCol = vec4(color + staticNoise * (timeNoise + 0.2) * 0.2 * strength, baseCol.a);
    fragColor = mix(baseCol, effectCol, uEffectMix);
}
