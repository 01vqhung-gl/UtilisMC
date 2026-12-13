// Shadertoy-style shader (mainImage): soft glowing blobs that merge and split like a lava lamp.
void mainImage(out vec4 fragColor, in vec2 fragCoord) {
    vec2 p = (fragCoord - 0.5 * iResolution.xy) / iResolution.y;
    float field = 0.0;
    for (int i = 0; i < 6; i++) {
        float k = float(i);
        vec2 c = vec2(sin(iTime * (0.21 + 0.07 * k) + k * 2.1) * 0.55,
                      cos(iTime * (0.17 + 0.05 * k) + k * 1.3) * 0.32);
        float r = 0.09 + 0.02 * k;
        field += r * r / (dot(p - c, p - c) + 0.0005);
    }
    float m = smoothstep(0.9, 1.4, field);
    vec3 bg = mix(vec3(0.12, 0.02, 0.18), vec3(0.02, 0.02, 0.12), fragCoord.y / iResolution.y);
    vec3 blob = mix(vec3(1.0, 0.35, 0.1), vec3(1.0, 0.85, 0.3), clamp((field - 1.0) * 0.25, 0.0, 1.0));
    fragColor = vec4(mix(bg, blob, m), 1.0);
}
