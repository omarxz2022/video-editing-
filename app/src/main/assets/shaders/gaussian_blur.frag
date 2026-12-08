#version 300 es
precision highp float;

in vec2 vTexCoord;
uniform sampler2D bitmap;
uniform vec2 openfl_TextureSize;
uniform float iTime;
uniform float uEffectMix;

uniform float Size;
uniform float Directions;
uniform float Quality;

out vec4 fragColor;

const float Pi = 6.28318530718;

void main() {
    vec2 iResolution = max(openfl_TextureSize, vec2(1.0));
    vec2 Radius = Size / iResolution.xy;
    vec2 uv = vTexCoord;
    vec4 baseCol = texture(bitmap, uv);
    vec4 Color = baseCol;

    float safeDirs = clamp(Directions, 1.0, 24.0);
    float safeQual = clamp(Quality, 1.0, 6.0);
    float total = 1.0;

    for (int di = 0; di < 24; di++) {
        if (float(di) >= safeDirs) break;
        float d = (float(di) / safeDirs) * Pi;
        for (int qi = 1; qi <= 6; qi++) {
            if (float(qi) > safeQual) break;
            float i = float(qi) / safeQual;
            Color += texture(bitmap, clamp(uv + vec2(cos(d), sin(d)) * Radius * i, 0.0, 1.0));
            total += 1.0;
        }
    }

    Color /= total;
    fragColor = mix(baseCol, Color, uEffectMix);
}
