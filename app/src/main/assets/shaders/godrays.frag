#version 300 es
precision highp float;

in vec2 vTexCoord;
uniform sampler2D bitmap;
uniform vec2 openfl_TextureSize;
uniform float iTime;
uniform float uEffectMix;

uniform float decay;
uniform float density;
uniform float weigth;

out vec4 fragColor;

vec4 crepuscular_rays(vec2 texCoords, vec2 pos) {
    const int nsamples = 50;
    vec2 tc = texCoords;
    vec2 deltaTexCoord = tc - pos;
    deltaTexCoord *= (1.0 / float(nsamples) * density);
    float illuminationDecay = 1.0;

    vec4 color = texture(bitmap, clamp(tc, 0.0, 1.0)) * vec4(0.4);
    tc += deltaTexCoord * fract(sin(dot(texCoords + fract(iTime), vec2(12.9898, 78.233))) * 43758.5453);

    for (int i = 0; i < nsamples; i++) {
        tc -= deltaTexCoord;
        vec4 sampl = texture(bitmap, clamp(tc, 0.0, 1.0)) * vec4(0.4);
        sampl *= illuminationDecay * weigth;
        color += sampl;
        illuminationDecay *= decay;
    }
    return color;
}

void main() {
    vec2 uv = vTexCoord;
    vec4 baseCol = texture(bitmap, uv);
    vec2 pos = vec2(0.5 + sin(iTime) * 0.35, 0.5 + sin(iTime * 0.913) * 0.35);
    vec4 effectCol = crepuscular_rays(uv, pos);
    effectCol.a = max(baseCol.a, effectCol.a);
    fragColor = mix(baseCol, effectCol, uEffectMix);
}
