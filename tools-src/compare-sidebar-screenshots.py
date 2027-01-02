#!/usr/bin/env python3
"""Compare a desktop and an Android screenshot of the same sidebar panel.

    python tools-src/compare-sidebar-screenshots.py desktop.png android.png
        [--crop-desktop X,Y,W,H] [--crop-android X,Y,W,H] [--tolerance 24] [--cell 8]
        [--max-cells 2.0] [--diff build/sidebar-diff.png]

Crop both to the sidebar (the 242-pixel column on the desktop, the same column on the device):
the Android one is scaled to the desktop one's size with an area average, since the device draws
the same layout at its own pixel density. The two are then compared in square cells of --cell
pixels by their mean colour, which a glyph's different antialiasing barely moves and a missing
border, a wrong background or a shifted row does.

A cell differs when any channel is further apart than --tolerance (0-255). The run passes when at
most --max-cells percent of the cells differ. --diff writes the desktop picture with the differing
cells in red.

Differences that are accepted, and why, are in ACCEPTED below; they are printed with every result.
Only the Python standard library is used: 8-bit, non-interlaced PNG files of any colour type.

Exit status: 0 when the pictures match, 1 when they differ, 2 when they cannot be compared.
"""
import argparse
import struct
import sys
import zlib

ACCEPTED = (
    "fonts: Android hints and antialiases glyphs with its own rasterizer, so text edges differ",
    "slider thumbs and spinner arrows: wider than on the desktop, for touch",
    "combo box lists: opened as an Android picker, so an open list never matches",
)

CHANNELS = {0: 1, 2: 3, 3: 1, 4: 2, 6: 4}


class BadPicture(Exception):
    pass


def unfilter(kind, line, above, step):
    """Undo one scanline's PNG filter in place."""
    if kind == 1:
        for i in range(step, len(line)):
            line[i] = (line[i] + line[i - step]) & 255
    elif kind == 2:
        for i, up in enumerate(above):
            line[i] = (line[i] + up) & 255
    elif kind == 3:
        for i, up in enumerate(above):
            left = line[i - step] if i >= step else 0
            line[i] = (line[i] + (left + up) // 2) & 255
    elif kind == 4:
        for i, up in enumerate(above):
            left = line[i - step] if i >= step else 0
            corner = above[i - step] if i >= step else 0
            a, b, c = abs(up - corner), abs(left - corner), abs(left + up - 2 * corner)
            line[i] = (line[i] + (left if a <= b and a <= c else up if b <= c else corner)) & 255
    elif kind != 0:
        raise BadPicture(f"unknown PNG filter {kind}")


def read_png(path):
    """The picture as (width, height, rows), a row being a list of (r, g, b) over black."""
    with open(path, "rb") as f:
        data = f.read()
    if data[:8] != b"\x89PNG\r\n\x1a\n":
        raise BadPicture(f"{path} is not a PNG file")
    at, packed, palette, alpha, header = 8, [], None, b"", None
    while at + 8 <= len(data):
        size, kind = struct.unpack(">I4s", data[at:at + 8])
        body = data[at + 8:at + 8 + size]
        at += size + 12
        if kind == b"IHDR":
            header = struct.unpack(">IIBBBBB", body)
        elif kind == b"PLTE":
            palette = [tuple(body[i:i + 3]) for i in range(0, len(body), 3)]
        elif kind == b"tRNS":
            alpha = body
        elif kind == b"IDAT":
            packed.append(body)
        elif kind == b"IEND":
            break
    if header is None:
        raise BadPicture(f"{path} has no PNG header")
    width, height, depth, colour, _, _, interlace = header
    if depth != 8 or interlace or colour not in CHANNELS:
        raise BadPicture(f"{path}: only 8-bit, non-interlaced PNG files are read")
    step = CHANNELS[colour]
    raw, stride = zlib.decompress(b"".join(packed)), width * step
    if len(raw) < (stride + 1) * height:
        raise BadPicture(f"{path} is cut short")
    rows, above = [], bytes(stride)
    for y in range(height):
        start = y * (stride + 1)
        line = bytearray(raw[start + 1:start + 1 + stride])
        unfilter(raw[start], line, above, step)
        above = line
        if colour == 2:
            row = list(zip(line[0::3], line[1::3], line[2::3]))
        elif colour == 6:
            row = [(r * a // 255, g * a // 255, b * a // 255)
                   for r, g, b, a in zip(line[0::4], line[1::4], line[2::4], line[3::4])]
        elif colour == 3:
            over = [tuple(c * (alpha[i] if i < len(alpha) else 255) // 255 for c in rgb)
                    for i, rgb in enumerate(palette or [])]
            row = [over[i] for i in line]
        elif colour == 4:
            row = [(v * a // 255,) * 3 for v, a in zip(line[0::2], line[1::2])]
        else:
            row = [(v, v, v) for v in line]
        rows.append(row)
    return width, height, rows


def write_png(path, rows):
    raw = b"".join(b"\0" + bytes(c for rgb in row for c in rgb) for row in rows)
    def chunk(kind, body):
        return struct.pack(">I", len(body)) + kind + body + struct.pack(">I", zlib.crc32(kind + body))
    with open(path, "wb") as f:
        f.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", len(rows[0]), len(rows), 8, 2, 0, 0, 0))
                + chunk(b"IDAT", zlib.compress(raw)) + chunk(b"IEND", b""))


def crop(picture, area, name):
    width, height, rows = picture
    if area is None:
        return picture
    x, y, w, h = area
    if x < 0 or y < 0 or w <= 0 or h <= 0 or x + w > width or y + h > height:
        raise BadPicture(f"the {name} crop {x},{y},{w},{h} is outside the {width}x{height} picture")
    return w, h, [row[x:x + w] for row in rows[y:y + h]]


def cell_means(picture, columns, lines):
    """The mean colour of each of columns x lines equal parts of the picture."""
    width, height, rows = picture
    means = []
    for cy in range(lines):
        y0 = cy * height // lines
        part = rows[y0:max(y0 + 1, (cy + 1) * height // lines)]
        line = []
        for cx in range(columns):
            x0 = cx * width // columns
            pixels = [p for row in part for p in row[x0:max(x0 + 1, (cx + 1) * width // columns)]]
            line.append(tuple(sum(c) / len(pixels) for c in zip(*pixels)))
        means.append(line)
    return means


def area(text):
    try:
        x, y, w, h = (int(v) for v in text.split(","))
    except ValueError:
        raise argparse.ArgumentTypeError("expected X,Y,W,H")
    return x, y, w, h


def main():
    parser = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    parser.add_argument("desktop")
    parser.add_argument("android")
    parser.add_argument("--crop-desktop", type=area, metavar="X,Y,W,H")
    parser.add_argument("--crop-android", type=area, metavar="X,Y,W,H")
    parser.add_argument("--tolerance", type=float, default=24, help="largest channel difference of a matching cell")
    parser.add_argument("--cell", type=int, default=8, help="cell size in desktop pixels")
    parser.add_argument("--max-cells", type=float, default=2.0, help="percentage of cells that may differ")
    parser.add_argument("--diff", help="write the desktop picture with the differing cells marked")
    args = parser.parse_args()
    if args.cell < 1:
        parser.error("--cell must be at least 1")
    try:
        desktop = crop(read_png(args.desktop), args.crop_desktop, "desktop")
        android = crop(read_png(args.android), args.crop_android, "android")
    except (BadPicture, OSError, zlib.error) as e:
        print(f"cannot compare: {e}")
        return 2
    width, height = desktop[:2]
    scale_x, scale_y = android[0] / width, android[1] / height
    print(f"desktop {width}x{height}, android {android[0]}x{android[1]} (scale {scale_x:.2f} x {scale_y:.2f})")
    if abs(scale_x / scale_y - 1) > 0.05:
        print("cannot compare: the two pictures have different proportions; crop both to the same part of the sidebar")
        return 2
    columns, lines = max(1, width // args.cell), max(1, height // args.cell)
    ours, theirs = cell_means(desktop, columns, lines), cell_means(android, columns, lines)
    different = [(cx, cy, max(abs(a - b) for a, b in zip(ours[cy][cx], theirs[cy][cx])))
                 for cy in range(lines) for cx in range(columns)]
    different = [d for d in different if d[2] > args.tolerance]
    share = 100 * len(different) / (columns * lines)
    print(f"{len(different)} of {columns * lines} cells differ by more than {args.tolerance:g} ({share:.2f}%, allowed {args.max_cells:g}%)")
    for cx, cy, by in sorted(different, key=lambda d: -d[2])[:10]:
        print(f"  at {cx * width // columns},{cy * height // lines}: {by:.0f}")
    print("accepted differences:")
    for line in ACCEPTED:
        print(f"  {line}")
    if args.diff:
        rows = [list(row) for row in desktop[2]]
        for cx, cy, _ in different:
            for y in range(cy * height // lines, (cy + 1) * height // lines):
                for x in range(cx * width // columns, (cx + 1) * width // columns):
                    r, g, b = rows[y][x]
                    rows[y][x] = (128 + r // 2, g // 2, b // 2)
        write_png(args.diff, rows)
        print(f"marked picture: {args.diff}")
    passed = share <= args.max_cells
    print("MATCH" if passed else "DIFFERENT")
    return 0 if passed else 1


if __name__ == "__main__":
    sys.exit(main())
