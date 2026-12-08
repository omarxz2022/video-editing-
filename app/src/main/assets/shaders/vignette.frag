#version 300 es
precision highp float;

in vec2 vTexCoord;
uniform sampler2D bitmap;
uniform vec2 openfl_TextureSize;
uniform float iTime;
uniform float uEffectMix;

uniform float strength;
uniform float size;
uniform float red;
uniform float green;
uniform float blue;

out vec4 fragColor;

void main() {
    vec2 uv = vTexCoord;
    vec4 baseCol = texture(bitmap, uv);
    vec4 col = baseCol;

    vec2 vigUV = uv * (1.0 - uv.yx);
    float vig = clamp(vigUV.x * vigUV.y * strength, 0.0, 1.0);
    vig = pow(vig, max(size, 0.01));
    float vigEdge = clamp(1.0 - vig, 0.0, 1.0);

    vec3 tintColor = vec3(red / 255.0, green / 255.0, blue / 255.0);
    col.rgb = mix(col.rgb, tintColor, vigEdge * 0.9);

    fragColor = mix(baseCol, col, uEffectMix);
}
