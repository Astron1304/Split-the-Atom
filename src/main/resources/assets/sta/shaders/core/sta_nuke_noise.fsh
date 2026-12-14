#version 150

uniform float Layer;

out vec4 fragColor;

const float SIZE = 128.0;

uint hash3(int x, int y, int z, int salt) {
    uint h = uint(x) * 0x8da6b343u ^ uint(y) * 0xd8163841u ^ uint(z) * 0xcb1ab31fu ^ uint(salt) * 0x9E3779B1u;
    h ^= h >> 13u;
    h *= 0x5bd1e995u;
    h ^= h >> 15u;
    return h;
}

float unit(uint h) {
    h ^= h >> 16u;
    h *= 0x7feb352du;
    h ^= h >> 15u;
    h *= 0x846ca68bu;
    h ^= h >> 16u;
    return float(h & 0xFFFFFFu) / 16777216.0;
}

int wrap(int a, int n) {
    return a < 0 ? a + n : (a >= n ? a - n : a);
}

float worley(vec3 p, int cells) {
    vec3 x = p * float(cells);
    ivec3 c = ivec3(floor(x));
    float best = 3.4e38;
    for (int oz = -1; oz <= 1; oz++) {
        for (int oy = -1; oy <= 1; oy++) {
            for (int ox = -1; ox <= 1; ox++) {
                ivec3 g = c + ivec3(ox, oy, oz);
                uint h = hash3(wrap(g.x, cells), wrap(g.y, cells), wrap(g.z, cells), cells);
                vec3 d = vec3(g) + vec3(unit(h), unit(h * 0x27d4eb2du), unit(h * 0x165667b1u)) - x;
                best = min(best, dot(d, d));
            }
        }
    }
    return 1.0 - min(1.0, sqrt(best));
}

float fade(float t) {
    return t * t * t * (t * (t * 6.0 - 15.0) + 10.0);
}

float perlin(vec3 x, int period) {
    ivec3 i0 = ivec3(floor(x));
    vec3 f = x - vec3(i0);
    vec3 u = vec3(fade(f.x), fade(f.y), fade(f.z));
    float result = 0.0;
    for (int corner = 0; corner < 8; corner++) {
        ivec3 o = ivec3(corner & 1, (corner >> 1) & 1, (corner >> 2) & 1);
        uint h = hash3(wrap(i0.x + o.x, period), wrap(i0.y + o.y, period), wrap(i0.z + o.z, period), period * 7 + 3);
        vec3 g = vec3(unit(h), unit(h * 0x27d4eb2du), unit(h * 0x165667b1u)) * 2.0 - 1.0;
        float len = length(g) + 1e-9;
        float d = dot(g, f - vec3(o)) / len;
        vec3 w = mix(1.0 - u, u, vec3(o));
        result += d * w.x * w.y * w.z;
    }
    return clamp(result * 1.6, -1.0, 1.0);
}

float perlinFbm(vec3 p, int cells, int octaves) {
    float sum = 0.0;
    float amplitude = 0.5;
    float norm = 0.0;
    for (int o = 0; o < octaves; o++) {
        sum += amplitude * perlin(p * float(cells), cells);
        norm += amplitude;
        amplitude *= 0.5;
        cells *= 2;
    }
    return sum / norm * 0.5 + 0.5;
}

void main() {
    vec3 p = vec3(gl_FragCoord.xy, Layer + 0.5) / SIZE;
    float w4 = worley(p, 4);
    float w8 = worley(p, 8);
    float w16 = worley(p, 16);
    float w32 = worley(p, 32);
    float w64 = worley(p, 64);
    float w128 = worley(p, 128);
    float base = w4 * 0.625 + w8 * 0.25 + w16 * 0.125;
    float perlinWorley = (perlinFbm(p, 4, 6) - (base - 1.0)) / (1.0 - (base - 1.0));
    fragColor = clamp(vec4(perlinWorley,
            w8 * 0.625 + w16 * 0.25 + w32 * 0.125,
            w16 * 0.625 + w32 * 0.25 + w64 * 0.125,
            w32 * 0.625 + w64 * 0.25 + w128 * 0.125), 0.0, 1.0);
}
