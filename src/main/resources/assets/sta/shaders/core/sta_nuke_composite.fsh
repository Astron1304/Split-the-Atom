#version 150

#moj_import <sta:nuke_common.glsl>

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;
uniform sampler2D Sampler3;
uniform sampler2D Sampler4;
uniform sampler2D Sampler5;
uniform sampler2D Sampler6;

uniform mat4 InvViewProj;
uniform vec2 ScreenSize;
uniform vec3 FirePos;
uniform vec3 FireRadiance;
uniform float FireRadius;
uniform float AirScatter;
uniform float ShockRadius;
uniform float ShockStrength;
uniform vec2 BurstScreen;
uniform float HazeStrength;
uniform float ShadowStrength;
uniform float Flash;
uniform vec3 FlashColour;
uniform float Exposure;
uniform vec4 Afterimage;
uniform float Aberration;
uniform vec3 SunScreen;
uniform float GodRays;
uniform vec4 BloomStrength;
uniform float RaySamples;
uniform vec2 CloudBand;

in vec2 texCoord;

out vec4 fragColor;

vec3 toLinear(vec3 c) {
    return pow(max(c, vec3(0.0)), vec3(2.2));
}

vec3 toGamma(vec3 c) {
    return pow(max(c, vec3(0.0)), vec3(1.0 / 2.2));
}

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float valueNoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash12(i), hash12(i + vec2(1.0, 0.0)), u.x),
               mix(hash12(i + vec2(0.0, 1.0)), hash12(i + vec2(1.0, 1.0)), u.x), u.y);
}

vec3 worldAt(vec2 uv, float depth) {
    vec4 p = InvViewProj * vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    return p.xyz / p.w;
}

vec3 shoulder(vec3 c) {
    const float KNEE = 0.72;
    vec3 over = max(c - KNEE, 0.0);
    vec3 rolled = KNEE + (1.0 - KNEE) * (1.0 - exp(-over / (1.0 - KNEE)));
    vec3 mapped = mix(c, rolled, step(KNEE, c));
    float peak = max(max(c.r, c.g), c.b);
    float bleach = smoothstep(2.0, 14.0, peak);
    return mix(mapped, vec3(max(max(mapped.r, mapped.g), mapped.b)), bleach * 0.7);
}

const int DUST_STEPS = 192;

float dustDensity(vec3 p) {
    float rho = length(p.xz);
    float behind = ShockR - rho;
    if (behind < -1.0) {
        return 0.0;
    }
    float passed = max(behind, 0.0) * Scale / 120.0;
    vec2 dir = p.xz / max(rho, 1e-4);
    float y = p.y - GroundQ;
    vec3 drift = vec3(dir.x, 0.0, dir.y) * min(passed * 1.6, 7.0) + vec3(0.0, -passed * 0.25, 0.0);
    vec4 n = texture(NoiseVol, (p * vec3(0.55, 1.3, 0.55) - drift + vec3(Seed * 1.9)) / MEDIUM_TILE);
    vec4 big = texture(NoiseVol, (p * vec3(0.22, 0.5, 0.22) - drift * 0.4 + vec3(Seed * 0.7)) / BILLOW_TILE);
    float top = 0.8 + 6.5 * (1.0 - exp(-passed / 2.5)) + 0.03 * passed + 5.0 * exp(-max(behind, 0.0) / 5.0);
    vec4 fine = texture(NoiseVol, (p * vec3(1.6, 2.2, 1.6) - drift * 1.5 + vec3(Seed * 3.1)) / MEDIUM_TILE);
    top *= (0.4 + 1.2 * big.r) * (0.65 + 0.7 * n.b) * (0.8 + 0.4 * fine.r) * smoothstep(-1.5, 5.0, behind);
    top = min(top, 1.0 + max(rho - 5.0, 0.0) * 0.28);
    float body = smoothstep(top, top * 0.15, y + (n.r - 0.5) * 1.6) * smoothstep(-1.0, 0.6, behind)
            * smoothstep(0.3, 0.62, n.g * 0.4 + big.g * 0.4 + fine.g * 0.2);
    float strength = 1.0 / (1.0 + pow(rho / 20.0, 3.0)) * (1.0 - smoothstep(40.0, 75.0, rho))
            * smoothstep(3.0, 9.0, rho);
    float settle = exp(-passed / 22.0) * (1.0 - smoothstep(150.0, 200.0, Seconds));
    return body * strength * settle * smoothstep(0.0, 0.25, Seconds) * (1.0 - smoothstep(25.0, 60.0, -GroundQ));
}

void groundDust(vec3 ro, vec3 rd, float tMax, vec3 fireUnits, float fireR, out vec4 front, out vec4 back) {
    front = vec4(0.0, 0.0, 0.0, 1.0);
    back = front;
    float top = GroundQ + 14.0;
    float t0 = 0.0;
    float t1 = tMax;
    if (abs(rd.y) > 1e-5) {
        float a = (GroundQ - ro.y) / rd.y;
        float b = (top - ro.y) / rd.y;
        t0 = max(t0, min(a, b));
        t1 = min(t1, max(a, b));
    } else if (ro.y < GroundQ || ro.y > top) {
        return;
    }
    float R = min(ShockR + 1.0, 125.0);
    float bq = dot(ro.xz, rd.xz);
    float aq = dot(rd.xz, rd.xz);
    float cq = dot(ro.xz, ro.xz) - R * R;
    float disc = bq * bq - aq * cq;
    if (disc <= 0.0 || aq < 1e-8) {
        return;
    }
    float sq = sqrt(disc);
    t0 = max(t0, (-bq - sq) / aq);
    t1 = min(t1, (-bq + sq) / aq);
    if (t1 <= t0) {
        return;
    }
    float dt = (t1 - t0) / float(DUST_STEPS);
    float ign = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    float cosSun = dot(rd, LightDir);
    float phase = 0.55 + 0.9 * pow(max(cosSun, 0.0), 6.0);
    float split = -dot(ro.xz, rd.xz) / aq;
    vec3 L = vec3(0.0);
    float T = 1.0;
    bool behind = false;
    for (int i = 0; i < DUST_STEPS; i++) {
        float t = t0 + (float(i) + ign) * dt;
        if (!behind && t > split) {
            behind = true;
            front = vec4(L, T);
            L = vec3(0.0);
            T = 1.0;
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
    }
    if (behind) {
        back = vec4(L, T);
    } else {
        front = vec4(L, T);
    }
}

void main() {
    vec2 uv = texCoord;
    vec3 rd = normalize(worldAt(uv, 1.0));

    vec2 offset = vec2(0.0);
    vec2 aspect = vec2(ScreenSize.x / ScreenSize.y, 1.0);
    float burstAlong = dot(Burst, rd);
    float pass = burstAlong > 0.0 ? length(Burst - rd * burstAlong) : length(Burst);
    if (ShockStrength > 0.0 && length(Burst) > ShockRadius) {
        float width = ShockRadius * 0.14 + 3.0;
        float x = (pass - ShockRadius) / width;
        float lens = ShockStrength * exp(-x * x) * x;
        vec2 away = (uv - BurstScreen) * aspect;
        offset += normalize(away + 1e-5) / aspect * lens * 0.018;
    }
    if (HazeStrength > 0.0) {
        float reach = exp(-pow(pass / max(FireRadius * 2.2, 1.0), 2.0)) * smoothstep(-0.2, 0.3, rd.y - normalize(Burst).y + 0.15);
        if (reach > 0.01) {
            vec2 np = uv * aspect * vec2(55.0, 32.0) + vec2(0.0, -Seconds * 3.1);
            vec2 wobble = vec2(valueNoise(np), valueNoise(np + 17.3)) - 0.5;
            offset += wobble * 0.006 * HazeStrength * reach;
        }
    }
    vec2 suv = clamp(uv + offset, vec2(0.001), vec2(0.999));

    float depth = texture(Sampler1, suv).r;
    vec3 scene;
    if (Aberration > 0.001) {
        vec2 split = (suv - 0.5) * Aberration * 0.012;
        scene = vec3(texture(Sampler0, suv + split).r, texture(Sampler0, suv).g, texture(Sampler0, suv - split).b);
    } else {
        scene = texture(Sampler0, suv).rgb;
    }
    vec3 colour = toLinear(scene);
    bool sky = depth >= 1.0;
    vec3 P = sky ? rd * 4000.0 : worldAt(suv, depth);
    float sceneDist = length(P);

    if (!sky) {
        vec3 unbent = worldAt(uv, texture(Sampler1, uv).r);
        vec3 dx = dFdx(unbent);
        vec3 dy = dFdy(unbent);
        vec3 cr = cross(dx, dy);
        vec3 n = dot(cr, cr) > 1e-12 ? normalize(cr) : -rd;
        if (dot(n, rd) > 0.0) {
            n = -n;
        }
        vec3 toFire = FirePos - P;
        float d2 = dot(toFire, toFire);
        float facing = max(dot(n, toFire * inversesqrt(max(d2, 1e-4))), 0.0);
        float r2 = FireRadius * FireRadius;
        vec3 irradiance = FireRadiance * (r2 * 3.0 / (d2 + r2 * 3.0)) * (0.25 + 0.75 * facing);
        float lum = dot(colour, vec3(0.2126, 0.7152, 0.0722));
        vec3 albedo = min(mix(vec3(0.3), colour / max(lum, 1e-4) * 0.3, smoothstep(0.0, 0.004, lum)), vec3(0.7));
        vec3 lit = max(colour * irradiance * 1.2, albedo * irradiance * 3.5) + irradiance * 0.002;
        colour += lit / (1.0 + dot(lit, vec3(0.2126, 0.7152, 0.0722)) * 0.6);

        if (ShadowStrength > 0.0 && (P.y < CloudBand.x || P.y > CloudBand.y)) {
            vec3 g = (P - Burst) / Scale;
            vec3 side = normalize(cross(LightDir, vec3(0.0, 1.0, 0.0)) + vec3(1e-4));
            vec3 up = cross(side, LightDir);
            float od = 0.0;
            for (int k = 0; k < 8; k++) {
                float a = float(k) * 2.39996;
                float r = 3.5 * sqrt((float(k) + 0.5) / 8.0);
                od += sunDepth(g + (side * cos(a) + up * sin(a)) * r);
            }
            float shade = exp(-od / 8.0 * 0.55);
            colour *= mix(1.0, 0.18 + 0.82 * shade, ShadowStrength);
        }
    }

    {
        float s0 = dot(FirePos, rd);
        float h = sqrt(max(dot(FirePos, FirePos) - s0 * s0, FireRadius * FireRadius * 0.25));
        float integral = (atan((sceneDist - s0) / h) - atan(-s0 / h)) / h;
        colour += FireRadiance * FireRadius * FireRadius * integral * AirScatter;
    }

    if (GodRays > 0.0 && SunScreen.z > 0.0) {
        vec2 toSun = SunScreen.xy - uv;
        const int MAX_SAMPLES = 48;
        float samples = clamp(RaySamples, 1.0, float(MAX_SAMPLES));
        float falloff = pow(0.965, float(MAX_SAMPLES) / samples);
        float decay = 1.0;
        float shafts = 0.0;
        float ign = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
        for (int i = 0; i < MAX_SAMPLES; i++) {
            if (float(i) >= samples) {
                break;
            }
            vec2 s = uv + toSun * ((float(i) + ign) / samples);
            if (any(lessThan(s, vec2(0.0))) || any(greaterThan(s, vec2(1.0)))) {
                break;
            }
            float open = (texture(Sampler1, s).r >= 1.0 ? 1.0 : 0.0) * (1.0 - texture(Sampler2, s).a);
            shafts += open * decay;
            decay *= falloff;
        }
        shafts /= samples;
        float near = exp(-length(toSun * aspect) * 2.2);
        colour += LightColor * shafts * near * GodRays * 0.9;
    }

    vec4 dustFront = vec4(0.0, 0.0, 0.0, 1.0);
    vec4 dustBack = dustFront;
    if (ShockR > 0.0) {
        groundDust(-Burst / Scale, rd, sceneDist / Scale, (FirePos - Burst) / Scale, FireRadius / Scale, dustFront, dustBack);
    }
    colour = colour * dustBack.a + dustBack.rgb;

    vec4 volume = texture(Sampler2, uv);
    colour = colour * (1.0 - volume.a) + volume.rgb;
    colour = colour * dustFront.a + dustFront.rgb;
    colour += texture(Sampler3, uv).rgb * BloomStrength.x + texture(Sampler4, uv).rgb * BloomStrength.y
            + texture(Sampler5, uv).rgb * BloomStrength.z + texture(Sampler6, uv).rgb * BloomStrength.w;

    colour = colour * Exposure + FlashColour * Flash;
    if (Afterimage.z > 0.001) {
        vec2 d = (uv - Afterimage.xy) * aspect;
        float blob = exp(-dot(d, d) / (Afterimage.w * Afterimage.w));
        float a = Afterimage.z * blob;
        colour = colour * (1.0 - 0.45 * a) + vec3(0.16, 0.05, 0.28) * a * 0.35;
    }

    if (any(isnan(colour)) || any(isinf(colour))) {
        colour = toLinear(scene);
    }
    colour = toGamma(shoulder(colour));
    float dither = hash12(gl_FragCoord.xy + fract(Seconds) * 61.0) - 0.5;
    fragColor = vec4(colour + dither / 255.0, 1.0);
}
