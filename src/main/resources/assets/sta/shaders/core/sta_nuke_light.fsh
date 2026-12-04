#version 150

#moj_import <sta:nuke_common.glsl>

uniform vec3 GridSize;
uniform float Layer;

out vec4 fragColor;

void main() {
    vec3 cell = vec3(gl_FragCoord.xy, Layer + 0.5) / GridSize;
    vec3 q = mix(GridMin, GridMax, cell);
    Cloud c = cloudAt(Tau);

    float odSun = opticalDepth(q, LightDir, c, 12, 0.3, 1.42, 70.0);
    float odUp = opticalDepth(q, vec3(0.0, 1.0, 0.0), c, 7, 0.4, 1.6, 30.0);
    float odFire = 0.0;
    if (glow(c.coreT) > 1e-4) {
        vec3 toLight = coreLightPos(q, c) - q;
        float dl = length(toLight);
        if (dl > 0.2) {
            odFire = opticalDepth(q, toLight / dl, c, 8, 0.3, 1.45, max(dl - 0.4 - c.fireball * c.fireballW * 0.9, 0.0));
        }
    }
    fragColor = vec4(odSun, odUp, odFire, 1.0);
}
