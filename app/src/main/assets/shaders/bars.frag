#version 300 es
precision highp float;

in vec2 vTexCoord;
uniform sampler2D bitmap;
uniform vec2 openfl_TextureSize;
uniform float iTime;
uniform float uEffectMix;

uniform float effect;
uniform float effect2;
uniform float angle1;
uniform float angle2;

out vec4 fragColor;

vec2 rotate(vec2 p, float a, vec2 center) {
    p -= center;
    float cosA = cos(a);
    float sinA = sin(a);
    p = vec2(
        cosA * p.x - sinA * p.y,
        sinA * p.x + cosA * p.y
    );
    return p + center;
}

void main() {
    vec2 uv = vTexCoord;
    vec4 baseCol = texture(bitmap, uv);
    vec4 color = baseCol;

    vec2 uv1 = rotate(uv, angle1, vec2(0.5));
    vec2 uv2 = rotate(uv, angle2, vec2(0.5));

    if (uv1.y < effect || uv1.y > 1.0 - effect ||
        uv2.x < effect2 || uv2.x > 1.0 - effect2) {
        color = vec4(0.0, 0.0, 0.0, 1.0);
    }

    fragColor = mix(baseCol, color, uEffectMix);
}
