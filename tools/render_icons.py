#!/usr/bin/env python3
"""Renders Option 1 (Red Bubble + Black Wings on White) launcher icons and GitHub logo."""

import os
import struct
import zlib


def sample_cubic(p0, p1, p2, p3, steps=24):
    pts = []
    for i in range(steps + 1):
        t = i / steps
        mt = 1.0 - t
        x = mt**3 * p0[0] + 3 * mt**2 * t * p1[0] + 3 * mt * t**2 * p2[0] + t**3 * p3[0]
        y = mt**3 * p0[1] + 3 * mt**2 * t * p1[1] + 3 * mt * t**2 * p2[1] + t**3 * p3[1]
        pts.append((x, y))
    return pts


def build_bubble_poly():
    return [
        sample_cubic((46.0, 31.0), (31.0, 31.0), (22.0, 41.0), (22.0, 54.0))
        + sample_cubic((22.0, 54.0), (22.0, 59.0), (23.8, 63.5), (26.5, 67.0))
        + sample_cubic((26.5, 67.0), (24.5, 71.5), (21.5, 74.5), (22.0, 75.5))
        + sample_cubic((22.0, 75.5), (22.8, 76.5), (28.5, 75.0), (33.0, 72.5))
        + sample_cubic((33.0, 72.5), (37.0, 75.5), (41.5, 77.0), (46.0, 77.0))
        + [(54.5, 54.0), (46.0, 31.0)]
    ]


def build_wings_polys():
    upper_wing = (
        sample_cubic((48.5, 31.3), (59.5, 32.5), (74.5, 42.0), (86.0, 52.3))
        + sample_cubic((86.0, 52.3), (86.8, 53.0), (86.4, 53.3), (84.8, 53.3))
        + [(56.8, 52.8), (48.5, 31.3)]
    )
    lower_wing = (
        sample_cubic((48.5, 76.7), (59.5, 75.5), (74.5, 66.0), (86.0, 55.7))
        + sample_cubic((86.0, 55.7), (86.8, 55.0), (86.4, 54.7), (84.8, 54.7))
        + [(56.8, 55.2), (48.5, 76.7)]
    )
    return [upper_wing, lower_wing]


def scanline_mask(size, polys):
    scale = 2
    sw = size * scale
    grid = [0] * (size * size)
    for sy in range(sw):
        y = (sy + 0.5) / sw * 108.0
        xs = []
        for poly in polys:
            n = len(poly)
            j = n - 1
            for i in range(n):
                xi, yi = poly[i]
                xj, yj = poly[j]
                if (yi > y) != (yj > y):
                    xs.append((xj - xi) * (y - yi) / (yj - yi) + xi)
                j = i
        xs.sort()
        py = sy // scale
        for k in range(0, len(xs) - 1, 2):
            sx0 = max(0, int(xs[k] / 108.0 * sw))
            sx1 = min(sw - 1, int(xs[k + 1] / 108.0 * sw))
            for sx in range(sx0, sx1 + 1):
                grid[py * size + (sx // scale)] += 1
    return [c / 4.0 for c in grid]


def render_png(size, out_path, rounded_mask=False, border=False):
    m_bubble = scanline_mask(size, build_bubble_poly())
    m_wings = scanline_mask(size, build_wings_polys())

    red = (238, 60, 38)
    black = (17, 19, 24)
    white = (255, 255, 255)
    edge = (226, 229, 234)

    rows = []
    radius = size * 0.22
    border_w = max(2.0, size * 0.012)
    for py in range(size):
        row = bytearray([0])
        for px in range(size):
            alpha = 255
            bg = white
            if rounded_mask:
                dx = max(0.0, max(radius - px, px - (size - 1 - radius)))
                dy = max(0.0, max(radius - py, py - (size - 1 - radius)))
                dist = (dx * dx + dy * dy) ** 0.5
                if dist > radius + 0.5:
                    row.extend([0, 0, 0, 0])
                    continue
                if dist > radius - 0.5:
                    alpha = int(255 * (radius + 0.5 - dist))
                if border and dist > radius - border_w:
                    bg = edge

            cb = m_bubble[py * size + px]
            cw = m_wings[py * size + px]
            r = int(bg[0] * (1 - cb - cw) + red[0] * cb + black[0] * cw)
            g = int(bg[1] * (1 - cb - cw) + red[1] * cb + black[1] * cw)
            b = int(bg[2] * (1 - cb - cw) + red[2] * cb + black[2] * cw)
            row.extend([max(0, min(255, r)), max(0, min(255, g)), max(0, min(255, b)), alpha])
        rows.append(bytes(row))

    def chunk(tag, data):
        return (
            struct.pack("!I", len(data))
            + tag
            + data
            + struct.pack("!I", zlib.crc32(tag + data) & 0xFFFFFFFF)
        )

    png = (
        b"\x89PNG\r\n\x1a\n"
        + chunk(b"IHDR", struct.pack("!IIBBBBB", size, size, 8, 6, 0, 0, 0))
        + chunk(b"IDAT", zlib.compress(b"".join(rows)))
        + chunk(b"IEND", b"")
    )
    os.makedirs(os.path.dirname(out_path), exist_ok=True)
    with open(out_path, "wb") as f:
        f.write(png)


if __name__ == "__main__":
    base = "/data/user/0/ai.antigem/files/home/projects/sms-f/app/src/main/res"
    for folder, sz in [
        ("mipmap-mdpi", 48),
        ("mipmap-hdpi", 72),
        ("mipmap-xhdpi", 96),
        ("mipmap-xxhdpi", 144),
        ("mipmap-xxxhdpi", 192),
    ]:
        render_png(sz, os.path.join(base, folder, "ic_launcher.png"), rounded_mask=True, border=False)
    render_png(
        512,
        "/data/user/0/ai.antigem/files/home/projects/sms-f/assets/logo.png",
        rounded_mask=True,
        border=True,
    )
    print("Generated Option 1 mipmap icons and assets/logo.png.")
