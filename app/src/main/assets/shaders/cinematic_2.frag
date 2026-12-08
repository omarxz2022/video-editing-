#version 300 es
precision highp float;

in vec2 vTexCoord;
uniform sampler2D bitmap;
uniform vec2 openfl_TextureSize;
uniform float iTime;
uniform float uEffectMix;

uniform float EExposure;
uniform float EContrast;
uniform float ESaturation;
uniform float EVibrance;
uniform float ETemp;
uniform float ECurve;

out vec4 fragColor;

const float EMidGray = 0.5;
const vec3 ETint = vec3(0.9, 0.95, 0.9);
const float EDesat = 1.0;
const float EShift = 0.0;

#define L2020 vec3(0.2627, 0.678, 0.0593)
#define LOGC_A 2231.8263090676883
#define LOGC_B 0.9071358748778103
#define LOGC_C 0.09286412512218964
#define LOGC_S 0.1135972086105891
#define LOGC_T -0.01805699611991131

#define PQ_C1 0.8359375
#define PQ_C2 18.8515625
#define PQ_C3 18.6875
#define PQ_M1 0.159301758125
#define PQ_M2 78.84375
#define PQ_MAX 100.00

const mat3 m_r709_r2020 = mat3(
    +0.6274, +0.3293, +0.0433,
    +0.0691, +0.9195, +0.0114,
    +0.0164, +0.0880, +0.8956);
const mat3 m_r2020_r709 = mat3(
    +1.6605, -0.5876, -0.0728,
    -0.1246, +1.1329, -0.0083,
    -0.0182, -0.1006, +1.1187);
const mat3 m_r2020_lms = mat3(
    +0.412109375, +0.52392578125, +0.06396484375,
    +0.166748046875, +0.720458984375, +0.11279296875,
    +0.024169921875, +0.075439453125, +0.900390625);
const mat3 m_lms_r2020 = mat3(
    +3.4366066943, -2.5064521186, +0.0698454243,
    -0.7913295555, +1.9836004517, -0.1922708961,
    -0.0259498996, -0.0989137147, +1.1248636144);
const mat3 m_lms_ictcp = mat3(
    +0.5, +0.5, +0.0,
    +1.61376953125, -3.323486328125, +1.709716796875,
    +4.378173828125, -4.24560546875, -0.132568359375);
const mat3 m_ictcp_lms = mat3(
    +1.0, +0.0086090370, +0.1110296250,
    +1.0, -0.0086090370, -0.1110296250,
    +1.0, +0.5600313357, -0.3206271749);

float min3(vec3 x) { return min(x.x, min(x.y, x.z)); }
float max3(vec3 x) { return max(x.x, max(x.y, x.z)); }
float saturate(float x) { return clamp(x, 0.0, 1.0); }
vec3 saturate3(vec3 x) { return clamp(x, 0.0, 1.0); }
vec3 con(vec3 x, float g, float c) { return (x - g) * c + g; }

float vibrance(vec3 x, float v) {
    float lo = min3(x);
    float hi = max3(x);
    float s = hi - lo;
    return 1.0 + (v * (1.0 - (sign(v) * s)));
}

float lin_sRGB(float x) {
    return x <= 0.0031308 ? x * 12.92 : pow(max(x, 0.0), 1.0 / 2.4) * 1.055 - 0.055;
}
float sRGB_lin(float x) {
    return x <= 0.04045 ? x / 12.92 : pow(max((x + 0.055) / 1.055, 0.0), 2.4);
}
vec3 lin_sRGB3(vec3 x) { return vec3(lin_sRGB(x.r), lin_sRGB(x.g), lin_sRGB(x.b)); }
vec3 sRGB_lin3(vec3 x) { return vec3(sRGB_lin(x.r), sRGB_lin(x.g), sRGB_lin(x.b)); }

float lin_LogC(float x) {
    return (log2(max(LOGC_A * max(x, 0.0) + 64.0, 0.0001)) - 6.0) / 14.0 * LOGC_B + LOGC_C;
}
float LogC_lin(float x) {
    return x < 0.0 ? x * LOGC_S + LOGC_T : (exp2(14.0 * (x - LOGC_C) / LOGC_B + 6.0) - 64.0) / LOGC_A;
}
vec3 lin_LogC3(vec3 x) { return vec3(lin_LogC(x.r), lin_LogC(x.g), lin_LogC(x.b)); }
vec3 LogC_lin3(vec3 x) { return vec3(LogC_lin(x.r), LogC_lin(x.g), LogC_lin(x.b)); }

float lin_PQ(float x) {
    float p = pow(max(x / PQ_MAX, 0.0), PQ_M1);
    return pow((PQ_C1 + PQ_C2 * p) / (1.0 + PQ_C3 * p), PQ_M2);
}
float PQ_lin(float x) {
    float p = pow(max(x, 0.0), 1.0 / PQ_M2);
    return pow(max(p - PQ_C1, 0.0) / max(PQ_C2 - PQ_C3 * p, 0.0001), 1.0 / PQ_M1) * PQ_MAX;
}
vec3 lin_PQ3(vec3 x) { return vec3(lin_PQ(x.r), lin_PQ(x.g), lin_PQ(x.b)); }
vec3 PQ_lin3(vec3 x) { return vec3(PQ_lin(x.r), PQ_lin(x.g), PQ_lin(x.b)); }

vec3 r2020_ictcp(vec3 x) { return lin_PQ3(x * m_r2020_lms) * m_lms_ictcp; }
vec3 ictcp_r2020(vec3 x) { return PQ_lin3(x * m_ictcp_lms) * m_lms_r2020; }

vec3 k_rgb(float x) {
    vec3 r0;
    float t = x * 0.01;
    if (t <= 66.0) {
        r0.r = 1.0;
        r0.g = saturate(0.3900815787690196 * log(max(t, 1.0)) - 0.6318414437886275);
    } else {
        r0.r = saturate(1.292936186062745 * pow(t - 60.0, -0.1332047592));
        r0.g = saturate(1.129890860895294 * pow(t - 60.0, -0.0755148492));
    }
    if (t >= 66.0) {
        r0.b = 1.0;
    } else if (t <= 19.0) {
        r0.b = 0.0;
    } else {
        r0.b = saturate(0.543206789110196 * log(max(t - 10.0, 1.0)) - 1.19625408914);
    }
    return r0;
}

float squish(float x) { return 1.0 - exp(-x); }
float tonemap(float x, float t) {
    return (x < t) ? x : t + squish((x - t) / max(1.0 - t, 0.001)) * (1.0 - t);
}
vec3 tonemap3(vec3 x, float t) {
    return vec3(tonemap(x.r, t), tonemap(x.g, t), tonemap(x.b, t));
}

void main() {
    vec2 uv = vTexCoord;
    vec4 baseCol = texture(bitmap, uv);
    vec3 r0 = sRGB_lin3(baseCol.rgb) * m_r709_r2020;
    r0 *= 1.0 + r0;
    r0 *= exp2(EExposure);

    vec3 t0 = sRGB_lin3(k_rgb(ETemp)) * m_r709_r2020;
    vec3 t1 = sRGB_lin3(ETint) * m_r709_r2020;
    r0 *= t0 / max((t0.r + t0.g + t0.b) * 0.33333333, 0.0001);
    r0 *= t1 / max((t1.r + t1.g + t1.b) * 0.33333333, 0.0001);

    r0 = LogC_lin3(con(lin_LogC3(r0), EMidGray, EContrast));
    vec3 r1 = r2020_ictcp(r0);
    r1.yz *= ESaturation;
    r1.yz *= vibrance(r0, EVibrance);
    vec3 r2 = ictcp_r2020(r1);
    r1.yz *= 1.0 - (1.0 - exp2(dot(r0, L2020) * -EDesat));
    r0 = ictcp_r2020(r1);

    float l0 = max(max3(r0), 0.0001);
    float l1 = tonemap(l0, ECurve);
    r0 *= l1 / l0;
    r0 = mix(r0, tonemap3(r2, ECurve), EShift);
    r0 = lin_sRGB3(saturate3(r0 * m_r2020_r709));

    vec4 effectCol = vec4(r0, baseCol.a);
    fragColor = mix(baseCol, effectCol, uEffectMix);
}
