#!/usr/bin/env python3
"""SoundUP brand assets generator.

Draws the launcher icon, adaptive icon layers and the notification toggle
graphics. Everything is generated from code so the branding is reproducible.

Usage: python branding/make_icon.py
"""

from __future__ import annotations

import math
import os
from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "app", "src", "main", "res")
BRAND = os.path.join(ROOT, "branding")

CYAN = (53, 231, 227)
VIOLET = (139, 92, 246)
WHITE = (243, 247, 255, 255)


def lerp(a, b, t):
    return tuple(round(x + (y - x) * t) for x, y in zip(a, b))


def linear_gradient(size, c1, c2, horizontal=False):
    base = Image.linear_gradient("L").resize((256, 256))
    if horizontal:
        base = base.transpose(Image.ROTATE_270)
    img = Image.new("RGB", (256, 256))
    px = img.load()
    gpx = base.load()
    for y in range(256):
        for x in range(256):
            px[x, y] = lerp(c1, c2, gpx[x, y] / 255.0)
    return img.resize(size, Image.LANCZOS)


def radial_glow(size, center, radius, color, peak=160):
    layer = Image.new("RGBA", size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    cx, cy = center
    for i in range(12, 0, -1):
        r = radius * i / 12.0
        a = int(peak * (1 - i / 12.0) ** 1.7)
        d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=color + (a,))
    return layer.filter(ImageFilter.GaussianBlur(radius * 0.16))


def ring_mask(size, center, radius, width):
    mask = Image.new("L", size, 0)
    d = ImageDraw.Draw(mask)
    cx, cy = center
    d.ellipse([cx - radius - width / 2, cy - radius - width / 2,
               cx + radius + width / 2, cy + radius + width / 2], fill=255)
    d.ellipse([cx - radius + width / 2, cy - radius + width / 2,
               cx + radius - width / 2, cy + radius - width / 2], fill=0)
    return mask


def draw_speaker(draw, cx, cy, color, s=1.0):
    """Speaker pointing right, centered around (cx, cy). Base sizes are 512-space."""
    box = [
        (cx - 118 * s, cy - 34 * s),
        (cx - 66 * s, cy - 34 * s),
        (cx + 2 * s, cy - 84 * s),
        (cx + 2 * s, cy + 84 * s),
        (cx - 66 * s, cy + 34 * s),
        (cx - 118 * s, cy + 34 * s),
    ]
    draw.polygon(box, fill=color)
    r = 9 * s
    for px, py in [(box[0][0] + r, box[0][1] + r), (box[0][0] + r, box[5][1] - r)]:
        draw.ellipse([px - r, py - r, px + r, py + r], fill=color)


def draw_arcs(img, center, radii, stroke, scale=1.0):
    """Tapered sound waves: thin at the tips, full weight in the middle."""
    cx, cy = center
    steps = 72
    for i, r in enumerate(radii):
        t = i / max(1, len(radii) - 1)
        color = lerp(CYAN, VIOLET, t)
        rr = r * scale
        wmax = stroke * scale
        bbox = [cx - rr, cy - rr, cx + rr, cy + rr]

        glow = Image.new("RGBA", img.size, (0, 0, 0, 0))
        gd = ImageDraw.Draw(glow)
        for k in range(steps):
            a0 = -53 + 106 * k / steps
            a1 = a0 + 106 / steps + 1.2
            tt = k / (steps - 1)
            gw = wmax * (0.30 + 0.70 * math.sin(math.pi * tt) ** 0.6)
            gd.arc(bbox, a0, a1, fill=color + (150,), width=max(1, int(gw + 4 * scale)))
        img.alpha_composite(glow.filter(ImageFilter.GaussianBlur(5 * scale)))

        d = ImageDraw.Draw(img)
        for k in range(steps):
            a0 = -53 + 106 * k / steps
            a1 = a0 + 106 / steps + 1.2
            tt = k / (steps - 1)
            w = wmax * (0.26 + 0.74 * math.sin(math.pi * tt) ** 0.62)
            d.arc(bbox, a0, a1, fill=color + (255,), width=max(1, int(w)))
        for ang in (-53, 53):
            x = cx + rr * math.cos(math.radians(ang))
            y = cy + rr * math.sin(math.radians(ang))
            tip = max(1, int(wmax * 0.30))
            d.ellipse([x - tip, y - tip, x + tip, y + tip], fill=color + (255,))


def master_icon(size=1024, art_scale=1.0, rounded=True, background=True,
                mono=False, with_art=True):
    S = size
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    corner = int(S * 0.215)

    def rounded_mask():
        m = Image.new("L", (S, S), 0)
        ImageDraw.Draw(m).rounded_rectangle([0, 0, S - 1, S - 1], radius=corner, fill=255)
        return m

    if background:
        base = linear_gradient((S, S), (16, 26, 51), (4, 6, 12)).convert("RGBA")
        if rounded:
            img.paste(base, (0, 0), rounded_mask())
        else:
            img.paste(base, (0, 0))

        glow = Image.new("RGBA", (S, S), (0, 0, 0, 0))
        glow.alpha_composite(radial_glow((S, S), (S * 0.10, S * 0.92), S * 0.66, CYAN, 120))
        glow.alpha_composite(radial_glow((S, S), (S * 0.92, S * 0.08), S * 0.58, VIOLET, 110))
        if rounded:
            glow.putalpha(Image.composite(glow.getchannel("A"),
                                          Image.new("L", (S, S), 0), rounded_mask()))
        img.alpha_composite(glow)

    if not with_art:
        return img.resize((size, size), Image.LANCZOS)

    art = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    cx, cy = S / 2, S / 2
    unit = (S / 512.0) * art_scale

    if not mono:
        ring_r = 176 * unit
        ring_w = 12 * unit
        ring_img = linear_gradient((S, S), CYAN, VIOLET, horizontal=True).convert("RGBA")
        mask = ring_mask((S, S), (cx, cy), ring_r, ring_w)
        glow_mask = ring_mask((S, S), (cx, cy), ring_r, ring_w * 4.0)
        glow_layer = ring_img.copy()
        glow_layer.putalpha(
            glow_mask.filter(ImageFilter.GaussianBlur(13 * unit))
            .point(lambda v: int(v * 0.50))
        )
        art.alpha_composite(glow_layer)
        ring_layer = ring_img.copy()
        ring_layer.putalpha(mask)
        art.alpha_composite(ring_layer)

        hi = Image.new("RGBA", (S, S), (0, 0, 0, 0))
        ImageDraw.Draw(hi).arc(
            [cx - ring_r, cy - ring_r, cx + ring_r, cy + ring_r],
            200, 320, fill=(255, 255, 255, 85), width=max(1, int(2 * unit))
        )
        hi.putalpha(Image.composite(hi.getchannel("A"), Image.new("L", (S, S), 0), mask))
        art.alpha_composite(hi)

        glow = Image.new("RGBA", (S, S), (0, 0, 0, 0))
        draw_speaker(ImageDraw.Draw(glow), cx - 10 * unit, cy,
                     (53, 231, 227, 100), unit * 0.94)
        glow = glow.filter(ImageFilter.GaussianBlur(11 * unit))
        art.alpha_composite(glow)

    body = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    draw_speaker(ImageDraw.Draw(body), cx - 10 * unit, cy,
                 (255, 255, 255, 255) if mono else WHITE, unit * 0.94)
    art.alpha_composite(body)

    center = (cx + 12 * unit, cy)
    if mono:
        d = ImageDraw.Draw(art)
        for r in (52, 86, 120):
            rr = r * unit
            w = max(1, int(20 * unit))
            d.arc([center[0] - rr, cy - rr, center[0] + rr, cy + rr], -53, 53,
                  fill=(255, 255, 255, 255), width=w)
            for ang in (-53, 53):
                x = center[0] + rr * math.cos(math.radians(ang))
                y = cy + rr * math.sin(math.radians(ang))
                d.ellipse([x - w / 2, y - w / 2, x + w / 2, y + w / 2],
                          fill=(255, 255, 255, 255))
    else:
        draw_arcs(art, center, (52, 86, 120), 16, unit)

    img.alpha_composite(art)
    return img.resize((size, size), Image.LANCZOS)


def save_at(img, path, size):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.resize((size, size), Image.LANCZOS).save(path, "PNG", optimize=True)


def gen_launcher():
    master = master_icon(1024)
    densities = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
    for dpi, px in densities.items():
        save_at(master, os.path.join(RES, f"mipmap-{dpi}", "ic_launcher.png"), px)
        circ = master.copy()
        mask = Image.new("L", circ.size, 0)
        ImageDraw.Draw(mask).ellipse([0, 0, circ.size[0] - 1, circ.size[1] - 1], fill=255)
        circ.putalpha(Image.composite(circ.getchannel("A"),
                                      Image.new("L", circ.size, 0), mask))
        save_at(circ, os.path.join(RES, f"mipmap-{dpi}", "ic_launcher_round.png"), px)

    master.resize((512, 512), Image.LANCZOS).save(
        os.path.join(BRAND, "soundup-512.png"), "PNG", optimize=True)

    fg = master_icon(1024, art_scale=0.86, rounded=False, background=False)
    bg = master_icon(1024, rounded=False, background=True, with_art=False)
    mono = master_icon(1024, art_scale=0.86, rounded=False, background=False, mono=True)
    for dpi, dp in {"mdpi": 108, "hdpi": 162, "xhdpi": 216,
                    "xxhdpi": 324, "xxxhdpi": 432}.items():
        save_at(fg, os.path.join(RES, f"mipmap-{dpi}", "ic_launcher_foreground.png"), dp)
        save_at(bg, os.path.join(RES, f"mipmap-{dpi}", "ic_launcher_background.png"), dp)
        save_at(mono, os.path.join(RES, f"mipmap-{dpi}", "ic_launcher_monochrome.png"), dp)


def gen_toggles():
    for dpi in ("mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi"):
        os.makedirs(os.path.join(RES, f"drawable-{dpi}"), exist_ok=True)
    for dpi, scale in {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2,
                       "xxhdpi": 3, "xxxhdpi": 4}.items():
        w, h = round(46 * scale), round(26 * scale)
        for on in (False, True):
            ss = 8
            W, H = w * ss, h * ss
            layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
            d = ImageDraw.Draw(layer)
            radius = H // 2
            pad = int(1 * ss)
            if on:
                track = linear_gradient((W, H), CYAN, VIOLET, horizontal=True).convert("RGBA")
                mask = Image.new("L", (W, H), 0)
                ImageDraw.Draw(mask).rounded_rectangle([pad, pad, W - pad, H - pad],
                                                       radius=radius, fill=255)
                glow = track.copy()
                gmask = Image.new("L", (W, H), 0)
                ImageDraw.Draw(gmask).rounded_rectangle([pad, pad, W - pad, H - pad],
                                                        radius=radius, fill=255)
                gmask = gmask.filter(ImageFilter.GaussianBlur(2.2 * ss))
                glow.putalpha(gmask.point(lambda v: int(v * 0.55)))
                layer.alpha_composite(glow)
                layer.paste(track, (0, 0), mask)
                d = ImageDraw.Draw(layer)
                d.rounded_rectangle([pad, pad, W - pad, H - pad], radius=radius,
                                    outline=(255, 255, 255, 70), width=max(1, ss // 2))
            else:
                d.rounded_rectangle([pad, pad, W - pad, H - pad], radius=radius,
                                    fill=(29, 36, 54, 255), outline=(48, 58, 80, 255), width=ss)
            knob_d = int(20 * scale * ss)
            kpad = int(3 * scale * ss)
            kx = W - knob_d - kpad if on else kpad
            ky = (H - knob_d) // 2
            knob_color = (255, 255, 255, 255) if on else (138, 148, 168, 255)
            shadow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
            ImageDraw.Draw(shadow).ellipse(
                [kx, ky + ss, kx + knob_d, ky + knob_d + ss], fill=(0, 0, 0, 90))
            layer.alpha_composite(shadow.filter(ImageFilter.GaussianBlur(1.5 * ss)))
            d = ImageDraw.Draw(layer)
            d.ellipse([kx, ky, kx + knob_d, ky + knob_d], fill=knob_color)
            if on:
                d.ellipse([kx + 3 * ss, ky + 2 * ss, kx + knob_d - 4 * ss, ky + knob_d // 2],
                          fill=(255, 255, 255, 110))
            layer.resize((w, h), Image.LANCZOS).save(
                os.path.join(RES, f"drawable-{dpi}",
                             f"notif_toggle_{'on' if on else 'off'}.png"),
                "PNG", optimize=True)


def gen_preview():
    master = master_icon(1024).resize((512, 512), Image.LANCZOS)
    sheet = Image.new("RGB", (760, 556), (8, 10, 18))
    sheet.paste(master, (24, 22), master)
    y = 26
    for px in (144, 96, 72, 48, 32):
        small = master.resize((px, px), Image.LANCZOS)
        sheet.paste(small, (566, y), small)
        y += px + 18
    sheet.save(os.path.join(BRAND, "preview.png"), "PNG", optimize=True)


if __name__ == "__main__":
    os.makedirs(BRAND, exist_ok=True)
    gen_launcher()
    gen_toggles()
    gen_preview()
    print("done")
