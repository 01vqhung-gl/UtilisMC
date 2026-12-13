#version 120
// Stars flying towards the camera.
uniform float u_time;
uniform vec2 u_resolution;

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
}

void main() {
    vec2 p = (gl_FragCoord.xy - 0.5 * u_resolution) / u_resolution.y;
    vec3 col = vec3(0.0, 0.0, 0.02);
    for (int i = 0; i < 4; i++) {
        float layer = float(i);
        float depth = fract(u_time * 0.08 + layer * 0.25);
        float scale = mix(18.0, 1.0, depth) * (1.0 + layer * 0.4);
        vec2 g = p * scale + layer * 17.3;
        vec2 cell = floor(g);
        vec2 f = fract(g) - 0.5;
        float h = hash(cell + layer);
        vec2 pos = vec2(hash(cell + 3.1), hash(cell + 7.7)) - 0.5;
        float d = length(f - pos * 0.7);
        float size = 0.03 + 0.05 * h;
        float star = (1.0 - smoothstep(0.0, size, d)) * step(0.6, h);
        float fade = smoothstep(0.0, 0.2, depth) * (1.0 - smoothstep(0.7, 1.0, depth));
        col += vec3(0.8 + 0.2 * h, 0.9, 1.0) * star * fade;
    }
    gl_FragColor = vec4(col, 1.0);
}
