#version 300 es
// Unity Mobile — gradient sky dome (zenith → horizon → ground).
layout(location = 0) in vec3 aPosition;

uniform mat4 uModel;      // dome translated to the camera each frame
uniform mat4 uViewProj;

out vec3 vDir;            // dome-space direction (dome is small & centered, so this is fine)

void main() {
    vDir = aPosition;
    gl_Position = uViewProj * uModel * vec4(aPosition, 1.0);
}
