#version 150

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;
uniform sampler2D Sampler3;
uniform vec3 BloomStrength;

in vec2 texCoord;

out vec4 fragColor;

void main() {
    vec3 E = texture(Sampler0, texCoord).rgb
            + texture(Sampler1, texCoord).rgb * BloomStrength.x
            + texture(Sampler2, texCoord).rgb * BloomStrength.y
            + texture(Sampler3, texCoord).rgb * BloomStrength.z;
    vec3 colour = 1.0 - exp(-max(E, vec3(0.0)));
    float lit = max(colour.b, colour.g);
    if (lit < 0.0015) {
        discard;
    }
    float ign = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    colour += (ign - 0.5) / 255.0;
    fragColor = vec4(max(colour, vec3(0.0)), clamp(lit * 0.42, 0.0, 0.55));
}
