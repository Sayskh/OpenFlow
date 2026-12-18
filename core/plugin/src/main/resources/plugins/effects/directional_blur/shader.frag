#version 300 es
precision mediump float;
in vec2 vTexCoord;
out vec4 fragColor;
uniform sampler2D uTexture;
uniform float angle;
uniform float length;
void main() {
    float rad = radians(angle);
    vec2 direction = vec2(cos(rad), sin(rad)) * length;
    vec4 sum = vec4(0.0);
    float total = 0.0;
    for (int i = 0; i < 12; i++) {
        float t = float(i) / 11.0 - 0.5;
        float weight = 1.0 - abs(t) * 0.8;
        sum += texture(uTexture, clamp(vTexCoord + direction * t, 0.0, 1.0)) * weight;
        total += weight;
    }
    fragColor = sum / max(total, 0.0001);
}
