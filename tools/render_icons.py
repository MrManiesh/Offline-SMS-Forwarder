#!/usr/bin/env python3
"""Renders the Zenvest-themed Option 6 (Bubble-to-Plane Glide) launcher icons."""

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


def build_polys():
    bubble = (
        sample_cubic((46.0, 31.0), (31.0, 31.0), (22.0, 41.0), (22.0, 54.0))
        + sample_cubic((22.0, 54.0), (22.0, 59.0), (23.8, 63.5), (26.5, 67.0))
        + sample_cubic((26.5, 67.0), (24.5, 71.5), (21.5, 74.5), (22.0, 75.5))
        + sample_cubic((22.0, 75.5), (22.8, 76.5), (28.5, 75.0), (33.0, 72.5))
        + sample_cubic((33.0, 72.5), (37.0, 75.5), (41.5, 77.0), (46.0, 77.0))
        + [(54.5, 54.0), (46.0, 31.0)]
    )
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
    return [bubble, upper_wing, lower_wing]


def scanline_spans(y, polys):
    xs = []
    for poly in polys:
        n = len(poly)
        j = n - 1
        for i in range(n):
            xi, yi = poly[i]
            xj, yj = poly[j]
            if (yi > y) != (yj > y):
                x = (xj - xi) * (y - yi) / (yj - yi) + xi
                xs.append(x)
            j = i
    xs.sort()
    return [(xs[k], xs[k + 1]) for k in range(0, len(xs) - 1, 2)]


def render_png(size, out_path, rounded_mask=False):
    polys = build_polys()
    scale = 2
    sw = size * scale
    # Precompute 2x supersampled coverage grid via scanlines
    cov_grid = [0] * (size * size)
    for sy in range(sw):
        y_coord = (sy + 0.5) / sw * 108.0
        spans = scanline_spans(y_coord, polys)
        py = sy // scale
        for x0, x1 in spans:
            sx0 = max(0, int(x0 / 108.0 * sw))
            sx1 = min(sw - 1, int(x1 / 108.0 * sw))
            for sx in range(sx0, sx1 + 1):
                px = sx // scale
                cov_grid[py * size + px] += 1

    rows = []
    radius = size * 0.22
    for py in range(size):
        row = bytearray([0])
        v = py / max(1, size - 1)
        for px in range(size):
            u = px / max(1, size - 1)
            # Rounded square alpha if legacy launcher icon
            alpha = 255
            if rounded_mask:
                dx = max(0.0, max(radius - px, px - (size - 1 - radius)))
                dy = max(0.0, max(radius - py, py - (size - 1 - radius)))
                dist = (dx * dx + dy * dy) ** 0.5
                if dist > radius + 0.5:
                    row.extend([0, 0, 0, 0])
                    continue
                elif dist > radius - 0.5:
                    alpha = int(255 * (radius + 0.5 - dist))

            cov = cov_grid[py * size + px] / 4.0
            # Zenvest airy sky-mist + pearl-blush gradient
            bg_r = 215 * (1 - u) * (1 - v) + 245 * u * (1 - v) + 240 * (1 - u) * v + 244 * u * v
            bg_g = 232 * (1 - u) * (1 - v) + 232 * u * (1 - v) + 245 * (1 - u) * v + 236 * u * v
            bg_b = 244 * (1 - u) * (1 - v) + 240 * u * (1 - v) + 249 * (1 - u) * v + 242 * u * v
            # Zenvest Obsidian (#111318)
            r = int(bg_r * (1 - cov) + 17 * cov)
            g = int(bg_g * (1 - cov) + 19 * cov)
            b = int(bg_b * (1 - cov) + 24 * cov)
            row.extend([r, g, b, alpha])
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
        render_png(sz, os.path.join(base, folder, "ic_launcher.png"), rounded_mask=True)
    render_png(
        256,
        "/data/user/0/ai.antigem/files/home/.gemini/antigravity-cli/brain/f507bc9b-a074-4e4e-8b84-6c0053d221bb/scratch/logo_preview_v2.png",
        rounded_mask=False,
    )
    print("Generated all mipmap icons and preview.")
