#version 300 es
precision mediump float;
in vec2 vTexCoord;
out vec4 fragColor;
uniform sampler2D uTexture;
uniform float depth;
uniform float lightAngle;
uniform float softness;
float lumaAt(vec2 uv) {
    vec3 c = texture(uTexture, clamp(uv, 0.0, 1.0)).rgb;
    return dot(c, vec3(0.299, 0.587, 0.114));
}
void main() {
    vec4 base = texture(uTexture, vTexCoord);
    float dx = lumaAt(vTexCoord + vec2(softness, 0.0)) - lumaAt(vTexCoord - vec2(softness, 0.0));
    float dy = lumaAt(vTexCoord + vec2(0.0, softness)) - lumaAt(vTexCoord - vec2(0.0, softness));
    float angle = radians(lightAngle);
    vec2 light = vec2(cos(angle), sin(angle));
    float shade = clamp(dot(vec2(dx, dy), light) * depth * 2.5, -1.0, 1.0);
    vec3 rgb = clamp(base.rgb + vec3(shade * 0.5), 0.0, 1.0);
    fragColor = vec4(rgb, base.a);
}
