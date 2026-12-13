package net.Utilis.client.font;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.Utilis.Reference;
import net.Utilis.UtilisLog;
import net.Utilis.client.UtilisConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Utilis' font system, modelled on modern Minecraft's. Every font is a folder {@code utilis/Font/<name>/} holding a
 * {@code default.json} (an ordered list of providers) and the PNG sheets it names; the config picks the folder. The
 * first provider that has a character draws it:
 * <ul>
 * <li>{@code space}: advances for characters without a picture;</li>
 * <li>{@code bitmap}: a PNG sheet, {@code chars} gives the character of each cell, {@code height} and {@code ascent}
 * place the glyphs (width = last used pixel column, advance = width + 1);</li>
 * <li>{@code unihex}: the bundled GNU Unifont bitmaps drawn at half size (thin strokes), with optional
 * {@code size_overrides} that fix the columns of whole blocks such as CJK.</li>
 * </ul>
 * With Force Unicode Font on, every character is taken from Unifont first. Called from {@code MixinFontRenderer}
 * for the main game font only.
 */
public final class FontSystem {

    /** Returned by {@link #width} and {@link #render} when the character is left to vanilla. */
    public static final int NOT_HANDLED = -1;

    /**
     * The characters above U+007F that the vanilla 1.12.2 ASCII sheet has. Only used to tell whether vanilla shifts
     * the shadow of a character (it moves characters that are not in its sheet by half a pixel).
     */
    private static final String VANILLA_SHEET = "ÀÁÂÈÊËÍÓÔÕÚßãõ"
            + "ğİıŒœŞşŴŵžȇ"
            + "ÇüéâäàåçêëèïîìÄÅ"
            + "ÉæÆôöòûùÿÖÜø£Ø×ƒ"
            + "áíóúñÑªº¿®¬½¼¡«»"
            + "░▒▓│┤╡╢╖╕╣║╗╝╜╛┐"
            + "└┴┬├─┼╞╟╚╔╩╦╠═╬╧"
            + "╨╤╥╙╘╒╓╫╪┘┌█▄▌▐▀"
            + "αβΓπΣσμτΦΘΩδ∞∅∈∩"
            + "≡±≥≤⌠⌡÷≈°∙·√ⁿ²■";

    /** Name of the setting value that means the unchanged 1.12.2 font. */
    public static final String VANILLA = "vanilla";

    private static Loaded loaded;
    private static String loadedSet = "";
    private static boolean failed;
    private static final GlyphPage[] PAGES = new GlyphPage[256];

    private FontSystem() {
    }

    // ---- loading ----

    /** Loads the providers on a background thread so the first frame with text does not stall. */
    public static void preload() {
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                loaded();
            }
        }, "Utilis-font-loader");
        t.setDaemon(true);
        t.start();
    }

    /** True when a font folder is selected (anything but "vanilla"). */
    public static boolean enabled() {
        String set = UtilisConfig.INSTANCE.fontSet;
        return set != null && !set.isEmpty() && !VANILLA.equalsIgnoreCase(set);
    }

    private static synchronized Loaded loaded() {
        String set = UtilisConfig.INSTANCE.fontSet;
        if (!set.equals(loadedSet)) {
            loaded = null; // another font was chosen: read it
            failed = false;
            loadedSet = set;
        }
        if (loaded == null && !failed) {
            long t0 = System.nanoTime();
            try {
                loaded = load(set);
                UtilisLog.perf("Font '" + set + "' loaded", t0);
            } catch (Exception e) {
                failed = true;
                UtilisLog.error("The font '{}' could not be loaded; using the vanilla font", set, e);
            }
        }
        return loaded;
    }

    /** Forgets the loaded font so the folder is read again (the sheets are re-read from disk). */
    public static synchronized void reload() {
        loaded = null;
        loadedSet = "";
        failed = false;
    }

    private static File root() {
        return new File(Minecraft.getMinecraft().mcDataDir, Reference.MOD_ID);
    }

    /** {@code <.minecraft>/utilis/Font}: one sub-folder per font. */
    public static File fontsDir() {
        return new File(root(), "Font");
    }

    private static File fontDir(String set) {
        return new File(fontsDir(), set);
    }

    /** Names of the fonts that can be selected: the sub-folders of utilis/Font that have a default.json. */
    public static List<String> listFonts() {
        List<String> names = new ArrayList<String>();
        File[] dirs = fontsDir().listFiles();
        if (dirs != null) {
            for (File d : dirs) {
                if (d.isDirectory() && new File(d, "default.json").isFile()) {
                    names.add(d.getName());
                }
            }
        }
        Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    private static Loaded load(String set) throws IOException {
        File definition = new File(fontDir(set), "default.json");
        JsonObject root;
        try (Reader r = new InputStreamReader(new FileInputStream(definition), "UTF-8")) {
            root = new JsonParser().parse(r).getAsJsonObject();
        } catch (IOException e) {
            throw new IOException("cannot read " + definition + " (" + e.getMessage() + ")", e);
        } catch (RuntimeException e) {
            throw new IOException(definition + " is not a valid font definition", e);
        }
        UtilisLog.info("Font providers read from {}", definition);
        Loaded l = new Loaded();
        for (JsonElement e : root.getAsJsonArray("providers")) {
            JsonObject p = e.getAsJsonObject();
            String type = p.get("type").getAsString();
            try {
                if ("space".equals(type)) {
                    loadSpace(l, p);
                } else if ("bitmap".equals(type)) {
                    loadBitmap(l, p, set);
                } else if ("unihex".equals(type)) {
                    loadUnihex(l, p);
                } else {
                    UtilisLog.warn("Unknown font provider type '{}' ignored", type);
                }
            } catch (Exception ex) {
                UtilisLog.error("Font provider '{}' skipped", type, ex);
            }
        }
        return l;
    }

    private static void loadSpace(Loaded l, JsonObject p) {
        for (Map.Entry<String, JsonElement> a : p.getAsJsonObject("advances").entrySet()) {
            int cp = a.getKey().codePointAt(0);
            if (cp <= 0xFFFF && l.table[cp] == null) {
                l.table[cp] = new Glyph(null, 0, 0, 0, 0, 0, 0, 0, Math.round(a.getValue().getAsFloat()));
            }
        }
    }

    private static void loadBitmap(Loaded l, JsonObject p, String set) throws IOException {
        String name = fileName(p.get("file").getAsString());
        BufferedImage img = readImage(set, name);
        float height = p.has("height") ? p.get("height").getAsFloat() : 8.0f;
        float ascent = p.get("ascent").getAsFloat();
        JsonArray rows = p.getAsJsonArray("chars");
        int[][] cps = new int[rows.size()][];
        int cols = 0;
        for (int r = 0; r < cps.length; r++) {
            cps[r] = rows.get(r).getAsString().codePoints().toArray();
            cols = Math.max(cols, cps[r].length);
        }
        int w = img.getWidth();
        int h = img.getHeight();
        int cellW = w / cols;
        int cellH = h / cps.length;
        float scale = height / cellH;
        int[] argb = img.getRGB(0, 0, w, h, null, 0, w);
        Sheet sheet = new Sheet(argb, w, h);
        for (int r = 0; r < cps.length; r++) {
            for (int k = 0; k < cps[r].length; k++) {
                int cp = cps[r][k];
                if (cp == 0 || cp > 0xFFFF || l.table[cp] != null) {
                    continue;
                }
                int actual = 0;
                for (int x = cellW - 1; x >= 0 && actual == 0; x--) {
                    for (int y = 0; y < cellH; y++) {
                        if ((argb[(r * cellH + y) * w + k * cellW + x] >>> 24) != 0) {
                            actual = x + 1;
                            break;
                        }
                    }
                }
                // Inset by a hundredth of a texel: with the glyph quad at a fractional screen position (scrolling credits,
                // GUI scale) sampling exactly on a cell edge picked up pixels of the neighbouring cell (flickering lines).
                float u0 = ((float) (k * cellW) + EDGE) / w;
                float u1 = ((float) (k * cellW + actual) - EDGE) / w;
                float v0 = ((float) (r * cellH) + EDGE) / h;
                float v1 = ((float) ((r + 1) * cellH) - EDGE) / h;
                l.table[cp] = new Glyph(sheet, u0, v0, u1, v1, actual * scale, height, 7.0f - ascent,
                        (int) (0.5f + actual * scale) + 1);
            }
        }
    }

    private static void loadUnihex(Loaded l, JsonObject p) throws IOException {
        if (l.unifont != null) {
            return;
        }
        UnifontData d = UnifontData.load();
        if (p.has("size_overrides")) {
            for (JsonElement e : p.getAsJsonArray("size_overrides")) {
                JsonObject o = e.getAsJsonObject();
                d.addOverride(o.get("from").getAsString().codePointAt(0), o.get("to").getAsString().codePointAt(0),
                        o.get("left").getAsInt(), o.get("right").getAsInt());
            }
        }
        l.unifont = d;
    }

    /** "minecraft:font/ascii.png", "utilis:font/ascii.png" and "ascii.png" all mean the file ascii.png. */
    private static String fileName(String file) {
        return file.substring(Math.max(file.lastIndexOf('/'), file.lastIndexOf(':')) + 1);
    }

    /** Sheets are read from the font's own folder; the jar carries none. */
    private static BufferedImage readImage(String set, String name) throws IOException {
        File f = new File(fontDir(set), name);
        if (!f.isFile()) {
            throw new IOException("missing font sheet " + f);
        }
        BufferedImage img = ImageIO.read(f);
        if (img == null) {
            throw new IOException("unreadable font sheet " + f);
        }
        return img;
    }

    // ---- hooks ----

    /** True when this font renderer is the one that draws the normal game text. */
    public static boolean isMainFont(ResourceLocation sheet) {
        if (sheet == null || !"textures/font/ascii.png".equals(sheet.getResourcePath())) {
            return false;
        }
        // Forge's loading screen draws its text with a second FontRenderer on its own thread and its own GL context;
        // only the game's render thread may use the font system (textures are uploaded lazily).
        return Minecraft.getMinecraft().isCallingFromMinecraftThread();
    }

    /**
     * The Unicode flag the main font should get. Vanilla passes {@code localeIsUnicode || forceUnicodeFont}; with the
     * extended font only the Force Unicode Font option counts, so languages such as Vietnamese keep thick glyphs.
     */
    public static boolean effectiveUnicode(boolean vanillaFlag) {
        if (!enabled()) {
            return vanillaFlag;
        }
        Minecraft mc = Minecraft.getMinecraft();
        return mc.gameSettings != null && mc.gameSettings.forceUnicodeFont;
    }

    /** Re-applies the Unicode flag after the font style changed, so the change shows without a language reload. */
    public static void refreshFlag() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.fontRenderer != null && mc.gameSettings != null) {
            mc.fontRenderer.setUnicodeFlag(mc.getLanguageManager().isCurrentLocaleUnicode()
                    || mc.gameSettings.forceUnicodeFont);
        }
    }

    /** Vanilla draws the shadow of a character that is not in its own sheet half a pixel closer; undo that. */
    public static boolean shadowNeedsShift(char c) {
        return c >= 0x80 && VANILLA_SHEET.indexOf(c) < 0;
    }

    private static boolean skipped(char c) {
        return c < ' ' || c == ' ' || c == ' ' || c == '§';
    }

    /** Where {@code c} comes from: a provider glyph, a Unifont glyph, or nothing. */
    private static Glyph providerGlyph(Loaded l, char c) {
        return l.table[c];
    }

    /** Advance of {@code c} in GUI pixels, or {@link #NOT_HANDLED}. */
    public static int width(char c, boolean forceUnicode) {
        if (!enabled() || skipped(c)) {
            return NOT_HANDLED;
        }
        Loaded l = loaded();
        if (l == null) {
            return NOT_HANDLED;
        }
        if (!forceUnicode) {
            Glyph g = providerGlyph(l, c);
            if (g != null) {
                return g.advance;
            }
        }
        if (l.unifont != null && l.unifont.has(c)) {
            return thinAdvance(l.unifont, c);
        }
        Glyph g = providerGlyph(l, c);
        return g != null ? g.advance : NOT_HANDLED;
    }

    private static int thinAdvance(UnifontData d, char c) {
        int cols = d.usedColumns(c);
        return cols == 0 ? d.cellWidth(c) / 2 : (cols + 1) / 2 + 1;
    }

    /**
     * Draws {@code c} with the top left corner of its line cell at (x, y) and returns its advance, or
     * {@link #NOT_HANDLED}. The current GL colour is used, as for every vanilla glyph.
     */
    public static float render(char c, boolean italic, boolean forceUnicode, float x, float y) {
        int advance = width(c, forceUnicode);
        if (advance == NOT_HANDLED) {
            return NOT_HANDLED;
        }
        Loaded l = loaded;
        Glyph g = forceUnicode ? null : providerGlyph(l, c);
        if (g == null && l.unifont != null && l.unifont.has(c)) {
            drawThin(l.unifont, c, italic, x, y);
            return advance;
        }
        if (g == null) {
            g = providerGlyph(l, c);
        }
        if (g != null && g.sheet != null && g.width > 0) {
            g.sheet.bind();
            float top = y + g.top;
            float skew = italic ? g.height / 8.0f : 0.0f;
            quad(g.u0, g.v0, g.u1, g.v1, x, top, g.width, g.height, skew);
        }
        return advance;
    }

    private static void drawThin(UnifontData d, char c, boolean italic, float x, float y) {
        int first = d.firstColumn(c);
        if (first < 0) {
            return; // blank glyph: just a space
        }
        GlyphPage page = PAGES[c >> 8];
        if (page == null) {
            page = new GlyphPage(d, c >> 8);
            PAGES[c >> 8] = page;
        }
        GlStateManager.bindTexture(page.id);
        int cols = d.usedColumns(c);
        int cellX = (c & 15) * 16 + first;
        int cellY = (c >> 4 & 15) * 16;
        quad((cellX + EDGE) / 256.0f, (cellY + EDGE) / 256.0f, (cellX + cols - EDGE) / 256.0f,
                (cellY + 16 - EDGE) / 256.0f, x, y, cols / 2.0f, 8.0f,
                italic ? 1.0f : 0.0f);
    }

    /** Texel fraction by which glyph texture coordinates are kept away from the edge of their cell. */
    private static final float EDGE = 0.02f;

    private static void quad(float u0, float v0, float u1, float v1, float x, float y, float w, float h, float skew) {
        GlStateManager.glBegin(GL11.GL_TRIANGLE_STRIP);
        GlStateManager.glTexCoord2f(u0, v0);
        GlStateManager.glVertex3f(x + skew, y, 0.0f);
        GlStateManager.glTexCoord2f(u0, v1);
        GlStateManager.glVertex3f(x - skew, y + h, 0.0f);
        GlStateManager.glTexCoord2f(u1, v0);
        GlStateManager.glVertex3f(x + w + skew, y, 0.0f);
        GlStateManager.glTexCoord2f(u1, v1);
        GlStateManager.glVertex3f(x + w - skew, y + h, 0.0f);
        GlStateManager.glEnd();
    }

    // ---- data ----

    private static final class Loaded {
        final Glyph[] table = new Glyph[65536];
        UnifontData unifont;
    }

    private static final class Glyph {
        final Sheet sheet;
        final float u0, v0, u1, v1, width, height, top;
        final int advance;

        Glyph(Sheet sheet, float u0, float v0, float u1, float v1, float width, float height, float top, int advance) {
            this.sheet = sheet;
            this.u0 = u0;
            this.v0 = v0;
            this.u1 = u1;
            this.v1 = v1;
            this.width = width;
            this.height = height;
            this.top = top;
            this.advance = advance;
        }
    }

    /** A PNG sheet; uploaded to the GPU the first time one of its glyphs is drawn (render thread). */
    private static final class Sheet {
        private int[] argb;
        private final int w, h;
        private int texture = -1;

        Sheet(int[] argb, int w, int h) {
            this.argb = argb;
            this.w = w;
            this.h = h;
        }

        void bind() {
            if (texture < 0) {
                IntBuffer buf = BufferUtils.createIntBuffer(w * h);
                buf.put(argb);
                buf.flip();
                argb = null;
                texture = TextureUtil.glGenTextures();
                GlStateManager.bindTexture(texture);
                GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
                GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, w, h, 0, GL12.GL_BGRA,
                        GL12.GL_UNSIGNED_INT_8_8_8_8_REV, buf);
                setupFilter();
            } else {
                GlStateManager.bindTexture(texture);
            }
        }
    }

    private static void setupFilter() {
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
    }

    /** One 256 x 256 texture holding the 256 Unifont glyphs of a code point page (16 x 16 cells of 16 px), white with alpha. */
    private static final class GlyphPage {
        final int id;

        GlyphPage(UnifontData d, int page) {
            int[] px = new int[256 * 256];
            java.util.Arrays.fill(px, 0x00FFFFFF);
            for (int i = 0; i < 256; i++) {
                int cp = page << 8 | i;
                if (!d.has(cp)) {
                    continue;
                }
                int ox = (i & 15) * 16;
                int oy = (i >> 4) * 16;
                for (int y = 0; y < 16; y++) {
                    int bits = d.row(cp, y);
                    for (int x = 0; x < 16; x++) {
                        if ((bits & 0x8000 >> x) != 0) {
                            px[(oy + y) * 256 + ox + x] = 0xFFFFFFFF;
                        }
                    }
                }
            }
            IntBuffer buf = BufferUtils.createIntBuffer(px.length);
            buf.put(px);
            buf.flip();
            id = TextureUtil.glGenTextures();
            GlStateManager.bindTexture(id);
            GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, 256, 256, 0, GL12.GL_BGRA,
                    GL12.GL_UNSIGNED_INT_8_8_8_8_REV, buf);
            setupFilter();
        }
    }
}
