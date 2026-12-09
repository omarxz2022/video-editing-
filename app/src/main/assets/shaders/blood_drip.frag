#version 300 es
precision highp float;

in vec2 vTexCoord;
uniform sampler2D bitmap;
uniform vec2 openfl_TextureSize;
uniform float iTime;
uniform float uEffectMix;

uniform float intensity;
uniform float refraction;
uniform float crimson;

out vec4 fragColor;

vec2 rand2(vec2 c) {
    mat2 m = mat2(12.9898, 0.16180, 78.233, 0.31415);
    return fract(sin(m * c) * vec2(43758.5453, 14142.1));
}

vec2 noise2(vec2 p) {
    vec2 co = floor(p);
    vec2 mu = fract(p);
    mu = 3.0 * mu * mu - 2.0 * mu * mu * mu;
    vec2 a = rand2(co + vec2(0.0, 0.0));
    vec2 b = rand2(co + vec2(1.0, 0.0));
    vec2 c = rand2(co + vec2(0.0, 1.0));
    vec2 d = rand2(co + vec2(1.0, 1.0));
    return mix(mix(a, b, mu.x), mix(c, d, mu.x), mu.y);
}

vec2 round2(vec2 num) {
    return vec2(floor(num.x + 0.5), floor(num.y + 0.5));
}

void main() {
    vec2 iResolution = max(openfl_TextureSize, vec2(1.0));
    vec2 u = vTexCoord;
    vec2 v = u * 0.1;
    vec2 n = noise2(v * 200.0);

    vec4 baseCol = texture(bitmap, u);
    vec4 f = baseCol;

    for (float r = 4.0; r > 0.0; r -= 1.0) {
        vec2 x = iResolution * r * 0.015;
        vec2 p = 6.28 * u * x + (n - 0.5) * 2.0;
        vec2 s = sin(p);
        vec2 rv = round2(u * x - 0.25) / x;
        vec4 d = vec4(noise2(rv * 200.0), noise2(rv));
        float t = (s.x + s.y) * max(0.0, 1.0 - fract(iTime * (d.b + 0.1) + d.g) * 2.0);
        if (d.r < (5.0 - r) * 0.08 * intensity && t > 0.5) {
            vec3 vn = normalize(-vec3(cos(p), mix(0.2, 2.0, t - 0.5)));
            vec4 refracted = texture(bitmap, clamp(u - vn.xy * refraction, 0.0, 1.0));

            float dropBody = clamp((t - 0.5) * 1.35, 0.0, 1.0);
            vec3 darkCrimson = vec3(0.42, 0.01, 0.018) * crimson;
            vec3 brightBlood = vec3(0.86, 0.04, 0.05) * crimson;
            vec3 bloodTint = mix(darkCrimson, brightBlood, dropBody);

            float spec = pow(max(dot(vn, normalize(vec3(-0.4, 0.55, 0.72))), 0.0), 8.0);
            vec3 dropRgb = mix(refracted.rgb * vec3(0.95, 0.10, 0.12), bloodTint, 0.74);
            dropRgb += vec3(0.98, 0.34, 0.32) * (spec * 0.36 * clamp(crimson, 0.5, 1.4));

            float outA = max(refracted.a, 0.92);
            if (refracted.a < 0.05) {
                dropRgb = (bloodTint + vec3(0.98, 0.34, 0.32) * (spec * 0.36)) * outA;
            }
            f = vec4(clamp(dropRgb, 0.0, 1.0), clamp(outA, 0.0, 1.0));
        }
    }

    fragColor = mix(baseCol, f, uEffectMix);
}
