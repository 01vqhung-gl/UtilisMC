#!/usr/bin/env python3
"""Builds src/main/resources/assets/utilis/font/unifont.bin.gz from GNU Unifont (unifont.otf, BMP).

Format (gzip): "UFN1", int32 count, then per glyph (ascending code point):
  uint16 codepoint, uint8 wide (0 = 8 px wide, 16 bytes; 1 = 16 px wide, 32 bytes), rows (1 or 2 bytes per row, 16 rows, MSB = left pixel).
Usage: make_unifont.py /path/to/unifont.otf out.bin.gz
"""
import gzip, struct, sys
from fontTools.ttLib import TTFont
from PIL import Image, ImageDraw, ImageFont

src, out = sys.argv[1], sys.argv[2]
cmap = TTFont(src).getBestCmap()
font = ImageFont.truetype(src, 16)
glyphs = []
for cp in sorted(cmap):
    if cp < 0x20 or 0x7F <= cp <= 0x9F or 0xD800 <= cp <= 0xF8FF or cp > 0xFFFF:
        continue
    ch = chr(cp)
    w = int(round(font.getlength(ch)))
    if w not in (8, 16):
        continue  # zero-width combining marks etc.
    im = Image.new('1', (16, 16), 0)
    d = ImageDraw.Draw(im)
    d.fontmode = '1'
    d.text((0, 14), ch, font=font, fill=1, anchor='ls')
    px = im.load()
    rows = []
    for y in range(16):
        bits = 0
        for x in range(16):
            bits = (bits << 1) | (1 if px[x, y] else 0)
        rows.append(bits)
    if w == 8:
        if any(r & 0x00FF for r in rows):
            w = 16  # drawn outside its advance: treat as wide
        else:
            rows = [r >> 8 for r in rows]
    if not any(rows) and cp != 0x20:
        continue
    glyphs.append((cp, w, rows))

buf = bytearray(b'UFN1' + struct.pack('>i', len(glyphs)))
for cp, w, rows in glyphs:
    buf += struct.pack('>HB', cp, 1 if w == 16 else 0)
    for r in rows:
        buf += struct.pack('>H', r) if w == 16 else struct.pack('>B', r)
with gzip.GzipFile(out, 'wb', 9, mtime=0) as f:
    f.write(bytes(buf))
print(len(glyphs), 'glyphs,', len(buf), 'bytes raw')
