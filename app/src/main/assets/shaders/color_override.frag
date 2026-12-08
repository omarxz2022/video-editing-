#version 300 es
precision highp float;

in vec2 vTexCoord;
uniform sampler2D bitmap;
uniform vec2 openfl_TextureSize;
uniform float iTime;
uniform float uEffectMix;

uniform float red;
uniform float green;
uniform float blue;

out vec4 fragColor;

void main() {
    vec4 baseCol = texture(bitmap, vTexCoord);
    vec4 spritecolor = baseCol;
    spritecolor.r *= red;
    spritecolor.g *= green;
    spritecolor.b *= blue;
    fragColor = mix(baseCol, spritecolor, uEffectMix);
}
