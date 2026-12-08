#version 300 es
precision highp float;

in vec2 vTexCoord;
uniform sampler2D bitmap;
uniform vec2 openfl_TextureSize;
uniform float iTime;
uniform float uEffectMix;

uniform float blur;
uniform float falloff;

out vec4 fragColor;

const int sampleCount = 30;

void main() {
    vec2 destCoord = vTexCoord;
    vec4 baseCol = texture(bitmap, destCoord);
    vec2 delta = destCoord - 0.5;
    float dist = length(delta);
    vec2 direction = dist > 0.0001 ? (delta / dist) : vec2(0.0);
    vec2 velocity = direction * blur * pow(max(dist, 0.0001), falloff);
    float inverseSampleCount = 1.0 / float(sampleCount);

    mat3x2 increments = mat3x2(
        velocity * 1.0 * inverseSampleCount,
        velocity * 1.0 * inverseSampleCount,
        velocity * 2.0 * inverseSampleCount
    );

    vec4 accumulator = vec4(0.0);
    mat3x2 offsets = mat3x2(vec2(0.0), vec2(0.0), vec2(0.0));

    for (int i = 0; i < sampleCount; i++) {
        accumulator.r += texture(bitmap, clamp(destCoord + offsets[0], 0.0, 1.0)).r;
        accumulator.g += texture(bitmap, clamp(destCoord + offsets[1], 0.0, 1.0)).g;
        accumulator.b += texture(bitmap, clamp(destCoord + offsets[2], 0.0, 1.0)).b;
        accumulator.a += (
            texture(bitmap, clamp(destCoord + offsets[0], 0.0, 1.0)).a +
            texture(bitmap, clamp(destCoord + offsets[1], 0.0, 1.0)).a +
            texture(bitmap, clamp(destCoord + offsets[2], 0.0, 1.0)).a
        ) / 3.0;
        offsets -= increments;
    }

    vec4 effectCol = accumulator / float(sampleCount);
    fragColor = mix(baseCol, effectCol, uEffectMix);
}
