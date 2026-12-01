#version 300 es
// Unity Mobile — unlit surface (raw color / texture, optional alpha blending).
// Shares the fragment shader inputs with the lit shader where practical.
layout(location = 0) in vec3 aPosition;
layout(location = 1) in vec3 aNormal;   // bound but unused (keeps mesh bindings trivial)
layout(location = 2) in vec2 aUV;

uniform mat4 uModel;
uniform mat4 uViewProj;

out vec2 vUV;
out vec3 vWorldPos;

void main() {
    vec4 world = uModel * vec4(aPosition, 1.0);
    vWorldPos = world.xyz;
    vUV = aUV;
    gl_Position = uViewProj * world;
}
