// Shadertoy-style shader (mainImage): light patterns moving on the bottom of a pool.
void mainImage(out vec4 fragColor, in vec2 fragCoord) {
    vec2 uv = fragCoord / iResolution.y * 6.0;
    float t = iTime * 0.5;
    vec2 p = uv;
    float c = 1.0;
    float inten = 0.005;
    for (int n = 0; n < 4; n++) {
        float tt = t * (1.0 - 3.5 / float(n + 1));
        p = uv + vec2(cos(tt - p.x) + sin(tt + p.y), sin(tt - p.y) + cos(tt + p.x));
        c += 1.0 / length(vec2(uv.x / (sin(p.x + tt) / inten), uv.y / (cos(p.y + tt) / inten)));
    }
    c /= 4.0;
    c = 1.17 - pow(c, 1.4);
    float v = pow(abs(c), 8.0);
    vec3 col = vec3(v) + vec3(0.0, 0.25, 0.4);
    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}
