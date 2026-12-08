#version 300 es
precision highp float;

in vec2 vTexCoord;
uniform sampler2D bitmap;
uniform vec2 openfl_TextureSize;
uniform float iTime;
uniform float uEffectMix;

uniform float strength;
uniform float vignetteAmt;

out vec4 fragColor;

float onOff(float a, float b, float c) {
    return step(c, sin(iTime + a * cos(iTime * b)));
}

vec4 getVideo(vec2 uv) {
    vec2 look = uv;
    float window = 1.0 / (1.0 + 20.0 * (look.y - mod(iTime / 4.0, 1.0)) * (look.y - mod(iTime / 4.0, 1.0)));
    look.x = look.x + (sin(look.y * 10.0 + iTime) / 50.0 * onOff(4.0, 4.0, 0.3) * (1.0 + cos(iTime * 80.0)) * window) * (0.2 * strength);
    float vShift = 0.4 * onOff(2.0, 3.0, 0.9) * (sin(iTime) * sin(iTime * 20.0) + (0.5 + 0.1 * sin(iTime * 200.0) * cos(iTime)));
    look.y = mod(look.y + vShift * 0.1 * strength, 1.0);
    return texture(bitmap, clamp(look, 0.0, 1.0));
}

vec2 screenDistort(vec2 uv) {
    uv = (uv - 0.5) * 2.0;
    uv *= 1.0 + 0.1 * strength;
    uv.x *= 1.0 + pow((abs(uv.y) / 5.0), 2.0) * strength;
    uv.y *= 1.0 + pow((abs(uv.x) / 4.0), 2.0) * strength;
    uv = (uv / 2.0) + 0.5;
    uv = uv * mix(1.0, 0.92, clamp(strength, 0.0, 1.0)) + mix(0.0, 0.04, clamp(strength, 0.0, 1.0));
    return uv;
}

float random(vec2 uv) {
    return fract(sin(dot(uv, vec2(15.5151, 42.2561))) * 12341.14122 * sin(iTime * 0.03 + 1.0));
}

float noise(vec2 uv) {
    vec2 i = floor(uv);
    vec2 f = fract(uv);
    float a = random(i);
    float b = random(i + vec2(1.0, 0.0));
    float c = random(i + vec2(0.0, 1.0));
    float d = random(i + vec2(1.0));
    vec2 u = smoothstep(0.0, 1.0, f);
    return mix(a, b, u.x) + (c - a) * u.y * (1.0 - u.x) + (d - b) * u.x * u.y;
}

void main() {
    vec2 uv = vTexCoord;
    vec4 baseCol = texture(bitmap, uv);
    vec2 curUV = screenDistort(uv);

    vec4 video = getVideo(curUV);
    float x = 0.0;
    video.r = getVideo(vec2(x + curUV.x + 0.001 * strength, curUV.y + 0.001 * strength)).x + 0.05 * strength;
    video.g = getVideo(vec2(x + curUV.x, curUV.y - 0.002 * strength)).y + 0.05 * strength;
    video.b = getVideo(vec2(x + curUV.x - 0.002 * strength, curUV.y)).z + 0.05 * strength;
    video.r += 0.08 * strength * getVideo(0.75 * vec2(0.025, -0.027) + vec2(curUV.x + 0.001, curUV.y + 0.001)).x;
    video.g += 0.05 * strength * getVideo(0.75 * vec2(-0.022, -0.02) + vec2(curUV.x, curUV.y - 0.002)).y;
    video.b += 0.08 * strength * getVideo(0.75 * vec2(-0.02, -0.018) + vec2(curUV.x - 0.002, curUV.y)).z;

    video = clamp(video * 0.6 + 0.4 * video * video, 0.0, 1.0);
    float vigAmt = vignetteAmt + 0.3 * sin(iTime + 5.0 * cos(iTime * 5.0));
    float vignette = (1.0 - vigAmt * (curUV.y - 0.5) * (curUV.y - 0.5)) * (1.0 - vigAmt * (curUV.x - 0.5) * (curUV.x - 0.5));
    video *= max(vignette, 0.0);

    vec4 effectCol = mix(video, vec4(noise(curUV * 75.0)), 0.05 * strength);
    if (curUV.x < 0.0 || curUV.x > 1.0 || curUV.y < 0.0 || curUV.y > 1.0) {
        effectCol = vec4(0.0, 0.0, 0.0, 1.0);
    }
    fragColor = mix(baseCol, effectCol, uEffectMix);
}
