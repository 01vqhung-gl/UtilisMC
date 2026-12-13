#version 120
// A checkered tunnel that you fly through.
uniform float u_time;
uniform vec2 u_resolution;

void main() {
    vec2 p = (gl_FragCoord.xy - 0.5 * u_resolution) / u_resolution.y;
    float r = length(p) + 0.0001;
    float a = atan(p.y, p.x);
    float z = 0.25 / r + u_time * 0.8;
    float bands = floor(z * 2.0) + floor(a * 8.0 / 3.14159265 + u_time * 0.2);
    float checker = mod(bands, 2.0);
    vec3 c1 = vec3(0.1, 0.2, 0.5);
    vec3 c2 = vec3(0.5, 0.2, 0.7);
    vec3 col = mix(c1, c2, checker);
    col *= smoothstep(0.0, 0.35, r);
    gl_FragColor = vec4(col, 1.0);
}
