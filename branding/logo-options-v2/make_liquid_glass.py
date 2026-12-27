from PIL import Image, ImageDraw, ImageFont, ImageFilter
import os

OUT = os.path.dirname(os.path.abspath(__file__))
FB = '/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf'
FR = '/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf'
def font(bold, size):
    return ImageFont.truetype(FB if bold else FR, size)

WHITE = (255, 255, 255); BLACK = (20, 20, 26)

def mesh(w, h, base, blobs):
    img = Image.new('RGBA', (w, h), base + (255,))
    layer = Image.new('RGBA', (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    for cx, cy, r, col, a in blobs:
        d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=col + (a,))
    img.alpha_composite(layer.filter(ImageFilter.GaussianBlur(max(30, w // 7))))
    return img

def clip_rounded(img, box, radius):
    mask = Image.new('L', img.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle(box, radius, fill=255)
    out = Image.new('RGBA', img.size, (0, 0, 0, 0))
    out.paste(img, (0, 0), mask)
    return out

def glass(base, box, radius, fill_alpha=52, dark=False, shadow=True):
    x0, y0, x1, y1 = box
    if shadow:
        sh = Image.new('RGBA', base.size, (0, 0, 0, 0))
        ImageDraw.Draw(sh).rounded_rectangle([x0, y0 + 14, x1, y1 + 14], radius, fill=(0, 0, 0, 90))
        base.alpha_composite(sh.filter(ImageFilter.GaussianBlur(26)))
    ov = Image.new('RGBA', base.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(ov)
    fill = (10, 12, 24, fill_alpha) if dark else (255, 255, 255, fill_alpha)
    d.rounded_rectangle(box, radius, fill=fill)
    # bright rim
    d.rounded_rectangle(box, radius, outline=(255, 255, 255, 165), width=2)
    d.rounded_rectangle([x0 + 2, y0 + 2, x1 - 2, y1 - 2], max(radius - 2, 1),
                        outline=(255, 255, 255, 60), width=1)
    # specular highlight: a soft bright line just inside the top edge
    hl = Image.new('RGBA', base.size, (0, 0, 0, 0))
    pad = min(30, max(4, int((x1 - x0) * 0.12)))
    ImageDraw.Draw(hl).line([(x0 + pad, y0 + 3), (x1 - pad, y0 + 3)], fill=(255, 255, 255, 150), width=3)
    ov.alpha_composite(hl.filter(ImageFilter.GaussianBlur(3)))
    base.alpha_composite(ov)
    return base

def liquid_logo(size, dark=False):
    S = size
    if dark:
        bg = mesh(S, S, (8, 10, 26), [(S*.2, S*.15, S*.55, (37, 99, 235), 190),
                                       (S*.9, S*.35, S*.5, (147, 51, 234), 180),
                                       (S*.55, S*1.05, S*.55, (219, 39, 119), 150)])
    else:
        bg = mesh(S, S, (219, 234, 254), [(S*.15, S*.1, S*.6, (125, 211, 252), 220),
                                           (S*.95, S*.3, S*.55, (196, 181, 253), 220),
                                           (S*.5, S*1.1, S*.6, (249, 168, 212), 200),
                                           (S*.85, S*.95, S*.4, (253, 224, 171), 180)])
    img = clip_rounded(bg, [0, 0, S - 1, S - 1], int(S * 0.225))
    # glass page
    x0, y0, x1, y1 = S * .30, S * .20, S * .70, S * .80
    glass(img, [x0, y0, x1, y1], int(S * .055), fill_alpha=120 if dark else 150, shadow=True)
    d = ImageDraw.Draw(img)
    ink = WHITE if dark else (30, 41, 82)
    d.rounded_rectangle([x0, y0, x1, y1], int(S * .055), outline=ink + (235,), width=max(3, int(S * .026)))
    lw = max(3, int(S * .028))
    # fold
    fx, fy2 = S * .575, S * .325
    d.line([(fx, y0 + 4), (x1 - 4, fy2)], fill=ink + (230,), width=lw)
    d.line([(fx, y0 + 4), (fx, fy2), (x1 - 4, fy2)], fill=ink + (140,), width=max(2, lw // 2))
    # sun with glow
    glow = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    cx, cy, r = S * .42, S * .40, S * .048
    ImageDraw.Draw(glow).ellipse([cx - r * 2.2, cy - r * 2.2, cx + r * 2.2, cy + r * 2.2], fill=(255, 170, 40, 150))
    img.alpha_composite(glow.filter(ImageFilter.GaussianBlur(int(S * .03))))
    d = ImageDraw.Draw(img)
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=(255, 166, 0, 255))
    # glass mountains
    mm = Image.new('L', (S, S), 0)
    ImageDraw.Draw(mm).polygon([(S*.355, S*.72), (S*.475, S*.545), (S*.545, S*.635),
                                (S*.595, S*.575), (S*.655, S*.72)], fill=255)
    mgrad = mesh(S, S, (56, 150, 248), [(S*.4, S*.6, S*.4, (56, 189, 248), 255),
                                         (S*.65, S*.75, S*.4, (168, 85, 247), 255)])
    mgrad.putalpha(215)
    img.paste(mgrad, (0, 0), mm)
    # diagonal gloss sweep
    gloss = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    ImageDraw.Draw(gloss).polygon([(0, 0), (S * .62, 0), (S * .18, S), (0, S)], fill=(255, 255, 255, 46))
    gloss = gloss.filter(ImageFilter.GaussianBlur(int(S * .035)))
    img.alpha_composite(clip_rounded(gloss, [0, 0, S - 1, S - 1], int(S * .225)))
    # rim light
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([1, 1, S - 2, S - 2], int(S * .225), outline=(255, 255, 255, 190), width=3)
    return img

def phone_frame(w=560, h=1160):
    img = Image.new('RGBA', (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([0, 0, w - 1, h - 1], 86, fill=(12, 12, 16, 255))
    d.rounded_rectangle([3, 3, w - 4, h - 4], 84, outline=(120, 124, 140, 255), width=2)
    return img

def screen_bg(dark):
    w, h = 560, 1160
    if dark:
        bg = mesh(w, h, (7, 9, 24), [(70, 90, 330, (37, 99, 235), 200),
                                      (540, 330, 300, (147, 51, 234), 185),
                                      (180, 1080, 360, (219, 39, 119), 150),
                                      (520, 980, 240, (14, 165, 233), 140)])
    else:
        bg = mesh(w, h, (226, 238, 255), [(60, 80, 340, (147, 197, 253), 230),
                                           (550, 300, 300, (216, 180, 254), 220),
                                           (140, 1100, 380, (251, 207, 232), 220),
                                           (540, 1020, 260, (254, 240, 138), 190)])
    return clip_rounded(bg, [14, 14, w - 15, h - 15], 74)

def status(d, dark):
    col = WHITE if dark else BLACK
    d.text((54, 42), '9:41', font=font(True, 27), fill=col)
    d.text((506, 44), '5G', font=font(True, 23), fill=col, anchor='ra')
    d.rounded_rectangle([202, 36, 358, 74], 19, fill=(0, 0, 0, 255))

def chip_icon(img, x, y, s, color, kind):
    glass(img, [x, y, x + s, y + s], int(s * .32), fill_alpha=70, shadow=False)
    d = ImageDraw.Draw(img)
    ov = Image.new('RGBA', img.size, (0, 0, 0, 0))
    ImageDraw.Draw(ov).rounded_rectangle([x + 5, y + 5, x + s - 5, y + s - 5], int(s * .28), fill=color + (205,))
    img.alpha_composite(ov)
    d = ImageDraw.Draw(img)
    cx, cy = x + s / 2, y + s / 2
    if kind == 'photo':
        d.ellipse([cx - 12, cy - 15, cx + 3, cy], fill=WHITE)
        d.polygon([(x + 10, y + s - 11), (cx - 2, cy + 4), (cx + 9, cy + 13), (x + s - 10, y + s - 11)], fill=WHITE)
    elif kind == 'person':
        d.ellipse([cx - 9, cy - 17, cx + 9, cy + 1], fill=WHITE)
        d.pieslice([cx - 16, cy - 2, cx + 16, cy + 30], 180, 360, fill=WHITE)
    elif kind == 'doc':
        d.rounded_rectangle([cx - 11, cy - 17, cx + 11, cy + 17], 4, fill=WHITE)
        for yy in (-8, 0, 8):
            d.line([(cx - 6, cy + yy), (cx + 6, cy + yy)], fill=color, width=3)
    elif kind == 'grid':
        for dx in (-13, 3):
            for dy in (-13, 3):
                d.rounded_rectangle([cx + dx, cy + dy, cx + dx + 11, cy + dy + 11], 3, fill=WHITE)
    elif kind == 'resize':
        d.line([(cx - 14, cy + 14), (cx + 14, cy - 14)], fill=WHITE, width=5)
        d.polygon([(cx + 14, cy - 14), (cx + 2, cy - 13), (cx + 13, cy - 2)], fill=WHITE)
        d.polygon([(cx - 14, cy + 14), (cx - 2, cy + 13), (cx - 13, cy + 2)], fill=WHITE)

def home_dark():
    img = phone_frame()
    img.alpha_composite(screen_bg(True))
    d = ImageDraw.Draw(img)
    status(d, True)
    x = 52
    img.alpha_composite(liquid_logo(64, dark=True), (x, 118))
    d = ImageDraw.Draw(img)
    d.text((x + 80, 128), 'Zyro', font=font(True, 34), fill=WHITE)
    glass(img, [378, 124, 508, 176], 26, fill_alpha=70, shadow=False)
    d = ImageDraw.Draw(img)
    d.text((443, 139), 'Premium', font=font(True, 21), fill=WHITE, anchor='ma')
    d.text((x, 216), 'Photo & PDF', font=font(True, 54), fill=WHITE)
    d.text((x, 286), 'Liquid. Private. Yours.', font=font(False, 26), fill=(203, 213, 255))
    glass(img, [x, 342, 508, 414], 36, fill_alpha=46, shadow=False)
    d = ImageDraw.Draw(img)
    d.ellipse([x + 24, 364, x + 48, 388], outline=(203, 213, 255), width=4)
    d.line([(x + 44, 384), (x + 57, 397)], fill=(203, 213, 255), width=4)
    d.text((x + 72, 360), 'Search tools', font=font(False, 27), fill=(203, 213, 255))
    rows = [('Photo Size', 'Exact KB for any form', (0, 122, 255), 'photo'),
            ('Passport Photo', 'Print-ready sheet', (175, 82, 222), 'person'),
            ('Image to PDF', 'A4, Letter or fit', (255, 45, 85), 'doc'),
            ('PDF to Images', 'Every page, beautifully', (255, 149, 0), 'grid'),
            ('Resize & Convert', 'JPG, PNG, WebP', (0, 199, 190), 'resize')]
    ly = 452
    glass(img, [x, ly, 508, ly + len(rows) * 96], 38, fill_alpha=40)
    for i, (t, s, c, k) in enumerate(rows):
        ry = ly + i * 96
        chip_icon(img, x + 22, ry + 21, 54, c, k)
        d = ImageDraw.Draw(img)
        d.text((x + 96, ry + 19), t, font=font(True, 27), fill=WHITE)
        d.text((x + 96, ry + 54), s, font=font(False, 21), fill=(190, 200, 240))
        d.text((486, ry + 30), '›', font=font(False, 38), fill=(170, 180, 225), anchor='ra')
        if i < len(rows) - 1:
            d.line([(x + 96, ry + 96), (492, ry + 96)], fill=(255, 255, 255, 46), width=2)
    # floating glass tab bar
    glass(img, [64, 1050, 496, 1134], 42, fill_alpha=64)
    d = ImageDraw.Draw(img)
    for i, (lab, col) in enumerate([('Tools', WHITE), ('History', (185, 195, 235)), ('Premium', (185, 195, 235))]):
        cx = 136 + i * 144
        if i == 0:
            glass(img, [cx - 58, 1060, cx + 58, 1124], 32, fill_alpha=72, shadow=False)
            d = ImageDraw.Draw(img)
        d.ellipse([cx - 10, 1072, cx + 10, 1092], fill=col)
        d.text((cx, 1096), lab, font=font(True, 19), fill=col, anchor='ma')
    return img

def tool_white():
    img = phone_frame()
    img.alpha_composite(screen_bg(False))
    d = ImageDraw.Draw(img)
    status(d, False)
    x = 52
    glass(img, [x, 112, x + 132, 168], 28, fill_alpha=110, shadow=False)
    d = ImageDraw.Draw(img)
    d.text((x + 66, 126), '‹ Tools', font=font(True, 25), fill=(30, 41, 82), anchor='ma')
    d.text((x, 196), 'Photo Size', font=font(True, 54), fill=BLACK)
    # glass photo preview
    pv = mesh(456, 350, (125, 211, 252), [(360, 60, 200, (253, 224, 71), 230),
                                           (60, 330, 260, (99, 102, 241), 240),
                                           (430, 340, 240, (217, 70, 239), 210)])
    _pv = clip_rounded(pv, [0, 0, 455, 349], 40)
    img.paste(_pv, (x, 278), _pv)
    d = ImageDraw.Draw(img)
    d.polygon([(x, 628), (x + 170, 440), (x + 272, 540), (x + 342, 472), (x + 456, 628)], fill=(38, 34, 92, 235))
    d.ellipse([x + 326, 316, x + 392, 382], fill=(255, 214, 10))
    glass(img, [x, 278, x + 456, 628], 40, fill_alpha=18, shadow=False)
    d = ImageDraw.Draw(img)
    d.text((x, 656), 'Original', font=font(False, 23), fill=(90, 100, 140))
    d.text((x, 686), '4.8 MB', font=font(True, 33), fill=BLACK)
    d.text((508, 656), 'Result', font=font(False, 23), fill=(90, 100, 140), anchor='ra')
    d.text((508, 686), '48 KB', font=font(True, 33), fill=(0, 102, 255), anchor='ra')
    # glass segmented control
    glass(img, [x, 756, 508, 830], 37, fill_alpha=95, shadow=False)
    d = ImageDraw.Draw(img)
    for i, lab in enumerate(['20 KB', '50 KB', '100 KB', '200 KB']):
        cx = x + 57 + i * 114
        if i == 1:
            glass(img, [cx - 53, 764, cx + 53, 822], 29, fill_alpha=210, shadow=False)
            d = ImageDraw.Draw(img)
        d.text((cx, 778), lab, font=font(True, 24), fill=BLACK if i == 1 else (90, 100, 140), anchor='ma')
    # glass slider
    glass(img, [x, 878, 508, 896], 9, fill_alpha=110, shadow=False)
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([x, 878, x + 282, 896], 9, fill=(0, 122, 255))
    glass(img, [x + 282 - 26, 861, x + 282 + 26, 913], 26, fill_alpha=200, shadow=True)
    d = ImageDraw.Draw(img)
    d.text((x, 928), 'Smaller file', font=font(False, 21), fill=(90, 100, 140))
    d.text((508, 928), 'Better quality', font=font(False, 21), fill=(90, 100, 140), anchor='ra')
    # liquid blue button
    btn = mesh(456, 88, (0, 122, 255), [(60, 10, 200, (56, 189, 248), 220),
                                        (430, 90, 220, (124, 58, 237), 220)])
    _btn = clip_rounded(btn, [0, 0, 455, 87], 44)
    img.paste(_btn, (x, 982), _btn)
    glass(img, [x, 982, x + 456, 1070], 44, fill_alpha=26, shadow=False)
    d = ImageDraw.Draw(img)
    d.text((280, 1008), 'Reduce & Save', font=font(True, 30), fill=WHITE, anchor='ma')
    d.text((280, 1092), 'Nothing is uploaded. Ever.', font=font(False, 22), fill=(90, 100, 140), anchor='ma')
    return img

# ---- sheet ----
W, H = 2100, 1440
sheet = mesh(W, H, (238, 242, 255), [(150, 80, 620, (191, 219, 254), 220),
                                      (2050, 240, 560, (233, 213, 255), 220),
                                      (500, 1500, 640, (251, 207, 232), 200)])
d = ImageDraw.Draw(sheet)
d.text((90, 64), 'Liquid Glass', font=font(True, 68), fill=BLACK)
d.text((90, 148), 'Dark aur white, dono liquid. Sheeshe jaisi parat, peeche rang behta hua.', font=font(False, 31), fill=(90, 100, 140))
for i, (lab, dk) in enumerate([('White icon', False), ('Dark icon', True)]):
    ly = 300 + i * 430
    sh = Image.new('RGBA', sheet.size, (0, 0, 0, 0))
    ImageDraw.Draw(sh).rounded_rectangle([118, ly + 18, 488, ly + 388], 84, fill=(30, 27, 75, 80))
    sheet.alpha_composite(sh.filter(ImageFilter.GaussianBlur(30)))
    sheet.alpha_composite(liquid_logo(370, dark=dk), (110, ly))
    d = ImageDraw.Draw(sheet)
    d.text((110, ly + 392), lab, font=font(True, 30), fill=BLACK)
sx = 110
for sz in (104, 72, 48):
    sheet.alpha_composite(liquid_logo(sz), (sx, 1190 + (104 - sz)))
    sx += sz + 42
d = ImageDraw.Draw(sheet)
d.text((110, 1330), 'Zyro · Photo & PDF', font=font(True, 36), fill=BLACK)
for i, scr in enumerate([home_dark(), tool_white()]):
    px = 690 + i * 650
    sh = Image.new('RGBA', sheet.size, (0, 0, 0, 0))
    ImageDraw.Draw(sh).rounded_rectangle([px + 10, 232, px + 550, 1372], 86, fill=(30, 27, 75, 90))
    sheet.alpha_composite(sh.filter(ImageFilter.GaussianBlur(36)))
    sheet.alpha_composite(scr, (px, 220))

sheet.convert('RGB').save(os.path.join(OUT, 'liquid-glass-concept.png'))
liquid_logo(1024).save(os.path.join(OUT, 'logo-liquid-white.png'))
liquid_logo(1024, dark=True).save(os.path.join(OUT, 'logo-liquid-dark.png'))
print('done')
