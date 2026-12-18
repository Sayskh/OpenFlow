#version 300 es
precision mediump float;
in vec2 vTexCoord;
out vec4 fragColor;
uniform sampler2D uTexture;
uniform float temperature;
uniform float tint;
uniform float saturation;
uniform float brightness;
uniform float contrast;
void main() {
    vec4 base = texture(uTexture, vTexCoord);
    vec3 rgb = base.rgb;
    rgb *= vec3(1.0 + temperature * 0.2, 1.0 + tint * 0.15, 1.0 - temperature * 0.2);
    rgb = (rgb - 0.5) * contrast + 0.5 + brightness;
    float luma = dot(rgb, vec3(0.299, 0.587, 0.114));
    rgb = mix(vec3(luma), rgb, saturation);
    fragColor = vec4(clamp(rgb, 0.0, 1.0), base.a);
}
