#version 300 es
precision mediump float;
in vec2 vTexCoord;
out vec4 fragColor;
uniform sampler2D uTexture;
uniform float amount;
uniform float radius;
void main() {
    vec4 base = texture(uTexture, vTexCoord);
    vec3 blur = (
        texture(uTexture, clamp(vTexCoord + vec2(radius, 0.0), 0.0, 1.0)).rgb +
        texture(uTexture, clamp(vTexCoord - vec2(radius, 0.0), 0.0, 1.0)).rgb +
        texture(uTexture, clamp(vTexCoord + vec2(0.0, radius), 0.0, 1.0)).rgb +
        texture(uTexture, clamp(vTexCoord - vec2(0.0, radius), 0.0, 1.0)).rgb
    ) * 0.25;
    vec3 rgb = clamp(base.rgb + (base.rgb - blur) * amount, 0.0, 1.0);
    fragColor = vec4(rgb, base.a);
}
