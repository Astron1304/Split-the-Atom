
uniform float DustSteps;

const int MAX_DUST_STEPS = 192;
const float DUST_REACH = 75.0;

float dustDensity(vec3 p) {
    float rho = length(p.xz);
    float behind = ShockR - rho;
    if (behind < -1.0) {
        return 0.0;
    }
    float strength = 1.0 / (1.0 + pow(rho / 20.0, 3.0)) * (1.0 - smoothstep(40.0, DUST_REACH, rho))
            * smoothstep(3.0, 9.0, rho);
    if (strength <= 0.0) {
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
    float settle = exp(-passed / 22.0) * (1.0 - smoothstep(150.0, 200.0, Seconds));
    return body * strength * settle * smoothstep(0.0, 0.25, Seconds) * (1.0 - smoothstep(25.0, 60.0, -GroundQ));
}

bool dustSpan(vec3 ro, vec3 rd, float tMax, out float t0, out float t1, out float split) {
    t0 = 0.0;
    t1 = tMax;
    split = 0.0;
    if (Seconds >= 200.0 || GroundQ <= -60.0) {
        return false;
    }
    float top = GroundQ + 14.0;
    if (abs(rd.y) > 1e-5) {
        float a = (GroundQ - ro.y) / rd.y;
        float b = (top - ro.y) / rd.y;
        t0 = max(t0, min(a, b));
        t1 = min(t1, max(a, b));
    } else if (ro.y < GroundQ || ro.y > top) {
        return false;
    }
    float R = min(ShockR + 1.0, DUST_REACH);
    float bq = dot(ro.xz, rd.xz);
    float aq = dot(rd.xz, rd.xz);
    float cq = dot(ro.xz, ro.xz) - R * R;
    float disc = bq * bq - aq * cq;
    if (disc <= 0.0 || aq < 1e-8) {
        return false;
    }
    float sq = sqrt(disc);
    t0 = max(t0, (-bq - sq) / aq);
    t1 = min(t1, (-bq + sq) / aq);
    split = -bq / aq;
    return t1 > t0;
}

float dustSteps() {
    return clamp(DustSteps, 1.0, float(MAX_DUST_STEPS));
}
