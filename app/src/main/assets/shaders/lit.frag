#version 300 es
// Unity Mobile — lit surface fragment shader.
precision mediump float;

in vec3 vWorldPos;
in vec3 vNormal;
in vec2 vUV;

out vec4 fragColor;

uniform vec3 uViewPos;          // world-space camera position
uniform vec3 uLightDir;         // normalized direction TOWARD the key light
uniform vec3 uLightColor;
uniform float uLightIntensity;
uniform vec3 uAmbient;          // ambient irradiance (linear)
uniform vec3 uAlbedoColor;
uniform sampler2D uAlbedoTex;
uniform float uUseAlbedoTexture;   // 0.0 or 1.0
uniform float uShininess;
uniform float uSpecularStrength;
uniform float uAmbientStrength;

// Optional single point light (intensity <= 0 disables it).
uniform vec3 uPointLightPos;
uniform vec3 uPointLightColor;
uniform float uPointLightIntensity;
uniform float uPointLightRange;

void main() {
    vec3 albedo = uAlbedoColor;
    if (uUseAlbedoTexture > 0.5) {
        albedo *= texture(uAlbedoTex, vUV).rgb;
    }

    vec3 N = normalize(vNormal);
    vec3 V = normalize(uViewPos - vWorldPos);

    // Directional key light.
    vec3 L = normalize(uLightDir);
    float diff = max(dot(N, L), 0.0);
    vec3 H = normalize(L + V);
    float spec = pow(max(dot(N, H), 0.0), uShininess) * uSpecularStrength;
    vec3 direct = uLightColor * uLightIntensity * (diff + spec);

    // Point accent light with smooth inverse-range falloff.
    vec3 toPoint = uPointLightPos - vWorldPos;
    float pointDist = length(toPoint);
    vec3 pointTerm = vec3(0.0);
    if (uPointLightIntensity > 0.001 && pointDist < uPointLightRange) {
        vec3 Lp = toPoint / max(pointDist, 0.0001);
        float attenuation = pow(1.0 - pointDist / uPointLightRange, 2.0);
        float pd = max(dot(N, Lp), 0.0);
        vec3 Hp = normalize(Lp + V);
        float ps = pow(max(dot(N, Hp), 0.0), uShininess) * uSpecularStrength;
        pointTerm = uPointLightColor * (uPointLightIntensity * attenuation) * (pd + ps);
    }

    vec3 ambient = uAmbient * uAmbientStrength;
    vec3 color = albedo * (ambient + direct + pointTerm);

    // Simple gamma-ish curve for the (non-sRGB) default framebuffer.
    color = pow(max(color, vec3(0.0)), vec3(1.0 / 2.2));
    fragColor = vec4(color, 1.0);
}
