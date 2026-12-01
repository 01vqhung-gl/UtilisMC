#version 120
// Uses the vanilla dirt texture (u_texture) and animates a colour tint over it.
uniform sampler2D u_texture;
uniform float u_time;
uniform vec2 u_resolution;

void main() {
    vec2 uv = gl_FragCoord.xy / 32.0 / 2.0;
    vec3 dirt = texture2D(u_texture, uv).rgb;
    vec3 tint = 0.6 + 0.4 * cos(u_time * 0.5 + vec3(0.0, 2.0, 4.0));
    gl_FragColor = vec4(dirt * tint * 1.5, 1.0);
}
