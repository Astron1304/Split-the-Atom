#version 150

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

uniform mat4 ProjMat;
uniform vec2 ScreenSize;

uniform vec3 SeamOrigin;
uniform vec3 SeamU;
uniform vec3 SeamN;
uniform vec3 SeamH;
uniform float SeamHalf;
uniform float Taper;
uniform vec3 BoxMin;
uniform vec3 BoxMax;
uniform float Age;
uniform int Mode;
uniform float Strength;
uniform vec3 CamForward;
uniform vec3 SunDir;
uniform vec3 SunColor;
uniform vec3 SkyColor;
uniform vec2 LightLevel;

in vec3 vRel;

out vec4 fragColor;

const int STEPS = 22;

float hash13(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.zyx + 31.32);
    return fract((p.x + p.y) * p.z);
}

float valueNoise3(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    vec3 u = f * f * (3.0 - 2.0 * f);
    float n000 = hash13(i);
    float n100 = hash13(i + vec3(1.0, 0.0, 0.0));
    float n010 = hash13(i + vec3(0.0, 1.0, 0.0));
    float n110 = hash13(i + vec3(1.0, 1.0, 0.0));
    float n001 = hash13(i + vec3(0.0, 0.0, 1.0));
    float n101 = hash13(i + vec3(1.0, 0.0, 1.0));
    float n011 = hash13(i + vec3(0.0, 1.0, 1.0));
    float n111 = hash13(i + vec3(1.0, 1.0, 1.0));
    return mix(mix(mix(n000, n100, u.x), mix(n010, n110, u.x), u.y),
               mix(mix(n001, n101, u.x), mix(n011, n111, u.x), u.y), u.z);
}

float fbm(vec3 p) {
    float v = 0.0;
    float a = 0.5;
    for (int i = 0; i < 3; i++) {
        v += a * valueNoise3(p);
        p = p * 2.07 + vec3(3.1, 7.7, 1.9);
        a *= 0.5;
    }
    return v / 0.875;
}

float seamWeight(float u) {
    float ends = smoothstep(SeamHalf + 0.10, SeamHalf - 0.04, abs(u));
    float hinge = clamp(1.0 - (u + SeamHalf) / (2.0 * SeamHalf), 0.0, 1.0);
    return ends * mix(1.0, hinge * hinge, Taper);
}

float reachAt(float t) {
    return 0.6 * (1.0 - exp(-t / 0.16));
}

float exhaleDensity(vec3 q, float t) {
    float u = q.x;
    float n = q.y;
    float h = q.z;
    float weight = seamWeight(u) * smoothstep(0.0, 0.025, t) * exp(-t / 0.4);
    if (weight < 0.003) {
        return 0.0;
    }
    float reach = reachAt(t);
    float spread = 0.014 + 0.16 * max(n, 0.0);
    float centre = 0.06 * n + 0.04 * t;

    float behindFront = smoothstep(reach + 0.06, reach - 0.16, n) * smoothstep(-0.03, 0.015, n);
    float sheet = exp(-pow((h - centre) / spread, 2.0)) * behindFront;

    vec2 lip = vec2(n - reach, h - centre);
    float radius = spread * 0.85 + 0.02;
    float ring = exp(-pow((length(lip) - radius) / (0.4 * radius + 0.01), 2.0));

    if (sheet + ring < 0.01) {
        return 0.0;
    }
    float turbulence = fbm(vec3(u * 6.0, n * 9.0 - t * 7.0, h * 9.0 + t * 1.5));
    float wisps = turbulence * turbulence * turbulence;
    float d = sheet * (0.12 + 2.2 * wisps);
    if (ring > 0.01) {
        float swirl = fbm(vec3(u * 7.0, atan(lip.y, lip.x) * 1.6 + t * 9.0, length(lip) * 14.0));
        d += ring * (0.15 + 2.0 * swirl * swirl * swirl);
    }
    return d * weight;
}

float inhaleDensity(vec3 q, float t) {
    float u = q.x;
    float n = q.y;
    float h = q.z;
    float r = length(vec2(max(n, 0.0), h));
    float weight = seamWeight(u) * smoothstep(0.0, 0.04, t) * exp(-t / 0.36);
    float shell = exp(-r / 0.15) * smoothstep(-0.02, 0.02, n);
    if (weight * shell < 0.003) {
        return 0.0;
    }
    float theta = atan(h, max(n, 0.001));
    float streaks = fbm(vec3(u * 5.0, theta * 2.4, r * 12.0 + t * 15.0));
    return shell * streaks * streaks * 4.5 * weight;
}

float density(vec3 q, float t) {
    return Mode == 0 ? exhaleDensity(q, t) : inhaleDensity(q, t);
}

vec3 advectForMotes(vec3 q, float t) {
    if (Mode == 0) {
        return q - vec3(0.0, reachAt(t) * 0.85, 0.03 * t);
    }
    float r = length(vec2(max(q.y, 0.0), q.z)) + 1e-3;
    return q * (1.0 + t * 0.9 / r);
}

vec3 toLocal(vec3 p) {
    vec3 d = p - SeamOrigin;
    return vec3(dot(d, SeamU), dot(d, SeamN), dot(d, SeamH));
}

float phaseHG(float c, float g) {
    float g2 = g * g;
    return (1.0 - g2) / (4.0 * 3.14159 * pow(max(1e-3, 1.0 + g2 - 2.0 * g * c), 1.5));
}

void main() {
    vec2 screenUV = gl_FragCoord.xy / ScreenSize;
    vec3 dir = normalize(vRel);

    vec3 ro = toLocal(vec3(0.0));
    vec3 rd = vec3(dot(dir, SeamU), dot(dir, SeamN), dot(dir, SeamH));
    vec3 inv = 1.0 / (rd + vec3(1e-6));
    vec3 ta = (BoxMin - ro) * inv;
    vec3 tb = (BoxMax - ro) * inv;
    vec3 tmin = min(ta, tb);
    vec3 tmax = max(ta, tb);
    float t0 = max(max(max(tmin.x, tmin.y), tmin.z), 0.0);
    float t1 = min(min(tmax.x, tmax.y), tmax.z);

    float sceneDepth = texture(Sampler1, screenUV).r;
    if (sceneDepth < 0.99999) {
        float ndc = sceneDepth * 2.0 - 1.0;
        float viewZ = abs(ProjMat[3][2] / (ndc + ProjMat[2][2]));
        t1 = min(t1, viewZ / max(dot(dir, CamForward), 1e-3));
    }

    float column = 0.0;
    float motes = 0.0;
    if (t1 > t0) {
        float dt = (t1 - t0) / float(STEPS);
        float jitter = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))) * 0.35;
        for (int i = 0; i < STEPS; i++) {
            float t = t0 + (float(i) + jitter) * dt;
            vec3 q = ro + rd * t;
            float d = density(q, Age);
            column += d * dt;

            vec3 m = advectForMotes(q, Age) * 46.0;
            vec3 cell = floor(m);
            if (hash13(cell) > 0.992) {
                vec3 offset = fract(m) - 0.5 - (vec3(hash13(cell + 7.1), hash13(cell + 3.3), hash13(cell + 5.9)) - 0.5) * 0.5;
                motes += exp(-dot(offset, offset) * 70.0) * min(d * 3.0, 1.0) * dt * 30.0;
            }
        }
    }

    float sky = LightLevel.x;
    float block = LightLevel.y;
    float cosTheta = dot(dir, normalize(SunDir));
    vec3 ambient = SkyColor * max(sky, 0.12);
    vec3 sun = SunColor * phaseHG(cosTheta, 0.55) * 4.0 * sky;
    vec3 torch = vec3(1.0, 0.8, 0.58) * block * 0.7;
    vec3 mist = ambient * 1.05 + sun + torch;

    float haze = (1.0 - exp(-column * 5.5)) * 0.42 * Strength;

    float flowTime = Age * (Mode == 0 ? 2.2 : -2.6);
    vec2 warpCoord = screenUV * vec2(ScreenSize.x / ScreenSize.y, 1.0) * 11.0;
    vec2 warp = vec2(valueNoise3(vec3(warpCoord, flowTime)), valueNoise3(vec3(warpCoord + 17.3, flowTime + 4.1))) - 0.5;
    vec2 offsetPx = warp * min(haze * 6.0, 1.0) * 5.0 * Strength;
    vec3 refracted = texture(Sampler0, screenUV + offsetPx / ScreenSize).rgb;

    vec3 colour = mix(refracted, mist, haze);
    colour += (sun * 0.9 + ambient * 0.5 + torch) * min(motes, 1.0) * 0.35 * Strength;

    float coverage = clamp(haze * 12.0 + motes * 4.0, 0.0, 1.0);
    if (coverage < 0.002) {
        discard;
    }
    fragColor = vec4(colour, coverage);
}
