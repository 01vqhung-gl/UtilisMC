#version 120
// Slow green and violet curtains of light over a dark sky.
uniform float u_time;
uniform vec2 u_resolution;

float band(vec2 uv, float offset, float speed) {
    float wave = sin(uv.x * 3.0 + u_time * speed + offset) * 0.12
               + sin(uv.x * 7.0 - u_time * speed * 0.6 + offset * 2.0) * 0.05;
    float d = abs(uv.y - 0.62 - wave - offset * 0.04);
    return exp(-d * 9.0) * (0.6 + 0.4 * sin(uv.x * 20.0 + u_time * 0.8 + offset));
}

void main() {
    vec2 uv = gl_FragCoord.xy / u_resolution;
    vec3 sky = mix(vec3(0.01, 0.02, 0.06), vec3(0.03, 0.06, 0.14), uv.y);
    vec3 col = sky;
    col += vec3(0.1, 1.0, 0.5) * band(uv, 0.0, 0.35);
    col += vec3(0.5, 0.3, 1.0) * band(uv, 1.7, 0.25) * 0.8;
    col += vec3(0.2, 0.8, 1.0) * band(uv, 3.1, 0.3) * 0.5;
    gl_FragColor = vec4(col, 1.0);
}
