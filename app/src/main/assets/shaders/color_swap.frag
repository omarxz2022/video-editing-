#version 300 es
precision highp float;

in vec2 vTexCoord;
uniform sampler2D bitmap;
uniform vec2 openfl_TextureSize;
uniform float iTime;
uniform float uEffectMix;

uniform float hue;
uniform float saturation;
uniform float brightness;
uniform float awesomeOutline;

out vec4 fragColor;

vec3 rgb2hsv(vec3 c) {
    vec4 K = vec4(0.0, -1.0 / 3.0, 2.0 / 3.0, -1.0);
    vec4 p = mix(vec4(c.bg, K.wz), vec4(c.gb, K.xy), step(c.b, c.g));
    vec4 q = mix(vec4(p.xyw, c.r), vec4(c.r, p.yzx), step(p.x, c.r));
    float d = q.x - min(q.w, q.y);
    float e = 1.0e-10;
    return vec3(abs(q.z + (q.w - q.y) / (6.0 * d + e)), d / (q.x + e), q.x);
}

vec3 hsv2rgb(vec3 c) {
    vec4 K = vec4(1.0, 2.0 / 3.0, 1.0 / 3.0, 3.0);
    vec3 p = abs(fract(c.xxx + K.xyz) * 6.0 - K.www);
    return c.z * mix(K.xxx, clamp(p - K.xxx, 0.0, 1.0), c.y);
}

void main() {
    vec2 uv = vTexCoord;
    vec4 baseCol = texture(bitmap, uv);
    vec4 color = baseCol;

    vec4 swagColor = vec4(rgb2hsv(color.rgb), color.a);
    swagColor.x = swagColor.x + hue;
    swagColor.y = clamp(swagColor.y + saturation, 0.0, 1.0);
    swagColor.z = clamp(swagColor.z * (1.0 + brightness), 0.0, 2.0);

    color = vec4(hsv2rgb(swagColor.xyz), swagColor.a);

    if (awesomeOutline > 0.5) {
        vec2 size = vec2(3.0, 3.0);
        if (color.a <= 0.5) {
            float w = size.x / max(openfl_TextureSize.x, 1.0);
            float h = size.y / max(openfl_TextureSize.y, 1.0);
            if (texture(bitmap, clamp(vec2(uv.x + w, uv.y), 0.0, 1.0)).a != 0.0 ||
                texture(bitmap, clamp(vec2(uv.x - w, uv.y), 0.0, 1.0)).a != 0.0 ||
                texture(bitmap, clamp(vec2(uv.x, uv.y + h), 0.0, 1.0)).a != 0.0 ||
                texture(bitmap, clamp(vec2(uv.x, uv.y - h), 0.0, 1.0)).a != 0.0) {
                color = vec4(1.0, 1.0, 1.0, 1.0);
            }
        }
    }

    fragColor = mix(baseCol, color, uEffectMix);
}
