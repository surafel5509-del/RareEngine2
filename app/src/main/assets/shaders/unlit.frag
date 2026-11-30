#version 300 es
// Unity Mobile — unlit fragment shader.
precision mediump float;

in vec2 vUV;
in vec3 vWorldPos;

out vec4 fragColor;

uniform vec3 uAlbedoColor;
uniform sampler2D uAlbedoTex;
uniform float uUseAlbedoTexture;
uniform float uAlphaBlend;

void main() {
    vec4 base = vec4(uAlbedoColor, 1.0);
    if (uUseAlbedoTexture > 0.5) {
        base *= texture(uAlbedoTex, vUV);
    }
    if (uAlphaBlend > 0.5) {
        fragColor = base;
    } else {
        fragColor = vec4(base.rgb, 1.0);
    }
}
