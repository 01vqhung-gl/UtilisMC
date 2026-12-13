package net.Utilis.client.font;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.zip.GZIPInputStream;

/**
 * The glyph bitmaps of GNU Unifont (basic multilingual plane), 16 rows of 8 or 16 pixels per glyph.
 * Built by tools/make_unifont.py; see assets/utilis/font/UNIFONT-LICENSE.txt.
 */
final class UnifontData {

    private static final String RESOURCE = "/assets/utilis/font/unifont.bin.gz";

    /** Per code point: 0 = no glyph, otherwise offset into {@link #rows} + 1. */
    private final int[] offset = new int[65536];
    /** Per code point: pixel width of the glyph cell (8 or 16), 0 = no glyph. */
    private final byte[] cell = new byte[65536];
    /** Per code point: first used column | last used column << 8 | 1 << 16 once computed. */
    private final int[] span = new int[65536];
    /** 16 rows per glyph, each row as 16 bits with the leftmost pixel in the highest bit. */
    private final char[] rows;
    /** Fixed column ranges for some blocks (CJK, Hangul...): {from, to, left, right}. */
    private final java.util.List<int[]> overrides = new java.util.ArrayList<int[]>();

    private UnifontData(char[] rows) {
        this.rows = rows;
    }

    static UnifontData load() throws IOException {
        InputStream raw = UnifontData.class.getResourceAsStream(RESOURCE);
        if (raw == null) {
            throw new IOException("missing resource " + RESOURCE);
        }
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(raw), 1 << 16))) {
            byte[] magic = new byte[4];
            in.readFully(magic);
            if (magic[0] != 'U' || magic[1] != 'F' || magic[2] != 'N' || magic[3] != '1') {
                throw new IOException("bad unifont data header");
            }
            int count = in.readInt();
            char[] rows = new char[count * 16];
            UnifontData d = new UnifontData(rows);
            for (int g = 0; g < count; g++) {
                int cp = in.readUnsignedShort();
                boolean wide = in.readUnsignedByte() != 0;
                int base = g * 16;
                for (int y = 0; y < 16; y++) {
                    int bits = wide ? in.readUnsignedShort() : in.readUnsignedByte() << 8;
                    rows[base + y] = (char) bits;
                }
                d.offset[cp] = base + 1;
                d.cell[cp] = (byte) (wide ? 16 : 8);
            }
            return d;
        }
    }

    void addOverride(int from, int to, int left, int right) {
        overrides.add(new int[] {from, to, left, right});
    }

    boolean has(int cp) {
        return cp >= 0 && cp < 65536 && cell[cp] != 0;
    }

    /** Pixel width of the glyph cell: 8 or 16. */
    int cellWidth(int cp) {
        return cell[cp];
    }

    /** Row {@code y} (0-15) of the glyph; bit 15 is the leftmost pixel. */
    int row(int cp, int y) {
        return rows[offset[cp] - 1 + y];
    }

    /** First used pixel column, or -1 for a blank glyph. */
    int firstColumn(int cp) {
        return (span(cp) & 0xFF) == 0xFF ? -1 : span(cp) & 0xFF;
    }

    /** Number of pixel columns from the first to the last used one (0 for a blank glyph). */
    int usedColumns(int cp) {
        int s = span(cp);
        int first = s & 0xFF;
        return first == 0xFF ? 0 : ((s >>> 8) & 0xFF) - first + 1;
    }

    private int span(int cp) {
        int s = span[cp];
        if (s != 0) {
            return s;
        }
        for (int[] o : overrides) {
            if (cp >= o[0] && cp <= o[1]) {
                int right = Math.min(o[3], cell[cp] - 1);
                s = o[2] | right << 8 | 1 << 16;
                span[cp] = s;
                return s;
            }
        }
        int mask = 0;
        int base = offset[cp] - 1;
        for (int y = 0; y < 16; y++) {
            mask |= rows[base + y];
        }
        int first = 0xFF;
        int last = 0;
        if (mask != 0) {
            first = Integer.numberOfLeadingZeros(mask) - 16;
            last = 15 - Integer.numberOfTrailingZeros(mask);
        }
        s = first | last << 8 | 1 << 16;
        span[cp] = s;
        return s;
    }
}
