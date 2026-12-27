from PIL import Image, ImageDraw, ImageFont
import math, os

OUT = os.path.dirname(os.path.abspath(__file__))
S = 1024

def lerp(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))

def gradient(size, stops):
    """Diagonal gradient. stops: list of (pos, (r,g,b))."""
    w, h = size
    img = Image.new('RGB', size)
    px = img.load()
    for y in range(h):
        for x in range(0, w, 4):
            t = (x / w + y / h) / 2
            for i in range(len(stops) - 1):
                p0, c0 = stops[i]; p1, c1 = stops[i + 1]
                if p0 <= t <= p1:
                    c = lerp(c0, c1, (t - p0) / max(p1 - p0, 1e-6))
                    break
            else:
                c = stops[-1][1]
            for dx in range(4):
                if x + dx < w:
                    px[x + dx, y] = c
    return img

NAVY = (11, 16, 38); INDIGO = (49, 46, 129); VIOLET = (124, 58, 237)
BLUE = (37, 99, 235); SKY = (56, 189, 248); PINK = (219, 39, 119)
MAGENTA = (232, 121, 249); AMBER = (245, 158, 11); SOFT = (244, 246, 255)

def rounded_mask(size, radius):
    m = Image.new('L', size, 0)
    ImageDraw.Draw(m).rounded_rectangle([0, 0, size[0] - 1, size[1] - 1], radius, fill=255)
    return m

def paste_masked(base, overlay, mask):
    base.paste(overlay, (0, 0), mask)
    return base

def logo_a():
    img = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    bg = gradient((S, S), [(0, NAVY), (0.55, INDIGO), (1, VIOLET)])
    img.paste(bg, (0, 0), rounded_mask((S, S), 266))
    d = ImageDraw.Draw(img)
    # document
    d.rounded_rectangle([245, 205, 755, 860], 58, fill=(255, 255, 255, 255))
    # folded corner (cut + gradient fold)
    fold = gradient((S, S), [(0, SKY), (1, MAGENTA)])
    fm = Image.new('L', (S, S), 0)
    ImageDraw.Draw(fm).polygon([(585, 205), (755, 375), (625, 375), (585, 335)], fill=255)
    img.paste(fold, (0, 0), fm)
    d = ImageDraw.Draw(img)
    d.polygon([(755, 205), (755, 375), (585, 205)], fill=(0, 0, 0, 0))
    # re-clear the corner triangle outside the fold with bg gradient
    corner = Image.new('L', (S, S), 0)
    ImageDraw.Draw(corner).polygon([(585, 205), (755, 205), (755, 375)], fill=255)
    # only the part above the fold diagonal
    tri = Image.new('L', (S, S), 0)
    ImageDraw.Draw(tri).polygon([(585, 205), (755, 205), (755, 375), (625, 375)], fill=0)
    img.paste(bg, (0, 0), corner)
    img.paste(fold, (0, 0), fm)
    d = ImageDraw.Draw(img)
    # sun + mountains (photo inside the page)
    d.ellipse([360, 400, 465, 505], fill=AMBER + (255,))
    mtn = gradient((S, S), [(0, SKY), (1, MAGENTA)])
    mm = Image.new('L', (S, S), 0)
    ImageDraw.Draw(mm).polygon([(285, 800), (435, 600), (530, 715), (605, 625), (720, 800)], fill=255)
    img.paste(mtn, (0, 0), mm)
    return img

def logo_b():
    img = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    bg = gradient((S, S), [(0, NAVY), (1, (30, 27, 75))])
    img.paste(bg, (0, 0), rounded_mask((S, S), 266))
    # Z ribbon as gradient through a mask
    zm = Image.new('L', (S, S), 0)
    zd = ImageDraw.Draw(zm)
    pts = [(275, 300), (745, 300), (345, 720), (750, 720)]
    zd.line(pts, fill=255, width=135, joint='curve')
    for p in (pts[0], pts[-1]):
        zd.ellipse([p[0] - 67, p[1] - 67, p[0] + 67, p[1] + 67], fill=255)
    z = gradient((S, S), [(0, SKY), (0.5, (129, 140, 248)), (1, (236, 72, 153))])
    img.paste(z, (0, 0), zm)
    return img

def logo_c():
    img = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([0, 0, S - 1, S - 1], 266, fill=SOFT + (255,))
    # gradient ring: rounded rect outline via mask difference
    outer = Image.new('L', (S, S), 0)
    ImageDraw.Draw(outer).rounded_rectangle([175, 175, 849, 849], 215, fill=255)
    inner = Image.new('L', (S, S), 0)
    ImageDraw.Draw(inner).rounded_rectangle([268, 268, 756, 756], 150, fill=255)
    ring = Image.composite(outer, Image.new('L', (S, S), 0), outer)
    ring.paste(0, (0, 0), inner)
    g = gradient((S, S), [(0, BLUE), (0.55, VIOLET), (1, PINK)])
    img.paste(g, (0, 0), ring)
    # centre lens
    cm = Image.new('L', (S, S), 0)
    ImageDraw.Draw(cm).ellipse([512 - 155, 512 - 155, 512 + 155, 512 + 155], fill=255)
    img.paste(g, (0, 0), cm)
    d = ImageDraw.Draw(img)
    d.ellipse([512 - 67, 512 - 67, 512 + 67, 512 + 67], fill=(255, 255, 255, 255))
    return img

logos = {'logo-a-prism-fold.png': logo_a(), 'logo-b-infinite-z.png': logo_b(), 'logo-c-aperture.png': logo_c()}
for name, im in logos.items():
    im.save(os.path.join(OUT, name))
    print(name, im.size)

# combined sheet with labels + small sizes
W, H = 1800, 980
sheet = Image.new('RGB', (W, H), (247, 248, 255))
d = ImageDraw.Draw(sheet)
try:
    fb = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', 54)
    fs = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf', 34)
except Exception:
    fb = fs = ImageFont.load_default()
labels = [('Logo A', 'Prism Fold'), ('Logo B', 'Infinite Z'), ('Logo C', 'Aperture')]
for i, (name, im) in enumerate(logos.items()):
    x = 90 + i * 580
    big = im.resize((460, 460), Image.LANCZOS)
    sheet.paste(big, (x, 70), big)
    d.text((x + 230, 575), labels[i][0], font=fb, fill=(11, 16, 38), anchor='ma')
    d.text((x + 230, 645), labels[i][1], font=fs, fill=(98, 107, 138), anchor='ma')
    sx = x + 60
    for sz in (120, 84, 56):
        small = im.resize((sz, sz), Image.LANCZOS)
        sheet.paste(small, (sx, 760 + (120 - sz)), small)
        sx += sz + 55
sheet.save(os.path.join(OUT, 'logo-options-sheet.png'))
print('sheet', sheet.size)
