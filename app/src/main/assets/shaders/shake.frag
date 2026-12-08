#version 300 es
precision highp float;

in vec2 vTexCoord;
uniform sampler2D bitmap;
uniform vec2 openfl_TextureSize;
uniform float iTime;
uniform float uEffectMix;

uniform float intensity;
uniform float speed;
uniform float rotIntensity;
uniform float zoomScale;

out vec4 fragColor;

float hash11(float p) {
    p = fract(p * 0.1031);
    p *= p + 33.33;
    p *= p + p;
    return fract(p);
}

float smoothNoise(float t) {
    float i = floor(t);
    float f = fract(t);
    float u = f * f * (3.0 - 2.0 * f);
    return mix(hash11(i), hash11(i + 1.0), u) * 2.0 - 1.0;
}

vec2 mirrorUV(vec2 uv) {
    if ((uv.x > 1.0 || uv.x < 0.0) && abs(mod(uv.x, 2.0)) > 1.0)
        uv.x = (0.0 - uv.x) + 1.0;
    if ((uv.y > 1.0 || uv.y < 0.0) && abs(mod(uv.y, 2.0)) > 1.0)
        uv.y = (0.0 - uv.y) + 1.0;
    return vec2(abs(mod(uv.x, 1.0)), abs(mod(uv.y, 1.0)));
}

void main() {
    vec4 baseCol = texture(bitmap, vTexCoord);
    float t = iTime * speed;

    float dx = (smoothNoise(t) * 0.65 + sin(t * 2.3) * 0.35) * intensity * uEffectMix;
    float dy = (smoothNoise(t + 47.2) * 0.65 + cos(t * 1.9) * 0.35) * intensity * uEffectMix;
    float ang = radians(rotIntensity * smoothNoise(t * 0.8 + 19.7) * uEffectMix);

    vec2 res = max(openfl_TextureSize, vec2(1.0));
    float aspect = res.x / res.y;

    vec2 p = vTexCoord - 0.5;
    p.x *= aspect;
    float s = mix(1.0, max(zoomScale, 1.0), uEffectMix);
    p /= s;

    float c = cos(ang);
    float sn = sin(ang);
    p = vec2(p.x * c - p.y * sn, p.x * sn + p.y * c);
    p.x /= aspect;

    vec2 shakenUV = mirrorUV(p + 0.5 + vec2(dx, dy));
    vec4 effectCol = texture(bitmap, shakenUV);
    fragColor = mix(baseCol, effectCol, uEffectMix);
}
