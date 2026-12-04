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

in vec3 vRel;

out vec4 fragColor;

const int MAX_STEPS = 128;
const float ART_PIXEL = 0.95;
const float BUBBLE = 8.0;

const float PART_CAP = 0.0;
const float PART_STEM = 1.0;
const float PART_SURGE = 2.0;

vec2 boxHit(vec3 ro, vec3 rd, vec3 bmin, vec3 bmax) {
    vec3 inv = 1.0 / rd;
    vec3 t0 = (bmin - ro) * inv;
    vec3 t1 = (bmax - ro) * inv;
    vec3 tmin = min(t0, t1);
    vec3 tmax = max(t0, t1);
    return vec2(max(max(tmin.x, tmin.y), tmin.z), min(min(tmax.x, tmax.y), tmax.z));
}

float lumps(vec3 p, float drift) {
    float n = textureLod(NoiseVol, (p + vec3(Seed, -drift, Seed * 0.7)) / BILLOW_TILE, 2.5).r;
    return saturate((n - 0.5) * 2.4 + 0.5);
}

float toonCap(vec3 p, Cloud c, out float fire) {
    fire = 0.0;
    if (c.capDensity <= 0.0) {
        return 1e5;
    }
    float d = length(p - vec3(0.0, c.H, 0.0)) - c.bound;
    if (d > 1.0) {
        return d;
    }
    vec2 tube;
    d = sdMain(p, c, tube);
    float n = lumps(p * 0.45, Tau * 0.25);
    float amp = mix(c.rm * 0.62, c.fireball * 0.14, c.fireballW);
    d -= (n - 0.5) * amp * 2.0;
    d += (1.0 - c.capDensity) * c.rm * 1.8;

    float hot = saturate(glow(c.coreT) * 6.0);
    float ball = hot * (0.75 + 0.5 * n);
    float tubeDist = length(tube) / max(c.rm, 0.01);
    float gaps = smoothstep(0.52, 0.7, 1.0 - n) * exp(-tubeDist * tubeDist * 0.4);
    float cap = saturate(glow(c.coreT) * 6.0) * gaps * (1.0 - smoothstep(3.0, 22.0, Tau));
    fire = mix(cap, ball, c.fireballW);
    return d;
}

float toonStem(vec3 p, Cloud c) {
    if (c.stemDensity <= 0.0) {
        return 1e5;
    }
    float d = sdStem(p, c);
    if (d > c.stemR * 2.0 + 1.0) {
        return d - c.stemR * 1.5;
    }
    float ang = p.y * 0.12 + Tau * 0.05;
    vec3 sp = vec3(cos(ang) * p.x - sin(ang) * p.z, p.y, sin(ang) * p.x + cos(ang) * p.z);
    float n = lumps(sp * vec3(1.2, 0.4, 1.2), Tau * 1.1);
    float grow = saturate(c.stemDensity / 0.85);
    return d - c.stemR * 0.9 - (n - 0.5) * c.stemR * 1.2 + (1.0 - grow) * c.stemR * 2.0;
}

float toonSurge(vec3 p, Cloud c) {
    if (c.surgeDensity <= 0.0) {
        return 1e5;
    }
    float d = sdSurge(p, c);
    if (d > c.surgeTube * 1.5 + 1.0) {
        return d - c.surgeTube * 0.6;
    }
    float rho = length(p.xz);
    vec2 dir = p.xz / max(rho, 1e-4);
    vec3 sp = vec3(dir.x * (rho - Tau * 0.25), p.y, dir.y * (rho - Tau * 0.25));
    float n = lumps(sp * 1.2 + 7.7, -Tau * 0.15);
    float grow = saturate(c.surgeDensity / 0.5);
    return d - (n - 0.5) * c.surgeTube * 1.2 + (1.0 - grow) * c.surgeTube * 1.6;
}

float toonBubble(vec3 q) {
    float r = max(BUBBLE / Scale, 0.5);
    float d = length(q + Burst / Scale);
    if (d > r * 1.6) {
        return -1e5;
    }
    return r * (0.75 + 0.5 * lumps(q * 0.45 + 3.3, Tau * 0.25)) - d;
}

float toonScene(vec3 q, Cloud c, out vec2 mat) {
    vec3 p = leaned(q, c);
    float fire;
    float cap = toonCap(p, c, fire);
    float stem = toonStem(p, c);
    float surge = toonSurge(p, c);

    float d = smin(cap, stem, max(c.rm * 0.35, 0.3));
    d = smin(d, surge, max(c.surgeTube * 0.6, 0.3));
    d = max(d, groundClip(q, c) - 0.2);
    d = max(d, toonBubble(q));

    float part = PART_CAP;
    float best = cap;
    if (stem < best) {
        best = stem;
        part = PART_STEM;
    }
    if (surge < best) {
        best = surge;
        part = PART_SURGE;
    }
    mat = vec2(part, part == PART_CAP ? fire : 0.0);
    return d;
}

float hash13(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.zyx + 31.32);
    return fract((p.x + p.y) * p.z);
}

vec3 sceneNormal(vec3 q, Cloud c, float e) {
    vec2 m;
    const vec2 k = vec2(1.0, -1.0);
    return normalize(k.xyy * toonScene(q + k.xyy * e, c, m) + k.yyx * toonScene(q + k.yyx * e, c, m)
            + k.yxy * toonScene(q + k.yxy * e, c, m) + k.xxx * toonScene(q + k.xxx * e, c, m));
}

vec3 srgb(vec3 c) {
    return pow(c, vec3(2.2));
}

float flames(vec2 uv) {
    vec3 p = vec3(uv.x * 0.13, uv.y * 0.026 - Tau * 0.06, Seed * 0.013);
    float n = textureLod(NoiseVol, p, 1.0).r * 0.7 + textureLod(NoiseVol, p * 2.3 + 0.37, 1.0).r * 0.3;
    return saturate((n - 0.5) * 2.6 + 0.5);
}

vec3 palette(float heat, float shade, bool dusty) {
    if (heat > 1.0) {
        return srgb(vec3(1.0, 0.98, 0.78)) * 1.6;
    }
    if (heat > 0.8) {
        return srgb(vec3(1.0, 0.86, 0.16)) * 1.35;
    }
    if (heat > 0.63) {
        return srgb(vec3(1.0, 0.56, 0.05)) * 1.2;
    }
    if (heat > 0.49) {
        return srgb(vec3(0.92, 0.26, 0.03));
    }
    if (heat > 0.38) {
        return srgb(vec3(0.56, 0.11, 0.03));
    }
    vec3 smoke = mix(vec3(0.27, 0.23, 0.21), vec3(0.62, 0.56, 0.52), smoothstep(30.0, 90.0, Tau));
    if (dusty) {
        smoke = mix(vec3(0.52, 0.42, 0.31), vec3(0.64, 0.57, 0.5), smoothstep(30.0, 90.0, Tau));
    }
    if (shade > 0.8) {
        return srgb(smoke * mix(1.3, 1.32, float(dusty)));
    }
    if (shade > 0.66) {
        return srgb(smoke * mix(1.3, 1.1, float(dusty)));
    }
    if (shade > 0.33) {
        return srgb(smoke);
    }
    return srgb(smoke * 0.68);
}

void main() {
    vec3 rd = normalize(vRel);
    vec3 ro = -Burst / Scale;

    vec2 uv = gl_FragCoord.xy / TargetSize;
    float viewZ = texture(Sampler0, uv).r;
    float tScene = 1e9;
    if (viewZ > 0.0) {
        tScene = viewZ / max(dot(rd, CamForward), 1e-3) / Scale;
    }

    Cloud c = cloudAt(Tau);
    vec3 centre = vec3(0.0, mix(c.H, c.ground + (c.H - c.ground) * 0.6, 1.0 - c.fireballW), 0.0);
    vec3 forward = normalize(CamForward);
    vec3 right = normalize(cross(forward, abs(forward.y) > 0.999 ? vec3(0.0, 0.0, 1.0) : vec3(0.0, 1.0, 0.0)));
    vec3 up = cross(right, forward);
    float along = dot(rd, forward);
    if (along <= 1e-3) {
        discard;
    }
    vec3 toCentre = centre - ro;
    float dist = max(length(toCentre), c.bound * 0.8);
    float px = max(ART_PIXEL / dist, PixelAngle * 2.0);
    float depthCentre = dot(toCentre, forward);
    vec2 anchor = depthCentre > 0.1 * length(toCentre)
            ? vec2(dot(toCentre, right), dot(toCentre, up)) / depthCentre : vec2(0.0);
    vec2 cell = floor((vec2(dot(rd, right), dot(rd, up)) / along - anchor) / px);
    vec2 snapped = anchor + (cell + 0.5) * px;
    vec2 art = (cell + 0.5) * px * dist;
    vec3 ray = normalize(forward + right * snapped.x + up * snapped.y);

    vec2 span = boxHit(ro, ray, (ProxyMin - Burst) / Scale, (ProxyMax - Burst) / Scale);
    float t = max(span.x, 0.0);
    float tEnd = min(span.y, tScene);
    if (tEnd <= t) {
        discard;
    }

    bool hit = false;
    vec2 mat = vec2(0.0);
    for (int i = 0; i < MAX_STEPS; i++) {
        if (t >= tEnd) {
            break;
        }
        float d = toonScene(ro + ray * t, c, mat);
        if (d < px * 0.15) {
            hit = true;
            break;
        }
        t += max(d * 0.7, px * 0.2);
    }
    if (!hit) {
        discard;
    }

    float fade = max(c.fade, c.fireballW);
    if (hash13(vec3(cell, 0.37) + Seed) > smoothstep(0.0, 0.15, fade)) {
        discard;
    }

    vec3 s = ro + ray * t;
    vec3 n = sceneNormal(s, c, px * 0.6);
    float facing = saturate(dot(n, -ray));
    float under = smoothstep(0.3, -0.6, n.y);

    float heat;
    if (mat.x == PART_STEM) {
        heat = 0.62 + 0.55 * facing;
    } else if (mat.x == PART_SURGE) {
        heat = 0.2 + 0.35 * facing;
    } else {
        float cap = 0.22 + 0.42 * facing + 0.32 * under;
        float ball = 0.6 + 0.5 * facing;
        heat = mix(cap, ball, c.fireballW);
    }
    heat += (flames(art) - 0.5) * 0.55;
    heat += 0.6 * (1.0 - smoothstep(0.05, 0.4, Tau));
    heat -= 0.95 * smoothstep(1.5, 42.0, Tau) * (mat.x == PART_STEM ? 0.85 : 1.0) * (1.0 - 0.35 * under);
    heat -= 0.3 * smoothstep(0.2, 0.9, n.y) * (1.0 - c.fireballW) * (mat.x == PART_CAP ? 1.0 : 0.0);
    if (facing < 0.28) {
        heat -= 0.16;
    }

    float lit = dot(n, LightDir) * 0.5 + 0.5;
    float shade = lit * (0.55 + 0.45 * facing);
    bool dusty = mat.x == PART_SURGE;
    if (dusty) {
        shade = shade * 0.75 + 0.3 * smoothstep(0.1, 0.8, n.y) + (flames(art * 1.7) - 0.5) * 0.35;
    }
    vec3 colour = palette(heat, shade, dusty);
    if (heat <= 0.38) {
        float day = saturate(dot(LightColor, vec3(0.3, 0.55, 0.15)) * 0.7 + dot(SkyColor, vec3(0.3, 0.55, 0.15)));
        colour *= mix(0.2, 1.0, day);
    }

    float haze = (1.0 - exp(-t * Scale * HazeDensity)) * 0.5;
    colour = colour * (1.0 - haze) + HazeColour * haze;
    fragColor = vec4(colour, 1.0);
}
