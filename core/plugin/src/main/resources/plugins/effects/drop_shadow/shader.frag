#version 300 es
precision mediump float;
in vec2 vTexCoord;
out vec4 fragColor;
uniform sampler2D uTexture;
uniform float offsetX;
uniform float offsetY;
uniform float softness;
uniform float opacity;
void main() {
    vec4 base = texture(uTexture, vTexCoord);
    float shadowAlpha = 0.0;
    float total = 0.0;
    for (int y = 0; y < 5; y++) {
        for (int x = 0; x < 5; x++) {
            float fx = float(x - 2);
            float fy = float(y - 2);
            vec2 uv = clamp(vTexCoord - vec2(offsetX, offsetY) + vec2(fx, fy) * softness / 2.0, 0.0, 1.0);
            float weight = 1.0 / (1.0 + fx * fx + fy * fy);
            shadowAlpha += texture(uTexture, uv).a * weight;
            total += weight;
        }
    }
    shadowAlpha = (shadowAlpha / max(total, 0.0001)) * opacity;
    float outAlpha = base.a + shadowAlpha * (1.0 - base.a);
    vec3 premul = base.rgb * base.a;
    vec3 outRgb = outAlpha > 0.0001 ? premul / outAlpha : premul;
    fragColor = vec4(outRgb, outAlpha);
}
