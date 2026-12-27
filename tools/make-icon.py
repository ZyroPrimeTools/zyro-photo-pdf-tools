#!/usr/bin/env python3
"""Generate the liquid launcher icons (mesh gradient + glass page + photo).

Draws the logo from scratch with Pillow so a fresh clone can rebuild every
icon density + adaptive icon without binary assets in git.
"""
import os
from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.join(os.path.dirname(__file__), "..")
RES = os.path.join(ROOT, "app/src/main/res")
BRAND = os.path.join(ROOT, "branding")


def mesh(size, base, blobs):
    img = Image.new("RGBA", (size, size), base + (255,))
    layer = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    for cx, cy, r, col, a in blobs:
        d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=col + (a,))
    img.alpha_composite(layer.filter(ImageFilter.GaussianBlur(max(20, size // 7))))
    return img


def liquid_logo(size):
    S = size
    bg = mesh(S, (219, 234, 254), [
        (S * .15, S * .10, S * .60, (125, 211, 252), 220),
        (S * .95, S * .30, S * .55, (196, 181, 253), 220),
        (S * .50, S * 1.10, S * .60, (249, 168, 212), 200),
        (S * .85, S * .95, S * .40, (253, 224, 171), 180),
    ])
    mask = Image.new("L", (S, S), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, S - 1, S - 1], int(S * .225), fill=255)
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    img.paste(bg, (0, 0), mask)
    d = ImageDraw.Draw(img)
    x0, y0, x1, y1 = S * .30, S * .20, S * .70, S * .80
    d.rounded_rectangle([x0, y0, x1, y1], int(S * .055),
                        fill=(255, 255, 255, 150), outline=(30, 41, 82, 235),
                        width=max(3, int(S * .026)))
    lw = max(3, int(S * .028))
    fx, fy = S * .575, S * .325
    d.line([(fx, y0 + 4), (x1 - 4, fy)], fill=(30, 41, 82, 230), width=lw)
    cx, cy, r = S * .42, S * .40, S * .048
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=(255, 166, 0, 255))
    d.polygon([(S * .355, S * .72), (S * .475, S * .545), (S * .545, S * .635),
               (S * .595, S * .575), (S * .655, S * .72)], fill=(124, 58, 237, 225))
    gloss = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    ImageDraw.Draw(gloss).polygon([(0, 0), (S * .62, 0), (S * .18, S), (0, S)],
                                  fill=(255, 255, 255, 46))
    img.alpha_composite(gloss.filter(ImageFilter.GaussianBlur(max(4, int(S * .035)))))
    ImageDraw.Draw(img).rounded_rectangle(
        [1, 1, S - 2, S - 2], int(S * .225), outline=(255, 255, 255, 190), width=3)
    return img


def main():
    logo = liquid_logo(1024)
    for dens, sz in {"mdpi": 48, "hdpi": 72, "xhdpi": 96,
                     "xxhdpi": 144, "xxxhdpi": 192}.items():
        out = os.path.join(RES, f"mipmap-{dens}")
        os.makedirs(out, exist_ok=True)
        icon = logo.resize((sz, sz), Image.LANCZOS)
        icon.save(os.path.join(out, "ic_launcher.png"))
        mask = Image.new("L", (sz, sz), 0)
        ImageDraw.Draw(mask).ellipse([0, 0, sz - 1, sz - 1], fill=255)
        rnd = Image.new("RGBA", (sz, sz), (0, 0, 0, 0))
        rnd.paste(icon, (0, 0), mask)
        rnd.save(os.path.join(out, "ic_launcher_round.png"))
    # Adaptive icon: mesh background + inset logo foreground
    bg = mesh(432, (219, 234, 254), [
        (60, 50, 260, (125, 211, 252), 220),
        (420, 140, 240, (196, 181, 253), 220),
        (220, 460, 260, (249, 168, 212), 200),
    ])
    bg.save(os.path.join(RES, "drawable/ic_launcher_background.png"))
    fg = Image.new("RGBA", (432, 432), (0, 0, 0, 0))
    fg.alpha_composite(logo.resize((310, 310), Image.LANCZOS), (61, 61))
    fg.save(os.path.join(RES, "drawable/ic_launcher_foreground.png"))
    os.makedirs(BRAND, exist_ok=True)
    logo.resize((512, 512), Image.LANCZOS).save(os.path.join(BRAND, "icon-512.png"))
    print("liquid icons written")


if __name__ == "__main__":
    main()
