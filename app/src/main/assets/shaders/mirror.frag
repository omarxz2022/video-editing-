#version 300 es
precision highp float;

in vec2 vTexCoord;
uniform sampler2D bitmap;
uniform vec2 openfl_TextureSize;
uniform float iTime;
uniform float uEffectMix;

uniform float zoom;
uniform float angle;
uniform float x;
uniform float y;

out vec4 fragColor;

vec4 renderTex(vec2 uv) {
    uv.x += x;
    uv.y += y;
    if ((uv.x > 1.0 || uv.x < 0.0) && abs(mod(uv.x, 2.0)) > 1.0)
        uv.x = (0.0 - uv.x) + 1.0;
    if ((uv.y > 1.0 || uv.y < 0.0) && abs(mod(uv.y, 2.0)) > 1.0)
        uv.y = (0.0 - uv.y) + 1.0;
    return texture(bitmap, vec2(abs(mod(uv.x, 1.0)), abs(mod(uv.y, 1.0))));
}

void main() {
    vec2 iResolution = max(openfl_TextureSize, vec2(1.0));
    vec4 baseCol = texture(bitmap, vTexCoord);
    vec2 center = vec2(0.5, 0.5);
    float safeZoom = max(zoom, 0.05);
    mat2 scaling = mat2(safeZoom, 0.0, 0.0, safeZoom);
    float angInRad = radians(angle);
    mat2 rotation = mat2(
        cos(angInRad), -sin(angInRad),
        sin(angInRad), cos(angInRad)
    );
    float invAspect = iResolution.y / iResolution.x;
    mat2 aspectRatioFix = mat2(invAspect, 0.0, 0.0, 1.0);

    vec2 fragCoordScaled = iResolution * vTexCoord;
    vec2 uv = (fragCoordScaled - 0.5 * iResolution) / iResolution.y;
    uv = uv * scaling;
    uv = aspectRatioFix * (rotation * uv);
    uv = uv + center;

    vec4 effectCol = renderTex(uv);
    fragColor = mix(baseCol, effectCol, uEffectMix);
}
