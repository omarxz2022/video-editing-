#version 300 es
precision highp float;

in vec2 vTexCoord;
uniform sampler2D bitmap;
uniform vec2 openfl_TextureSize;
uniform float iTime;
uniform float uEffectMix;

uniform float strength;

out vec4 fragColor;

vec2 mirrorUV(vec2 uv) {
    if ((uv.x > 1.0 || uv.x < 0.0) && abs(mod(uv.x, 2.0)) > 1.0)
        uv.x = (0.0 - uv.x) + 1.0;
    if ((uv.y > 1.0 || uv.y < 0.0) && abs(mod(uv.y, 2.0)) > 1.0)
        uv.y = (0.0 - uv.y) + 1.0;
    return vec2(abs(mod(uv.x, 1.0)), abs(mod(uv.y, 1.0)));
}

vec2 warp(vec2 uv) {
    vec2 w = strength * (uv + iTime);
    return vec2(cos(w.x - w.y) * cos(w.y), sin(w.x - w.y) * sin(w.y));
}

void main() {
    vec2 uv = vTexCoord;
    vec4 baseCol = texture(bitmap, uv);
    vec4 effectCol = texture(bitmap, mirrorUV(uv + (warp(uv) - warp(uv + 1.0)) * 0.0035));
    fragColor = mix(baseCol, effectCol, uEffectMix);
}
