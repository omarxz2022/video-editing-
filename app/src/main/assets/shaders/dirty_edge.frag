#version 300 es
precision highp float;

in vec2 vTexCoord;
uniform sampler2D bitmap;
uniform vec2 openfl_TextureSize;
uniform float iTime;
uniform float uEffectMix;

uniform float offsetScale;
uniform float darken;

out vec4 fragColor;

#define TWO_PI 6.283185307
#define ANIMATED_NOISE 0.25

vec2 hash22(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * vec3(0.1031, 0.1030, 0.0973));
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.xx + p3.yz) * p3.zy);
}

vec2 get_random_sampling_offset(vec2 xy) {
    vec2 random_2d = hash22(xy);
    float random_radius = random_2d.x;
    float random_angle = random_2d.y * TWO_PI + (iTime * ANIMATED_NOISE);
    return random_radius * vec2(cos(random_angle), sin(random_angle));
}

void main() {
    vec2 iResolution = max(openfl_TextureSize, vec2(1.0));
    vec2 xy_norm = vTexCoord;
    vec2 fragCoord = vTexCoord * iResolution;
    vec2 sampling_offset = offsetScale * get_random_sampling_offset(fragCoord);

    vec4 orig_img = texture(bitmap, xy_norm);
    vec4 offset_img = texture(bitmap, clamp(xy_norm + sampling_offset, 0.0, 1.0));
    vec4 diff_img = orig_img - offset_img;
    float gray = 1.0 - length(diff_img.xyz);

    gray = smoothstep(darken, 1.0, gray) * 0.8 + 0.2;
    vec3 gray_3d = vec3(gray);
    vec3 dulled_offset = offset_img.rgb * 0.6 + 0.2;
    vec3 col = mix(gray_3d, dulled_offset, gray);

    vec4 effectCol = vec4(col, orig_img.a);
    fragColor = mix(orig_img, effectCol, uEffectMix);
}
