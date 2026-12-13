// Shadertoy-style shader (mainImage). Available: iResolution, iTime, iTimeDelta, iFrame, iMouse.
void mainImage(out vec4 fragColor, in vec2 fragCoord) {
    vec2 uv = fragCoord / iResolution.xy;
    float w = sin(uv.x * 8.0 + iTime) * 0.05 + sin(uv.x * 3.0 - iTime * 0.7) * 0.08;
    float band = smoothstep(0.02, 0.0, abs(uv.y - 0.5 - w));
    vec3 col = mix(vec3(0.05, 0.08, 0.2), vec3(0.2, 0.7, 1.0), band + uv.y * 0.3);
    fragColor = vec4(col, 1.0);
}
