#version 150

#moj_import <sta:nuke_common.glsl>

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;
uniform sampler2D Sampler3;
uniform sampler2D Sampler4;
uniform sampler2D Sampler5;
uniform sampler2D Sampler6;
uniform sampler2D Sampler7;
uniform sampler2D Sampler8;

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
uniform vec3 CamForward;
uniform float ShadowTaps;
uniform float Toon;
uniform float ToonPixel;
uniform float Grade;
uniform vec2 VolumeTexel;
uniform vec2 DustTexel;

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

vec4 smoothed(sampler2D tex, vec2 uv, vec2 texel) {
    vec4 c = texture(tex, uv);
    if (texel.x <= 0.0) {
        return c;
    }
    vec2 o = texel * 0.5;
    return (c + texture(tex, uv + vec2(o.x, o.y)) + texture(tex, uv + vec2(-o.x, o.y)) + texture(tex, uv + vec2(0.0, -o.y * 2.0)))
            * 0.25;
}

vec3 worldAt(vec2 uv, float depth) {
    vec4 p = InvViewProj * vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    return p.xyz / p.w;
}

vec3 sceneAt(vec2 uv, float viewZ) {
    vec3 dir = normalize(worldAt(uv, 1.0));
    return dir * (viewZ / max(dot(dir, CamForward), 1e-4));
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

    float viewZ = texture(Sampler1, suv).r;
    vec3 scene;
    if (Aberration > 0.001) {
        vec2 split = (suv - 0.5) * Aberration * 0.012;
        scene = vec3(texture(Sampler0, suv + split).r, texture(Sampler0, suv).g, texture(Sampler0, suv - split).b);
    } else {
        scene = texture(Sampler0, suv).rgb;
    }
    vec3 colour = toLinear(scene);
    bool sky = viewZ <= 0.0;
    vec3 P = sky ? rd * 4000.0 : sceneAt(suv, viewZ);
    float sceneDist = length(P);

    if (!sky) {
        vec3 unbent = sceneAt(uv, texture(Sampler1, uv).r);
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
            float taps = clamp(ShadowTaps, 1.0, 8.0);
            float od = 0.0;
            for (int k = 0; k < 8; k++) {
                if (float(k) >= taps) {
                    break;
                }
                float a = float(k) * 2.39996;
                float r = 3.5 * sqrt((float(k) + 0.5) / taps);
                od += sunDepth(g + (side * cos(a) + up * sin(a)) * r);
            }
            float shade = exp(-od / taps * 0.55);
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
            float open = (texture(Sampler1, s).r <= 0.0 ? 1.0 : 0.0) * (1.0 - texture(Sampler2, s).a);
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
        if (Toon > 0.5) {
            float size = max(ToonPixel, 1.0);
            vec2 anchor = BurstScreen * ScreenSize;
            ivec2 cell = ivec2(floor((gl_FragCoord.xy - anchor) / size) - floor(-anchor / size));
            dustFront = texelFetch(Sampler7, cell, 0);
            dustBack = texelFetch(Sampler8, cell, 0);
        } else {
            dustFront = smoothed(Sampler7, uv, DustTexel);
            dustBack = smoothed(Sampler8, uv, DustTexel);
        }
    }
    colour = colour * dustBack.a + dustBack.rgb;

    vec4 volume = smoothed(Sampler2, uv, VolumeTexel);
    colour = colour * (1.0 - volume.a) + volume.rgb;
    colour = colour * dustFront.a + dustFront.rgb;
    float bloomReach = Toon > 0.5 ? dustFront.a : 1.0;
    colour += (texture(Sampler3, uv).rgb * BloomStrength.x + texture(Sampler4, uv).rgb * BloomStrength.y
            + texture(Sampler5, uv).rgb * BloomStrength.z + texture(Sampler6, uv).rgb * BloomStrength.w) * bloomReach;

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
    float grade = Grade * max(volume.a, 1.0 - min(dustFront.a, dustBack.a));
    if (grade > 0.0) {
        colour *= mix(vec3(1.0), vec3(1.14, 0.99, 0.8), grade);
    }
    colour = toGamma(shoulder(colour));
    if (grade > 0.0) {
        float luma = dot(colour, vec3(0.2126, 0.7152, 0.0722));
        colour = mix(vec3(luma), colour, 1.0 + 0.18 * grade);
        colour = mix(colour, colour * colour * (3.0 - 2.0 * colour), 0.35 * grade);
        colour = max(colour, vec3(0.0));
    }
    float dither = hash12(gl_FragCoord.xy + fract(Seconds) * 61.0) - 0.5;
    fragColor = vec4(colour + dither / 255.0, 1.0);
}
