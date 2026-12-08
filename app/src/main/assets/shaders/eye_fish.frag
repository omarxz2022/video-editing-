#version 300 es
precision highp float;

in vec2 vTexCoord;
uniform sampler2D bitmap;
uniform vec2 openfl_TextureSize;
uniform float iTime;
uniform float uEffectMix;

uniform float power;

out vec4 fragColor;

void main() {
    vec2 iResolution = max(openfl_TextureSize, vec2(1.0));
    vec4 baseCol = texture(bitmap, vTexCoord);
    vec2 p = (vTexCoord * iResolution.xy) / iResolution.x;
    float prop = iResolution.x / iResolution.y;
    vec2 m = vec2(0.5, 0.5 / prop);
    vec2 d = p - m;
    float r = sqrt(dot(d, d));

    float pwr = power * -1.3;
    float bind;
    if (pwr > 0.0) {
        bind = sqrt(dot(m, m));
    } else {
        bind = (prop < 1.0) ? m.x : m.y;
    }

    vec2 uv;
    if (r < 0.0001 || abs(pwr) < 0.0001) {
        uv = p;
    } else if (pwr > 0.0) {
        uv = m + normalize(d) * tan(r * pwr) * bind / max(tan(bind * pwr), 0.0001);
    } else {
        uv = m + normalize(d) * atan(r * -pwr * 10.0) * bind / max(atan(-pwr * bind * 10.0), 0.0001);
    }
    uv.y *= prop;

    vec4 effectCol = texture(bitmap, clamp(uv, 0.0, 1.0));
    fragColor = mix(baseCol, effectCol, uEffectMix);
}
