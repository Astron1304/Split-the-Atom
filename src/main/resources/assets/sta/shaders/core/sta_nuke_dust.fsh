#version 150

#moj_import <sta:nuke_common.glsl>
#moj_import <sta:nuke_dust.glsl>

uniform sampler2D Sampler1;

uniform mat4 InvViewProj;
uniform vec3 CamForward;
uniform vec3 FirePos;
uniform vec3 FireRadiance;
uniform float FireRadius;
uniform float Layer;
uniform float DustSpacing;

in vec2 texCoord;

out vec4 fragColor;

vec3 worldAt(vec2 uv, float depth) {
    vec4 p = InvViewProj * vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    return p.xyz / p.w;
}

void main() {
    fragColor = vec4(0.0, 0.0, 0.0, 1.0);
    vec2 uv = texCoord;
    vec3 rd = normalize(worldAt(uv, 1.0));
    float viewZ = texture(Sampler1, uv).r;
    float sceneDist = viewZ <= 0.0 ? 4000.0 : viewZ / max(dot(rd, CamForward), 1e-4);
    vec3 ro = -Burst / Scale;
    float t0;
    float t1;
    float split;
    if (ShockR <= 0.0 || !dustSpan(ro, rd, sceneDist / Scale, t0, t1, split)) {
        return;
    }
    float steps = dustSteps();
    if (DustSpacing > 0.0) {
        steps = clamp(ceil((t1 - t0) / DustSpacing), 8.0, steps);
    }
    float dt = (t1 - t0) / steps;
    float ign = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    bool back = Layer > 0.5;
    float first = back ? max(floor((split - t0) / dt - ign), 0.0) : 0.0;
    if (first >= steps) {
        return;
    }
    float phase = 0.55 + 0.9 * pow(max(dot(rd, LightDir), 0.0), 6.0);
    vec3 fireUnits = (FirePos - Burst) / Scale;
    float fireR = FireRadius / Scale;
    vec3 L = vec3(0.0);
    float T = 1.0;
    for (int i = int(first); i < MAX_DUST_STEPS; i++) {
        if (float(i) >= steps) {
            break;
        }
        float t = t0 + (float(i) + ign) * dt;
        if (t > split != back) {
            if (back) {
                continue;
            }
            break;
        }
        if (T <= 0.0) {
            break;
        }
        vec3 p = ro + rd * t;
        float sigma = dustDensity(p) * 0.6;
        if (sigma < 1e-4) {
            continue;
        }
        float y = p.y - GroundQ;
        vec3 toFire = fireUnits - p;
        float d2 = dot(toFire, toFire);
        vec3 fire = FireRadiance * (fireR * fireR / (d2 + fireR * fireR)) * 1.5;
        vec3 albedo = vec3(0.46, 0.35, 0.24);
        vec3 lit = albedo * (LightColor * 0.62 * phase * (0.25 + 0.75 * smoothstep(0.0, 6.0, y))
                + SkyColor * 0.8 + fire);
        float tr = exp(-sigma * dt);
        L += T * lit * (1.0 - tr);
        T *= tr;
        if (T < 0.002) {
            T = 0.0;
        }
    }
    fragColor = vec4(L, T);
}
