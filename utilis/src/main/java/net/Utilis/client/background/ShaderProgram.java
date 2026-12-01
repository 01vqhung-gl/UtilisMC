package net.Utilis.client.background;

import net.Utilis.UtilisLog;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GLContext;

import java.util.HashMap;
import java.util.Map;

/** Minimal GLSL program wrapper (OpenGL 2.0 via LWJGL 2). */
final class ShaderProgram {

    static final class ShaderException extends Exception {
        ShaderException(String message) {
            super(message);
        }
    }

    private int id;
    private final Map<String, Integer> locations = new HashMap<String, Integer>();

    private ShaderProgram(int id) {
        this.id = id;
    }

    static ShaderProgram compile(String name, String vertex, String fragment) throws ShaderException {
        if (!GLContext.getCapabilities().OpenGL20) {
            throw new ShaderException("OpenGL 2.0 is not supported by this GPU/driver");
        }
        long t0 = System.nanoTime();
        int vs = compileStage(GL20.GL_VERTEX_SHADER, vertex, name + " (vertex)");
        int fs;
        try {
            fs = compileStage(GL20.GL_FRAGMENT_SHADER, fragment, name + " (fragment)");
        } catch (ShaderException e) {
            GL20.glDeleteShader(vs);
            throw e;
        }
        int program = GL20.glCreateProgram();
        GL20.glAttachShader(program, vs);
        GL20.glAttachShader(program, fs);
        GL20.glLinkProgram(program);
        boolean ok = GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) != GL11.GL_FALSE;
        String log = GL20.glGetProgramInfoLog(program, 8192);
        GL20.glDetachShader(program, vs);
        GL20.glDetachShader(program, fs);
        GL20.glDeleteShader(vs);
        GL20.glDeleteShader(fs);
        if (!ok) {
            GL20.glDeleteProgram(program);
            throw new ShaderException("Link error in " + name + ":\n" + log);
        }
        ShaderProgram sp = new ShaderProgram(program);
        sp.scanUniforms();
        UtilisLog.perf("Shader '" + name + "' compiled and linked", t0);
        return sp;
    }

    private static int compileStage(int type, String source, String label) throws ShaderException {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            String log = GL20.glGetShaderInfoLog(shader, 8192);
            GL20.glDeleteShader(shader);
            throw new ShaderException("Compile error in " + label + ":\n" + log);
        }
        return shader;
    }

    void use() {
        GL20.glUseProgram(id);
    }

    private int loc(String name) {
        Integer cached = locations.get(name);
        if (cached == null) {
            cached = GL20.glGetUniformLocation(id, name);
            locations.put(name, cached);
        }
        return cached;
    }

    /** GL type of each active uniform, so values can be written with the size the shader declared. */
    private final Map<String, Integer> types = new HashMap<String, Integer>();

    Map<String, Integer> uniformTypes() {
        return types;
    }

    static boolean isSupportedType(int t) {
        return t == 0x1406 || t == 0x8B50 || t == 0x8B51 || t == 0x8B52 || t == 0x1404 || t == 0x8B5E;
    }

    static String typeName(int t) {
        switch (t) {
            case 0x1406: return "float";
            case 0x8B50: return "vec2";
            case 0x8B51: return "vec3";
            case 0x8B52: return "vec4";
            case 0x1404: return "int";
            case 0x8B5E: return "sampler2D";
            default: return "type 0x" + Integer.toHexString(t);
        }
    }

    private void scanUniforms() {
        int count = GL20.glGetProgrami(id, GL20.GL_ACTIVE_UNIFORMS);
        for (int i = 0; i < count; i++) {
            String name = GL20.glGetActiveUniform(id, i, 256);
            int type = GL20.glGetActiveUniformType(id, i);
            int br = name.indexOf('[');
            types.put(br >= 0 ? name.substring(0, br) : name, type);
        }
    }

    /**
     * Sets a uniform from up to four values, using the type the shader declared: float, vec2/3/4,
     * int or sampler. Names the shader does not declare are ignored.
     */
    private void set(String n, float a, float b, float c, float d) {
        Integer type = types.get(n);
        int l = loc(n);
        if (type == null || l < 0) {
            return;
        }
        switch (type) {
            case 0x1406: GL20.glUniform1f(l, a); break;
            case 0x8B50: GL20.glUniform2f(l, a, b); break;
            case 0x8B51: GL20.glUniform3f(l, a, b, c); break;
            case 0x8B52: GL20.glUniform4f(l, a, b, c, d); break;
            case 0x1404: // int
            case 0x8B5E: // sampler2D
                GL20.glUniform1i(l, (int) a);
                break;
            default: break;
        }
    }

    void f1(String n, float a) { set(n, a, 0, 0, 0); }

    void f2(String n, float a, float b) { set(n, a, b, 0, 0); }

    void f3(String n, float a, float b, float c) { set(n, a, b, c, 0); }

    void f4(String n, float a, float b, float c, float d) { set(n, a, b, c, d); }

    void i1(String n, int a) { set(n, a, 0, 0, 0); }

    void dispose() {
        if (id != 0) {
            GL20.glDeleteProgram(id);
            id = 0;
        }
    }
}
