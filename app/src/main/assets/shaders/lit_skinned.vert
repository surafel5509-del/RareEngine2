#version 300 es
// Unity Mobile — GPU-skinned lit surface (up to 48 bones, one palette).
layout(location = 0) in vec3 aPosition;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec2 aUV;
layout(location = 3) in vec4 aBoneIndices;   // packed as floats, cast with int()
layout(location = 4) in vec4 aBoneWeights;

uniform mat4 uModel;
uniform mat3 uNormalMatrix;
uniform mat4 uViewProj;
uniform mat4 uBones[48];

out vec3 vWorldPos;
out vec3 vNormal;
out vec2 vUV;

void main() {
    mat4 skin = uBones[int(aBoneIndices.x)] * aBoneWeights.x
              + uBones[int(aBoneIndices.y)] * aBoneWeights.y
              + uBones[int(aBoneIndices.z)] * aBoneWeights.z
              + uBones[int(aBoneIndices.w)] * aBoneWeights.w;

    vec4 skinnedPos = skin * vec4(aPosition, 1.0);
    vec3 skinnedNormal = mat3(uBones[int(aBoneIndices.x)]) * aNormal * aBoneWeights.x
                       + mat3(uBones[int(aBoneIndices.y)]) * aNormal * aBoneWeights.y
                       + mat3(uBones[int(aBoneIndices.z)]) * aNormal * aBoneWeights.z
                       + mat3(uBones[int(aBoneIndices.w)]) * aNormal * aBoneWeights.w;

    vec4 world = uModel * skinnedPos;
    vWorldPos = world.xyz;
    // Normal matrix is applied after skinning (model-space).
    vNormal = normalize(uNormalMatrix * skinnedNormal);
    vUV = aUV;
    gl_Position = uViewProj * world;
}
