#version 150

uniform sampler2D Sampler0;
uniform vec2 TexelStep;
uniform int Mode;

in vec2 texCoord;

out vec4 fragColor;

void main() {
    if (Mode == 0) {
        vec2 o = TexelStep;
        vec4 sum = texture(Sampler0, texCoord + vec2(-o.x, -o.y))
                + texture(Sampler0, texCoord + vec2(o.x, -o.y))
                + texture(Sampler0, texCoord + vec2(-o.x, o.y))
                + texture(Sampler0, texCoord + vec2(o.x, o.y));
        fragColor = sum * 0.25;
        return;
    }
    vec4 sum = texture(Sampler0, texCoord) * 0.2270270270;
    sum += texture(Sampler0, texCoord + TexelStep * 1.3846153846) * 0.3162162162;
    sum += texture(Sampler0, texCoord - TexelStep * 1.3846153846) * 0.3162162162;
    sum += texture(Sampler0, texCoord + TexelStep * 3.2307692308) * 0.0702702703;
    sum += texture(Sampler0, texCoord - TexelStep * 3.2307692308) * 0.0702702703;
    fragColor = sum;
}
