#version 300 es
precision mediump float;
in vec2 vTexCoord;
out vec4 fragColor;
uniform sampler2D uTexture;
uniform float radius;
void main() {
    vec4 sum = vec4(0.0);
    float total = 0.0;
    for (int y = 0; y < 7; y++) {
        for (int x = 0; x < 7; x++) {
            float fx = float(x - 3);
            float fy = float(y - 3);
            vec2 uv = clamp(vTexCoord + vec2(fx, fy) * radius / 3.0, 0.0, 1.0);
            float weight = exp(-(fx * fx + fy * fy) / 4.0);
            sum += texture(uTexture, uv) * weight;
            total += weight;
        }
    }
    fragColor = sum / max(total, 0.0001);
}
