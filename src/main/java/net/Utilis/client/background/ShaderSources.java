package net.Utilis.client.background;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Builds the GLSL sources. Pure Java (no Minecraft/GL classes) so it can be tested on its own.
 * <p>
 * Every fragment shader is wrapped so that the GUI's vertex colour (which vanilla uses to darken
 * the dirt texture) is applied afterwards, scaled by the configurable brightness.
 */
public final class ShaderSources {

    public static final String VERTEX =
            "#version 120\n"
                    + "void main() {\n"
                    + "    gl_Position = ftransform();\n"
                    + "    gl_TexCoord[0] = gl_MultiTexCoord0;\n"
                    + "    gl_FrontColor = gl_Color;\n"
                    + "}\n";

    /** Draws a screen-sized texture (an offscreen copy of the main menu background) in screen space. */
    public static final String BLIT_FRAGMENT =
            "#version 120\n"
                    + "uniform sampler2D u_image;\n"
                    + "uniform vec2 u_resolution;\n"
                    + "uniform float utilis_brightness;\n"
                    + "void main() {\n"
                    + "    vec3 c = texture2D(u_image, gl_FragCoord.xy / u_resolution).rgb;\n"
                    + "    vec3 tint = clamp(gl_Color.rgb * 4.0, 0.0, 1.0);\n"
                    + "    gl_FragColor = vec4(c * tint * utilis_brightness, gl_Color.a);\n"
                    + "}\n";

    /**
     * Paints the saved frame at the same screen position. The vertex colour tells the draws apart: the middle of a list is
     * drawn with colour 32 (0.125), everything else (full-screen backgrounds, the bars above and below a list) with 64.
     * Only the list middle is darkened by u_listDim (0 = transparent, 1 = black).
     */
    public static final String SNAPSHOT_FRAGMENT =
            "#version 120\n"
                    + "uniform sampler2D u_image;\n"
                    + "uniform vec2 u_resolution;\n"
                    + "uniform float u_listDim;\n"
                    + "void main() {\n"
                    + "    vec3 c = texture2D(u_image, gl_FragCoord.xy / u_resolution).rgb;\n"
                    + "    if (gl_Color.r < 0.19) {\n"
                    + "        c *= 1.0 - u_listDim;\n"
                    + "    }\n"
                    + "    gl_FragColor = vec4(c, 1.0);\n"
                    + "}\n";

    /** Dual Kawase blur, downsample step: u_halfPixel = 0.5 / (size of the target), u_offset spreads the taps. */
    public static final String DOWNSAMPLE_FRAGMENT =
            "#version 120\n"
                    + "uniform sampler2D u_image;\n"
                    + "uniform vec2 u_halfPixel;\n"
                    + "uniform float u_offset;\n"
                    + "void main() {\n"
                    + "    vec2 uv = gl_TexCoord[0].st;\n"
                    + "    vec2 o = u_halfPixel * u_offset;\n"
                    + "    vec3 sum = texture2D(u_image, uv).rgb * 4.0;\n"
                    + "    sum += texture2D(u_image, uv - o).rgb;\n"
                    + "    sum += texture2D(u_image, uv + o).rgb;\n"
                    + "    sum += texture2D(u_image, uv + vec2(o.x, -o.y)).rgb;\n"
                    + "    sum += texture2D(u_image, uv - vec2(o.x, -o.y)).rgb;\n"
                    + "    gl_FragColor = vec4(sum / 8.0, 1.0);\n"
                    + "}\n";

    /** Dual Kawase blur, upsample step: u_halfPixel = 0.5 / (size of the source); u_alpha is the output alpha. */
    public static final String UPSAMPLE_FRAGMENT =
            "#version 120\n"
                    + "uniform sampler2D u_image;\n"
                    + "uniform vec2 u_halfPixel;\n"
                    + "uniform float u_offset;\n"
                    + "uniform float u_alpha;\n"
                    + "void main() {\n"
                    + "    vec2 uv = gl_TexCoord[0].st;\n"
                    + "    vec2 o = u_halfPixel * u_offset;\n"
                    + "    vec3 sum = texture2D(u_image, uv + vec2(-o.x * 2.0, 0.0)).rgb;\n"
                    + "    sum += texture2D(u_image, uv + vec2(-o.x, o.y)).rgb * 2.0;\n"
                    + "    sum += texture2D(u_image, uv + vec2(0.0, o.y * 2.0)).rgb;\n"
                    + "    sum += texture2D(u_image, uv + vec2(o.x, o.y)).rgb * 2.0;\n"
                    + "    sum += texture2D(u_image, uv + vec2(o.x * 2.0, 0.0)).rgb;\n"
                    + "    sum += texture2D(u_image, uv + vec2(o.x, -o.y)).rgb * 2.0;\n"
                    + "    sum += texture2D(u_image, uv + vec2(0.0, -o.y * 2.0)).rgb;\n"
                    + "    sum += texture2D(u_image, uv + vec2(-o.x, -o.y)).rgb * 2.0;\n"
                    + "    gl_FragColor = vec4(sum / 12.0, u_alpha);\n"
                    + "}\n";

    /** Built-in fragment shader for static images: "cover" fit, never stretched. */
    public static final String IMAGE_FRAGMENT =
            "#version 120\n"
                    + "uniform sampler2D u_image;\n"
                    + "uniform vec2 u_resolution;\n"
                    + "uniform vec2 u_imageSize;\n"
                    + "uniform float utilis_brightness;\n"
                    + "uniform float utilis_zoom;\n"
                    + "void main() {\n"
                    + "    vec2 uv = gl_FragCoord.xy / u_resolution;\n"
                    + "    uv = (uv - 0.5) / utilis_zoom + 0.5;\n"
                    + "    uv = 1.0 - abs(mod(uv, 2.0) - 1.0);\n" // mirror when zoomed out
                    + "    float sr = u_resolution.x / u_resolution.y;\n"
                    + "    float ir = u_imageSize.x / u_imageSize.y;\n"
                    + "    vec2 s = sr > ir ? vec2(1.0, ir / sr) : vec2(sr / ir, 1.0);\n"
                    + "    uv = (uv - 0.5) * s + 0.5;\n"
                    + "    uv.y = 1.0 - uv.y;\n"
                    + "    vec3 c = texture2D(u_image, uv).rgb;\n"
                    + "    vec3 d = clamp(gl_Color.rgb * 4.0, 0.0, 1.0) * utilis_brightness;\n"
                    + "    gl_FragColor = vec4(c * d, gl_Color.a);\n"
                    + "}\n";

    private static final Pattern VERSION = Pattern.compile("(?m)^[ \\t]*#version[^\\n]*\\n?");
    private static final Pattern EXTENSION = Pattern.compile("(?m)^[ \\t]*#extension[^\\n]*\\n?");
    private static final Pattern HAS_MAIN = Pattern.compile("\\bvoid\\s+main\\s*\\(");

    /** Reflects coordinates back into [0, s] so a zoomed-out shader is only ever evaluated on-screen. */
    private static final String MIRROR =
            "vec2 utilis_mirror(vec2 p, vec2 s) {\n"
                    + "    vec2 t = mod(p, 2.0 * s);\n"
                    + "    return mix(t, 2.0 * s - t, step(s, t));\n"
                    + "}\n";

    private static final String TINT =
            "vec3 d = clamp(gl_Color.rgb * 4.0, 0.0, 1.0) * utilis_brightness;\n";

    private ShaderSources() {
    }

    /** True when the source is a Shadertoy-style shader (has mainImage, no main). */
    public static boolean isShadertoy(String src) {
        return src.contains("mainImage") && !HAS_MAIN.matcher(src).find();
    }

    /**
     * @param zoomSupport for native shaders, redirect {@code gl_FragCoord} to a zoomed copy via a macro. Some
     *                    compilers may reject redefining a gl_ name, so callers retry with {@code false}.
     */
    public static String buildFragment(String userSource, boolean zoomSupport) {
        String src = userSource.startsWith("﻿") ? userSource.substring(1) : userSource;
        src = src.replace("\r\n", "\n");

        String version = "#version 120\n";
        Matcher v = VERSION.matcher(src);
        if (v.find()) {
            version = v.group().trim() + "\n";
            src = v.replaceFirst("");
        }
        StringBuilder extensions = new StringBuilder();
        Matcher e = EXTENSION.matcher(src);
        while (e.find()) {
            extensions.append(e.group().trim()).append('\n');
        }
        src = EXTENSION.matcher(src).replaceAll("");

        StringBuilder out = new StringBuilder(version).append(extensions);
        if (isShadertoy(src)) {
            out.append("uniform float utilis_zoom;\n")
                    .append("uniform vec2 utilis_viewport;\n")
                    .append(MIRROR)
                    .append("uniform vec3 iResolution;\n")
                    .append("uniform float iTime;\n")
                    .append("uniform float iTimeDelta;\n")
                    .append("uniform int iFrame;\n")
                    .append("uniform vec4 iMouse;\n")
                    .append("uniform float utilis_brightness;\n")
                    .append("#line 1\n")
                    .append(src).append('\n')
                    .append("void main() {\n")
                    .append("    vec4 c = vec4(0.0, 0.0, 0.0, 1.0);\n")
                    .append("    vec2 mid = utilis_viewport * 0.5;\n")
                    .append("    mainImage(c, utilis_mirror(mid + (gl_FragCoord.xy - mid) / utilis_zoom, utilis_viewport));\n")
                    .append("    ").append(TINT)
                    .append("    gl_FragColor = vec4(c.rgb * d, gl_Color.a);\n")
                    .append("}\n");
        } else {
            out.append("uniform float utilis_brightness;\n");
            if (zoomSupport) {
                out.append("uniform float utilis_zoom;\n")
                        .append("uniform vec2 utilis_viewport;\n")
                        .append(MIRROR)
                        .append("vec4 utilis_fragCoord;\n")
                        .append("#define gl_FragCoord utilis_fragCoord\n");
            }
            out.append("#define main utilis_user_main\n")
                    .append("#line 1\n")
                    .append(src).append('\n')
                    .append("#undef main\n");
            if (zoomSupport) {
                out.append("#undef gl_FragCoord\n");
            }
            out.append("void main() {\n");
            if (zoomSupport) {
                out.append("    vec2 mid = utilis_viewport * 0.5;\n")
                        .append("    utilis_fragCoord = vec4(utilis_mirror(mid + (gl_FragCoord.xy - mid) / utilis_zoom, utilis_viewport), gl_FragCoord.zw);\n");
            }
            out.append("    utilis_user_main();\n")
                    .append("    ").append(TINT)
                    .append("    gl_FragColor = vec4(gl_FragColor.rgb * d, gl_Color.a);\n")
                    .append("}\n");
        }
        return out.toString();
    }
}
