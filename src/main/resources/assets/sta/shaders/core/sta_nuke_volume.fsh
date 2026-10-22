#version 150

#moj_import <sta:nuke_common.glsl>

uniform sampler2D Sampler0;

uniform mat4 ProjMat;
uniform vec2 TargetSize;
uniform vec3 CamForward;
uniform float PixelAngle;
uniform vec3 ProxyMin;
uniform vec3 ProxyMax;
uniform vec3 HazeColour;
uniform float HazeDensity;
uniform vec3 GroundColor;
uniform float StepScale;
uniform float MaxSteps;
uniform float LocalSteps;
uniform float Detail;

in vec3 vRel;

out vec4 fragColor;

const int MAX_STEPS = 420;
const float EMISSION = 160.0;
const float SUN = 0.62;
const float FIRE_LIGHT = 70.0;
const float MAX_RADIANCE = 3000.0;
const float LOCAL_SHADOW = 2.4;
const int MAX_LOCAL_STEPS = 6;

vec2 boxHit(vec3 ro, vec3 rd, vec3 bmin, vec3 bmax) {
    vec3 inv = 1.0 / rd;
    vec3 t0 = (bmin - ro) * inv;
    vec3 t1 = (bmax - ro) * inv;
    vec3 tmin = min(t0, t1);
    vec3 tmax = max(t0, t1);
    return vec2(max(max(tmin.x, tmin.y), tmin.z), min(min(tmax.x, tmax.y), tmax.z));
}

float hg(float cosT, float g) {
    float g2 = g * g;
    return (1.0 - g2) / pow(max(1.0 + g2 - 2.0 * g * cosT, 1e-4), 1.5);
}

float sunPhase(float cosT, float spread) {
    return mix(hg(cosT, 0.62 * spread), hg(cosT, -0.28 * spread), 0.28);
}

float scattered(float od, float cosT) {
    float sum = 0.0;
    float a = 1.0;
    float b = 1.0;
    float c = 1.0;
    for (int i = 0; i < 4; i++) {
        sum += a * exp(-od * b) * sunPhase(cosT, c);
        a *= 0.55;
        b *= 0.3;
        c *= 0.6;
    }
    return sum;
}

void main() {
    vec3 rd = normalize(vRel);
    vec3 ro = -Burst / Scale;

    vec2 uv = gl_FragCoord.xy / TargetSize;
    float depth = texture(Sampler0, uv).r;
    float tScene = 1e9;
    if (depth < 1.0) {
        float ndc = depth * 2.0 - 1.0;
        float viewZ = abs(ProjMat[3][2] / (ndc + ProjMat[2][2]));
        tScene = viewZ / max(dot(rd, CamForward), 1e-3) / Scale;
    }

    vec2 span = boxHit(ro, rd, (ProxyMin - Burst) / Scale, (ProxyMax - Burst) / Scale);
    float t = max(span.x, 0.0);
    float tEnd = min(span.y, tScene);
    if (tEnd <= t) {
        discard;
    }

    Cloud c = cloudAt(Tau);
    float ign = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    float cosSun = dot(rd, LightDir);
    vec3 coreColour = blackbody(c.coreT);
    float coreGlow = glow(c.coreT);
    float pixel = PixelAngle;
    bool lite = Detail < 0.5;
    float localStep = LOCAL_SHADOW / max(LocalSteps, 1.0);

    vec3 L = vec3(0.0);
    float T = 1.0;
    float distSum = 0.0;
    float distWeight = 0.0;

    for (int i = 0; i < MAX_STEPS; i++) {
        if (t >= tEnd || float(i) >= MaxSteps) {
            break;
        }
        vec3 q = ro + rd * t;
        float dt = clamp(t * pixel * StepScale, 0.09, 0.8);
        float bound = cloudBound(q, c);
        if (bound > dt) {
            t += max(bound * 0.9, dt);
            continue;
        }
        float step = min(dt, tEnd - t);
        vec3 s = ro + rd * (t + step * ign);
        Medium m = cloudMedium(s, c, lite);
        if (m.sigma > 1e-4) {
            vec3 od = bakedDepth(s);
            float odSun = bakedDepth(s + LightDir * LOCAL_SHADOW).r;
            for (int k = 0; k < MAX_LOCAL_STEPS; k++) {
                if (float(k) >= LocalSteps) {
                    break;
                }
                float d = (float(k) + 0.5) * localStep;
                odSun += cloudMedium(s + LightDir * d, c, lite).sigma * localStep;
            }
            float powder = 1.0 - exp(-m.sigma * 1.6);
            vec3 sun = LightColor * SUN * scattered(odSun, cosSun) * mix(1.0, mix(powder, 1.0, 0.5 + 0.5 * cosSun), 0.65);

            vec3 ambient = SkyColor * (0.2 + 0.8 * exp(-od.g * 0.45)) * 0.75
                    + GroundColor * 0.3 * exp(-max(s.y - c.ground, 0.0) * 0.08);

            vec3 fire = vec3(0.0);
            if (coreGlow > 1e-4) {
                float dl = length(coreLightPos(s, c) - s);
                float falloff = 1.0 / (1.0 + dl * dl / (c.rm * c.rm * 0.6));
                fire = coreColour * coreGlow * FIRE_LIGHT * exp(-od.b * 0.7) * falloff;
            }

            vec3 source = m.sigma * m.albedo * (sun + ambient + fire) + m.emission * EMISSION;
            source = min(source, vec3(MAX_RADIANCE * max(m.sigma, 1.0)));
            float tr = exp(-m.sigma * step);
            vec3 integrated = (source - source * tr) / max(m.sigma, 1e-5);
            L += T * integrated;
            float absorbed = T * (1.0 - tr);
            distSum += absorbed * (t + step * ign);
            distWeight += absorbed;
            T *= tr;
            if (T < 0.002) {
                T = 0.0;
                break;
            }
        }
        t += step;
    }

    float alpha = 1.0 - T;
    if (alpha < 0.0005) {
        discard;
    }
    float distance = distSum / max(distWeight, 1e-5) * Scale;
    float haze = (1.0 - exp(-distance * HazeDensity)) * 0.82;
    L = L * (1.0 - haze) + HazeColour * alpha * haze;
    fragColor = vec4(L, alpha);
}
