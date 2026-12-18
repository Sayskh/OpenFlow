#version 300 es
precision mediump float;
in vec2 vTexCoord;
out vec4 fragColor;
uniform sampler2D uTexture;
uniform float intensity;
uniform float radius;
uniform float threshold;
void main() {
    vec4 base = texture(uTexture, vTexCoord);
    vec3 bloom = vec3(0.0);
    float total = 0.0;
    for (int y = 0; y < 7; y++) {
        for (int x = 0; x < 7; x++) {
            float fx = float(x - 3);
            float fy = float(y - 3);
            vec2 uv = clamp(vTexCoord + vec2(fx, fy) * radius / 3.0, 0.0, 1.0);
            vec3 s = texture(uTexture, uv).rgb;
            float luma = dot(s, vec3(0.299, 0.587, 0.114));
            float weight = 1.0 / (1.0 + fx * fx + fy * fy);
            bloom += s * smoothstep(threshold, 1.0, luma) * weight;
            total += weight;
        }
    }
    bloom /= max(total, 0.0001);
    vec3 rgb = clamp(base.rgb + bloom * intensity, 0.0, 1.0);
    fragColor = vec4(rgb, base.a);
}
