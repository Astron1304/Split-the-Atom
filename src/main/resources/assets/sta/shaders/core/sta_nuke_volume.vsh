#version 150

in vec3 Position;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec3 ProxyMin;
uniform vec3 ProxyMax;

out vec3 vRel;

void main() {
    vRel = mix(ProxyMin, ProxyMax, Position * 0.5 + 0.5);
    gl_Position = ProjMat * ModelViewMat * vec4(vRel, 1.0);
}
