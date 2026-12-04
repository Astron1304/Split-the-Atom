#version 150

uniform sampler2D Sampler0;

in vec2 texCoord;

out vec4 fragColor;

void main() {
    fragColor = vec4(texture(Sampler0, texCoord).r, 0.0, 0.0, 1.0);
}
