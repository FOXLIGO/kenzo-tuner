#!/usr/bin/env python3
"""Generate crisp adaptive + legacy launcher icons for Tuner (com.kenzo.tuner)."""

import math
import os
from PIL import Image, ImageDraw, ImageFilter

BASE_RES = r"e:\Kenzo-Tuner-App\app\src\main\res"
ACCENT = (94, 230, 212, 255)      # #5EE6D4 mint-cyan
ACCENT_SOFT = (94, 230, 212, 110)
WHITE = (242, 246, 247, 255)      # #F2F6F7 metallic white
SILVER = (176, 189, 196, 255)
DIM_TICK = (68, 80, 86, 255)
BG_BLACK = (4, 6, 7, 255)
DIAL_OUTER = (20, 25, 28, 255)
DIAL_INNER = (12, 15, 17, 255)
RING_BORDER = (46, 56, 62, 255)


def draw_dial_art(size: int, scale: float = 0.68) -> Image.Image:
    """Render precision rotary tuner dial / chip-bolt motif on transparent RGBA canvas."""
    S = 1024  # supersample canvas
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    glow = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    d = ImageDraw.Draw(img)

    cx, cy = S / 2.0, S / 2.0
    r_base = (S * 0.5) * scale

    # Subtle outer mint-cyan ambient glow
    arc_r = r_base * 0.90
    arc_w = int(S * 0.026 * scale)
    bbox_arc = [cx - arc_r, cy - arc_r, cx + arc_r, cy + arc_r]
    gd.arc(bbox_arc, start=135, end=355, fill=(94, 230, 212, 150), width=arc_w * 2)
    glow = glow.filter(ImageFilter.GaussianBlur(radius=int(24 * scale)))
    img = Image.alpha_composite(img, glow)
    d = ImageDraw.Draw(img)

    # Outer bezel ring
    r_bezel = r_base * 0.77
    d.ellipse([cx - r_bezel, cy - r_bezel, cx + r_bezel, cy + r_bezel],
              fill=DIAL_OUTER, outline=RING_BORDER, width=max(2, int(6 * scale)))

    # Track arc (inactive)
    d.arc(bbox_arc, start=135, end=405, fill=(42, 50, 55, 255), width=arc_w)
    # Active mint-cyan arc
    d.arc(bbox_arc, start=135, end=355, fill=ACCENT, width=arc_w)

    # Rounded end caps on active arc
    for deg in (135, 355):
        rad = math.radians(deg)
        px = cx + (arc_r - arc_w * 0.45) * math.cos(rad)
        py = cy + (arc_r - arc_w * 0.45) * math.sin(rad)
        cr = arc_w * 0.48
        d.ellipse([px - cr, py - cr, px + cr, py + cr], fill=ACCENT)

    # Precision tick marks around the dial (270 deg sweep)
    num_ticks = 21
    for i in range(num_ticks):
        deg = 135 + (270.0 * i / (num_ticks - 1))
        rad = math.radians(deg)
        is_major = (i % 5 == 0)
        r_in = r_base * (0.64 if is_major else 0.68)
        r_out = r_base * 0.75
        x1 = cx + r_in * math.cos(rad)
        y1 = cy + r_in * math.sin(rad)
        x2 = cx + r_out * math.cos(rad)
        y2 = cy + r_out * math.sin(rad)
        color = ACCENT if deg <= 355 else DIM_TICK
        if is_major and deg <= 355:
            color = WHITE if deg == 355 else ACCENT
        width = max(2, int((7 if is_major else 4) * scale))
        d.line([x1, y1, x2, y2], fill=color, width=width)

    # Machined inner knob
    r_knob = r_base * 0.56
    d.ellipse([cx - r_knob, cy - r_knob, cx + r_knob, cy + r_knob],
              fill=DIAL_INNER, outline=SILVER, width=max(2, int(4 * scale)))

    # Inner recessed hairline ring
    r_hair = r_base * 0.47
    d.ellipse([cx - r_hair, cy - r_hair, cx + r_hair, cy + r_hair],
              outline=(36, 44, 48, 255), width=max(1, int(3 * scale)))

    # Sleek center precision bolt motif (tuning energy)
    s = r_base * 0.34
    bolt = [
        (cx + s * 0.14, cy - s * 0.92),
        (cx - s * 0.56, cy + s * 0.08),
        (cx - s * 0.04, cy + s * 0.08),
        (cx - s * 0.18, cy + s * 0.92),
        (cx + s * 0.56, cy - s * 0.08),
        (cx + s * 0.04, cy - s * 0.08),
    ]
    # Subtle white outer, mint inner highlight
    d.polygon(bolt, fill=WHITE)
    bolt_in = [
        (cx + (x - cx) * 0.72, cy + (y - cy) * 0.72) for (x, y) in bolt
    ]
    d.polygon(bolt_in, fill=ACCENT)

    # Rotary indicator dot pointing to active angle (355 deg)
    rad_ind = math.radians(355)
    ix = cx + (r_base * 0.51) * math.cos(rad_ind)
    iy = cy + (r_base * 0.51) * math.sin(rad_ind)
    dr = r_base * 0.055
    d.ellipse([ix - dr, iy - dr, ix + dr, iy + dr], fill=WHITE, outline=BG_BLACK, width=max(1, int(3 * scale)))

    return img.resize((size, size), Image.Resampling.LANCZOS)


def make_legacy_icon(size: int, round_mask: bool = False) -> Image.Image:
    S = 512
    base = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    mask = Image.new("L", (S, S), 0)
    md = ImageDraw.Draw(mask)
    if round_mask:
        md.ellipse([16, 16, S - 16, S - 16], fill=255)
    else:
        md.rounded_rectangle([16, 16, S - 16, S - 16], radius=108, fill=255)

    # Pure OLED black background with subtle radial sheen
    bg = Image.new("RGBA", (S, S), BG_BLACK)
    bd = ImageDraw.Draw(bg)
    if round_mask:
        bd.ellipse([16, 16, S - 16, S - 16], fill=BG_BLACK, outline=(34, 42, 46, 255), width=4)
    else:
        bd.rounded_rectangle([16, 16, S - 16, S - 16], radius=108, fill=BG_BLACK, outline=(34, 42, 46, 255), width=4)

    base.paste(bg, (0, 0), mask)
    fg = draw_dial_art(S, scale=0.80)
    base = Image.alpha_composite(base, fg)
    # Apply outer mask cleanly
    out = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    out.paste(base, (0, 0), mask)
    return out.resize((size, size), Image.Resampling.LANCZOS)


def main():
    densities = {
        "mipmap-mdpi": (48, 108),
        "mipmap-hdpi": (72, 162),
        "mipmap-xhdpi": (96, 216),
        "mipmap-xxhdpi": (144, 324),
        "mipmap-xxxhdpi": (192, 432),
    }

    for folder, (legacy_sz, fg_sz) in densities.items():
        out_dir = os.path.join(BASE_RES, folder)
        os.makedirs(out_dir, exist_ok=True)
        make_legacy_icon(legacy_sz, round_mask=False).save(os.path.join(out_dir, "ic_launcher.png"))
        make_legacy_icon(legacy_sz, round_mask=True).save(os.path.join(out_dir, "ic_launcher_round.png"))
        draw_dial_art(fg_sz, scale=0.62).save(os.path.join(out_dir, "ic_launcher_foreground.png"))
        print(f"Generated {folder}: legacy={legacy_sz}px, adaptive_fg={fg_sz}px")

    # Play-store style 512px preview for README
    preview = make_legacy_icon(512, round_mask=False)
    preview.save(os.path.join(r"e:\Kenzo-Tuner-App", "icon-512.png"))
    print("Generated icon-512.png")


if __name__ == "__main__":
    main()
