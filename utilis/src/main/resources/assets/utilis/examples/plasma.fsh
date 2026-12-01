#version 120
// Native shader. Uniforms: u_time (s), u_resolution (px), u_mouse (px), u_texture (vanilla dirt).
uniform float u_time;
uniform vec2 u_resolution;

void main() {
    vec2 uv = gl_FragCoord.xy / u_resolution;
    float t = u_time * 0.3;
    vec3 col = 0.5 + 0.5 * cos(t + uv.xyx * 3.0 + vec3(0.0, 2.0, 4.0));
    gl_FragColor = vec4(col, 1.0);
}
