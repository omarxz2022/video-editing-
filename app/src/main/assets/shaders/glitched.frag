#version 300 es
precision highp float;

in vec2 vTexCoord;
uniform sampler2D bitmap;
uniform vec2 openfl_TextureSize;
uniform float iTime;
uniform float uEffectMix;

uniform float AMT;

out vec4 fragColor;

float random2d(vec2 n) {
    return fract(sin(dot(n, vec2(12.9898, 4.1414))) * 43758.5453);
}
float randomRange(in vec2 seed, in float minVal, in float maxVal) {
    return minVal + random2d(seed) * (maxVal - minVal);
}
float insideRange(float v, float bottom, float top) {
    return step(bottom, v) - step(top, v);
}

void main() {
    float time = floor(iTime * 0.5 * 60.0);
    vec2 uv = vTexCoord;
    vec4 baseCol = texture(bitmap, uv);
    vec3 outCol = baseCol.rgb;

    float maxOffset = AMT / 5.0;
    for (int idx = 0; idx < 10; idx++) {
        if (float(idx) >= 10.0 * AMT) break;
        float fi = float(idx);
        float sliceY = random2d(vec2(time, 2345.0 + fi));
        float sliceH = random2d(vec2(time, 9035.0 + fi)) * 0.5;
        float hOffset = randomRange(vec2(time, 9625.0 + fi) * 0.5, -maxOffset, maxOffset);
        vec2 uvOff = clamp(vec2(uv.x + hOffset, uv.y), 0.0, 1.0);
        if (insideRange(uv.y, sliceY, fract(sliceY + sliceH)) == 1.0) {
            outCol = texture(bitmap, uvOff).rgb;
        }
    }

    float maxColOffset = AMT / 6.0;
    float rnd = random2d(vec2(time, 9545.0));
    vec2 colOffset = vec2(
        randomRange(vec2(time, 9545.0), -maxColOffset, maxColOffset),
        randomRange(vec2(time, 7205.0), -maxColOffset, maxColOffset)
    );
    vec2 offUV = clamp(uv + colOffset, 0.0, 1.0);
    if (rnd < 0.33) {
        outCol.r = texture(bitmap, offUV).r;
    } else if (rnd < 0.66) {
        outCol.g = texture(bitmap, offUV).g;
    } else {
        outCol.b = texture(bitmap, offUV).b;
    }

    vec4 effectCol = vec4(outCol, baseCol.a);
    fragColor = mix(baseCol, effectCol, uEffectMix);
}
