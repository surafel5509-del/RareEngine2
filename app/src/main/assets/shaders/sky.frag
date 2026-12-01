#version 300 es
// Unity Mobile — gradient sky dome fragment shader.
precision mediump float;

in vec3 vDir;

out vec4 fragColor;

uniform vec3 uZenith;
uniform vec3 uHorizon;
uniform vec3 uGround;

void main() {
    float t = clamp(normalize(vDir).y, -1.0, 1.0);
    vec3 color;
    if (t >= 0.0) {
        color = mix(uHorizon, uZenith, pow(t, 0.72));
    } else {
        color = mix(uHorizon, uGround, pow(-t, 0.6));
    }
    fragColor = vec4(color, 1.0);
}
