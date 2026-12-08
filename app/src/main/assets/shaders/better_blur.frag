#version 300 es
precision highp float;

in vec2 vTexCoord;
uniform sampler2D bitmap;
uniform vec2 openfl_TextureSize;
uniform float iTime;
uniform float uEffectMix;

uniform float strength;
uniform float loops;
uniform float quality;

out vec4 fragColor;

const float Pi = 6.28318530718;

void main() {
    vec2 uv = vTexCoord;
    vec4 baseCol = texture(bitmap, uv);
    vec4 color = baseCol;
    vec2 rad = strength / max(openfl_TextureSize, vec2(1.0));

    float safeLoops = clamp(loops, 1.0, 24.0);
    float safeQuality = clamp(quality, 1.0, 6.0);
    float totalWeight = 1.0;

    for (int li = 0; li < 24; li++) {
        if (float(li) >= safeLoops) break;
        float d = (float(li) / safeLoops) * Pi;
        for (int qi = 1; qi <= 6; qi++) {
            if (float(qi) > safeQuality) break;
            float i = float(qi) / safeQuality;
            color += texture(bitmap, clamp(uv + vec2(cos(d), sin(d)) * rad * i, 0.0, 1.0));
            totalWeight += 1.0;
        }
    }

    color /= totalWeight;
    fragColor = mix(baseCol, color, uEffectMix);
}
