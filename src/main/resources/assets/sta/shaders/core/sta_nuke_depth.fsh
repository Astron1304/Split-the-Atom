#version 150

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;

uniform mat4 McInvProj;
uniform mat4 DhInvProj;
uniform vec4 DhParams;
uniform mat4 VoxyInvProj;
uniform float VoxyActive;

in vec2 texCoord;

out vec4 fragColor;

const float LOD_CLAMP = 0.9999998;

float viewZ(mat4 invProj, vec2 uv, float ndcZ) {
    vec4 v = invProj * vec4(uv * 2.0 - 1.0, ndcZ, 1.0);
    return -v.z / v.w;
}

void main() {
    vec2 uv = texCoord;
    float mc = texture(Sampler0, uv).r;
    if (mc < LOD_CLAMP) {
        fragColor = vec4(viewZ(McInvProj, uv, mc * 2.0 - 1.0), 0.0, 0.0, 1.0);
        return;
    }
    float z = 0.0;
    if (DhParams.x > 0.5) {
        float d = texture(Sampler1, uv).r;
        if (abs(d - DhParams.w) > 1e-7) {
            float dz = viewZ(DhInvProj, uv, d * DhParams.y + DhParams.z);
            if (dz > 0.0) {
                z = dz;
            }
        }
    }
    if (VoxyActive > 0.5) {
        float d = texture(Sampler2, uv).r;
        if (d > 0.0 && d < 1.0) {
            float vz = viewZ(VoxyInvProj, uv, d * 2.0 - 1.0);
            if (vz > 0.0 && (z <= 0.0 || vz < z)) {
                z = vz;
            }
        }
    }
    fragColor = vec4(z, 0.0, 0.0, 1.0);
}
