#version 300 es
precision mediump float;
in vec2 vTexCoord;
out vec4 fragColor;
uniform sampler2D uTexture;
uniform float shadows;
uniform float midtones;
uniform float highlights;
uniform float contrast;
uniform float gamma;
void main() {
    vec4 base = texture(uTexture, vTexCoord);
    vec3 rgb = pow(clamp(base.rgb, 0.0, 1.0), vec3(1.0 / max(gamma, 0.01)));
    float luma = dot(rgb, vec3(0.299, 0.587, 0.114));
    float shadowWeight = 1.0 - smoothstep(0.0, 0.5, luma);
    float highlightWeight = smoothstep(0.5, 1.0, luma);
    float midtoneWeight = max(0.0, 1.0 - shadowWeight - highlightWeight);
    rgb += vec3((shadows * shadowWeight + midtones * midtoneWeight + highlights * highlightWeight) * 0.5);
    rgb = (rgb - 0.5) * contrast + 0.5;
    fragColor = vec4(clamp(rgb, 0.0, 1.0), base.a);
}
