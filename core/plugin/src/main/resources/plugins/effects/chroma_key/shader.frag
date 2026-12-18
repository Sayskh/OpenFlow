#version 300 es
precision mediump float;
in vec2 vTexCoord;
out vec4 fragColor;
uniform sampler2D uTexture;
uniform float keyHue;
uniform float tolerance;
uniform float softness;
uniform float spill;
vec3 hueColor(float degrees) {
    float h = fract(degrees / 360.0) * 6.0;
    return clamp(abs(mod(h + vec3(0.0, 4.0, 2.0), vec3(6.0)) - 3.0) - 1.0, 0.0, 1.0);
}
void main() {
    vec4 base = texture(uTexture, vTexCoord);
    vec3 key = hueColor(keyHue);
    vec3 targetChroma = key - vec3(dot(key, vec3(0.299, 0.587, 0.114)));
    vec3 pixelChroma = base.rgb - vec3(dot(base.rgb, vec3(0.299, 0.587, 0.114)));
    float dist = length(pixelChroma - targetChroma);
    float alpha = smoothstep(tolerance, tolerance + max(softness, 0.001), dist);
    float spillFactor = (1.0 - alpha) * spill;
    vec3 rgb = base.rgb - targetChroma * spillFactor * 0.5;
    fragColor = vec4(clamp(rgb, 0.0, 1.0), base.a * alpha);
}
