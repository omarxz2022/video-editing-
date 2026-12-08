#version 300 es
precision highp float;

in vec2 vTexCoord;
uniform sampler2D bitmap;
uniform vec2 openfl_TextureSize;
uniform float iTime;
uniform float uEffectMix;

uniform float barrel;
uniform float zoom;
uniform float doChroma;
uniform float angle;
uniform float x;
uniform float y;

out vec4 fragColor;

vec2 remap(vec2 t, vec2 a, vec2 b) {
    return clamp((t - a) / max(b - a, vec2(0.0001)), 0.0, 1.0);
}

vec4 spectrum_offset_rgb(float t) {
    if (doChroma < 0.5)
        return vec4(1.0, 1.0, 1.0, 1.0);
    float t0 = 3.0 * t - 1.5;
    vec3 ret = clamp(vec3(-t0, 1.0 - abs(t0), t0), 0.0, 1.0);
    return vec4(ret.r, ret.g, ret.b, 1.0);
}

vec2 brownConradyDistortion(vec2 uv, float dist) {
    uv = uv * 2.0 - 1.0;
    float barrelDistortion1 = 0.1 * dist;
    float barrelDistortion2 = -0.025 * dist;
    float r2 = dot(uv, uv);
    uv *= 1.0 + barrelDistortion1 * r2 + barrelDistortion2 * r2 * r2;
    return uv * 0.5 + 0.5;
}

vec2 distort(vec2 uv, float t, vec2 min_distort, vec2 max_distort) {
    vec2 dist = mix(min_distort, max_distort, t);
    return brownConradyDistortion(uv, 75.0 * dist.x);
}

float nrand(vec2 n) {
    return fract(sin(dot(n.xy, vec2(12.9898, 78.233))) * 43758.5453);
}

vec4 renderTex(vec2 uv) {
    uv.x += x;
    uv.y += y;
    if ((uv.x > 1.0 || uv.x < 0.0) && abs(mod(uv.x, 2.0)) > 1.0)
        uv.x = (0.0 - uv.x) + 1.0;
    if ((uv.y > 1.0 || uv.y < 0.0) && abs(mod(uv.y, 2.0)) > 1.0)
        uv.y = (0.0 - uv.y) + 1.0;
    return texture(bitmap, vec2(abs(mod(uv.x, 1.0)), abs(mod(uv.y, 1.0))));
}

void main() {
    vec2 iResolution = max(openfl_TextureSize, vec2(1.0));
    vec4 baseCol = texture(bitmap, vTexCoord);
    vec2 center = vec2(0.5, 0.5);
    vec2 uv = vTexCoord;

    float safeZoom = max(zoom, 0.05);
    mat2 scaling = mat2(safeZoom, 0.0, 0.0, safeZoom);
    float angInRad = radians(angle);
    mat2 rotation = mat2(
        cos(angInRad), -sin(angInRad),
        sin(angInRad), cos(angInRad)
    );

    float invAspect = iResolution.y / iResolution.x;
    mat2 aspectRatioFix = mat2(invAspect, 0.0, 0.0, 1.0);

    vec2 fragCoordScaled = iResolution * vTexCoord;
    uv = (fragCoordScaled - 0.5 * iResolution) / iResolution.y;
    uv = uv * scaling;
    uv = aspectRatioFix * (rotation * uv);
    uv = uv + center;

    const float MAX_DIST_PX = 50.0;
    float max_distort_px = MAX_DIST_PX * barrel;
    vec2 max_distort = vec2(max_distort_px) / iResolution;
    vec2 min_distort = 0.5 * max_distort;

    const int num_iter = 7;
    float stepsiz = 1.0 / (float(num_iter) - 1.0);
    float rnd = nrand(uv + fract(iTime));
    float t = rnd * stepsiz;

    vec4 sumcol = vec4(0.0);
    vec3 sumw = vec3(0.0);
    for (int i = 0; i < num_iter; ++i) {
        vec4 w = spectrum_offset_rgb(t);
        sumw += w.rgb;
        vec2 uvd = distort(uv, t, min_distort, max_distort);
        sumcol += w * renderTex(uvd);
        t += stepsiz;
    }
    sumcol.rgb /= max(sumw, vec3(0.0001));
    vec3 outcol = sumcol.rgb + rnd / 255.0;
    vec4 effectCol = vec4(outcol, sumcol.a / float(num_iter));
    fragColor = mix(baseCol, effectCol, uEffectMix);
}
