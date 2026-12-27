from PIL import Image, ImageDraw, ImageFont, ImageFilter
import os

OUT = os.path.dirname(os.path.abspath(__file__))
FB = '/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf'
FR = '/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf'
def font(bold, size):
    return ImageFont.truetype(FB if bold else FR, size)

BLACK = (29, 29, 31); GRAY = (110, 110, 115); LGRAY = (245, 245, 247)
BLUE = (0, 122, 255); VIOLET = (175, 82, 222); PINK = (255, 45, 85)
ORANGE = (255, 149, 0); TEAL = (90, 200, 250); WHITE = (255, 255, 255)

def lerp(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))

def vgrad(w, h, c1, c2):
    img = Image.new('RGB', (w, h))
    d = ImageDraw.Draw(img)
    for y in range(h):
        d.line([(0, y), (w, y)], fill=lerp(c1, c2, y / max(h - 1, 1)))
    return img

def apple_logo(size, dark=False):
    """Apple-style mark: one quiet glyph. A page whose fold is a mountain,
    a single sun dot. White icon, blue-to-violet glyph (or black icon)."""
    S = size
    img = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    bg = (0, 0, 0, 255) if dark else (255, 255, 255, 255)
    d.rounded_rectangle([0, 0, S - 1, S - 1], int(S * 0.225), fill=bg)
    # page outline
    x0, y0, x1, y1 = S * 0.30, S * 0.20, S * 0.70, S * 0.80
    lw = max(3, int(S * 0.045))
    page_col = WHITE if dark else BLACK
    # page body
    d.rounded_rectangle([x0, y0, x1, y1], int(S * 0.05), outline=page_col, width=lw)
    # folded corner: one quiet diagonal, nothing more
    fx, fy2 = S * 0.575, S * 0.325
    d.polygon([(fx, y0 - lw), (x1 + lw, y0 - lw), (x1 + lw, fy2)], fill=bg)
    d.line([(fx, y0), (x1, fy2)], fill=page_col, width=lw)
    d.line([(fx, y0), (fx, fy2)], fill=page_col, width=max(2, lw // 2))
    d.line([(fx, fy2), (x1, fy2)], fill=page_col, width=max(2, lw // 2))
    # sun
    r = S * 0.045
    cx, cy = S * 0.42, S * 0.40
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=ORANGE)
    # mountain = the photo, gradient filled
    mm = Image.new('L', (S, S), 0)
    ImageDraw.Draw(mm).polygon([(S * 0.355, S * 0.72), (S * 0.475, S * 0.545),
                                (S * 0.545, S * 0.635), (S * 0.595, S * 0.575),
                                (S * 0.655, S * 0.72)], fill=255)
    img.paste(vgrad(S, S, TEAL, VIOLET).convert('RGBA'), (0, 0), mm)
    return img

def shadow(base, box, radius, blur=28, alpha=70):
    sh = Image.new('RGBA', base.size, (0, 0, 0, 0))
    ImageDraw.Draw(sh).rounded_rectangle(box, radius, fill=(0, 0, 0, alpha))
    base.alpha_composite(sh.filter(ImageFilter.GaussianBlur(blur)))

def phone(w=560, h=1160):
    img = Image.new('RGBA', (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([0, 0, w - 1, h - 1], 84, fill=(17, 17, 19, 255))
    d.rounded_rectangle([14, 14, w - 15, h - 15], 72, fill=(255, 255, 255, 255))
    # dynamic island
    d.rounded_rectangle([w // 2 - 78, 34, w // 2 + 78, 72], 19, fill=(0, 0, 0, 255))
    d.text((52, 40), '9:41', font=font(True, 27), fill=BLACK)
    d.text((w - 52, 42), '5G', font=font(True, 23), fill=BLACK, anchor='ra')
    return img

def icon_chip(d, x, y, s, color, kind):
    d.rounded_rectangle([x, y, x + s, y + s], int(s * 0.28), fill=color)
    cx, cy = x + s / 2, y + s / 2
    if kind == 'photo':
        d.ellipse([cx - 13, cy - 16, cx + 3, cy], fill=WHITE)
        d.polygon([(x + 10, y + s - 11), (cx - 2, cy + 4), (cx + 9, cy + 13), (x + s - 10, y + s - 11)], fill=WHITE)
    elif kind == 'person':
        d.ellipse([cx - 9, cy - 17, cx + 9, cy + 1], fill=WHITE)
        d.pieslice([cx - 16, cy - 2, cx + 16, cy + 30], 180, 360, fill=WHITE)
    elif kind == 'doc':
        d.rounded_rectangle([cx - 11, cy - 17, cx + 11, cy + 17], 4, fill=WHITE)
        for i, yy in enumerate((-8, 0, 8)):
            d.line([(cx - 6, cy + yy), (cx + 6, cy + yy)], fill=color, width=3)
    elif kind == 'grid':
        for dx in (-13, 3):
            for dy in (-13, 3):
                d.rounded_rectangle([cx + dx, cy + dy, cx + dx + 11, cy + dy + 11], 3, fill=WHITE)
    elif kind == 'resize':
        d.line([(cx - 14, cy + 14), (cx + 14, cy - 14)], fill=WHITE, width=5)
        d.polygon([(cx + 14, cy - 14), (cx + 2, cy - 13), (cx + 13, cy - 2)], fill=WHITE)
        d.polygon([(cx - 14, cy + 14), (cx - 2, cy + 13), (cx - 13, cy + 2)], fill=WHITE)

def home_screen():
    img = phone()
    d = ImageDraw.Draw(img)
    x = 52
    d.text((x, 128), 'Photo & PDF', font=font(True, 52), fill=BLACK)
    d.text((x, 196), 'Beautifully simple. Completely private.', font=font(False, 24), fill=GRAY)
    # search
    d.rounded_rectangle([x, 248, 508, 312], 32, fill=LGRAY)
    d.ellipse([x + 22, 268, x + 44, 290], outline=GRAY, width=4)
    d.line([(x + 40, 286), (x + 52, 298)], fill=GRAY, width=4)
    d.text((x + 66, 264), 'Search', font=font(False, 27), fill=GRAY)
    # hero card
    hero = vgrad(456, 210, (10, 132, 255), (94, 92, 230)).convert('RGBA')
    hm = Image.new('L', (456, 210), 0)
    ImageDraw.Draw(hm).rounded_rectangle([0, 0, 455, 209], 36, fill=255)
    img.paste(hero, (x, 340), hm)
    d = ImageDraw.Draw(img)
    d.text((x + 30, 372), 'Your files never', font=font(True, 34), fill=WHITE)
    d.text((x + 30, 414), 'leave this phone.', font=font(True, 34), fill=WHITE)
    d.text((x + 30, 468), 'Offline  ·  No account  ·  No tracking', font=font(False, 22), fill=(225, 232, 255))
    # grouped list
    rows = [('Photo Size', 'Exact KB for any form', BLUE, 'photo'),
            ('Passport Photo', 'Print-ready sheet', VIOLET, 'person'),
            ('Image to PDF', 'A4, Letter or fit', PINK, 'doc'),
            ('PDF to Images', 'Every page, beautifully', ORANGE, 'grid'),
            ('Resize & Convert', 'JPG, PNG, WebP', (0, 199, 190), 'resize')]
    ly = 592
    d.rounded_rectangle([x, ly, 508, ly + len(rows) * 92], 32, fill=LGRAY)
    for i, (t, s, c, k) in enumerate(rows):
        ry = ly + i * 92
        icon_chip(d, x + 22, ry + 20, 52, c, k)
        d.text((x + 94, ry + 18), t, font=font(True, 27), fill=BLACK)
        d.text((x + 94, ry + 52), s, font=font(False, 21), fill=GRAY)
        d.text((486, ry + 30), '›', font=font(False, 36), fill=(190, 190, 198), anchor='ra')
        if i < len(rows) - 1:
            d.line([(x + 94, ry + 92), (508, ry + 92)], fill=(226, 226, 232), width=2)
    # tab bar
    d.rounded_rectangle([70, 1062, 490, 1132], 35, fill=(250, 250, 252))
    d.rounded_rectangle([70, 1062, 490, 1132], 35, outline=(228, 228, 234), width=2)
    for i, (lab, col) in enumerate([('Tools', BLUE), ('History', GRAY), ('Premium', GRAY)]):
        cx = 140 + i * 140
        d.ellipse([cx - 11, 1078, cx + 11, 1100], fill=col)
        d.text((cx, 1104), lab, font=font(True, 19), fill=col, anchor='ma')
    return img

def tool_screen():
    img = phone()
    d = ImageDraw.Draw(img)
    x = 52
    d.text((x, 122), '‹  Tools', font=font(False, 28), fill=BLUE)
    d.text((x, 168), 'Photo Size', font=font(True, 52), fill=BLACK)
    # photo preview
    pv = vgrad(456, 360, (100, 210, 255), (94, 92, 230)).convert('RGBA')
    pm = Image.new('L', (456, 360), 0)
    ImageDraw.Draw(pm).rounded_rectangle([0, 0, 455, 359], 36, fill=255)
    img.paste(pv, (x, 248), pm)
    d = ImageDraw.Draw(img)
    d.ellipse([x + 330, 292, x + 396, 358], fill=(255, 214, 10))
    d.polygon([(x, 608), (x + 170, 420), (x + 270, 520), (x + 340, 455), (x + 456, 608)], fill=(38, 34, 92))
    # clip bottom corners of preview
    d.rounded_rectangle([x, 248, x + 456, 608], 36, outline=(230, 230, 236), width=2)
    d.text((x, 636), 'Original', font=font(False, 23), fill=GRAY)
    d.text((x, 666), '4.8 MB', font=font(True, 32), fill=BLACK)
    d.text((508, 636), 'Result', font=font(False, 23), fill=GRAY, anchor='ra')
    d.text((508, 666), '48 KB', font=font(True, 32), fill=BLUE, anchor='ra')
    # segmented control
    d.rounded_rectangle([x, 738, 508, 806], 34, fill=LGRAY)
    for i, lab in enumerate(['20 KB', '50 KB', '100 KB', '200 KB']):
        cx = x + 57 + i * 114
        if i == 1:
            d.rounded_rectangle([cx - 52, 746, cx + 52, 798], 26, fill=WHITE)
            d.rounded_rectangle([cx - 52, 746, cx + 52, 798], 26, outline=(222, 222, 230), width=2)
        d.text((cx, 758), lab, font=font(True, 24), fill=BLACK if i == 1 else GRAY, anchor='ma')
    # slider
    d.rounded_rectangle([x, 862, 508, 872], 5, fill=(226, 226, 232))
    d.rounded_rectangle([x, 862, x + 282, 872], 5, fill=BLUE)
    d.ellipse([x + 282 - 21, 846, x + 282 + 21, 888], fill=WHITE, outline=(215, 215, 224), width=2)
    d.text((x, 900), 'Smaller file', font=font(False, 21), fill=GRAY)
    d.text((508, 900), 'Better quality', font=font(False, 21), fill=GRAY, anchor='ra')
    # button
    d.rounded_rectangle([x, 962, 508, 1042], 40, fill=BLUE)
    d.text((280, 986), 'Reduce & Save', font=font(True, 30), fill=WHITE, anchor='ma')
    d.text((280, 1068), 'Nothing is uploaded. Ever.', font=font(False, 22), fill=GRAY, anchor='ma')
    return img

# ---- compose sheet ----
W, H = 2100, 1420
sheet = Image.new('RGBA', (W, H), (251, 251, 253, 255))
d = ImageDraw.Draw(sheet)
d.text((90, 70), 'If Apple made this app', font=font(True, 64), fill=BLACK)
d.text((90, 152), 'One quiet symbol. Lots of white space. Nothing decorative.', font=font(False, 32), fill=GRAY)

shadow(sheet, [110, 300, 530, 720], 96, blur=34, alpha=55)
sheet.alpha_composite(apple_logo(420), (110, 300))
shadow(sheet, [110, 790, 330, 1010], 50, blur=22, alpha=55)
sheet.alpha_composite(apple_logo(220, dark=True), (110, 790))
d = ImageDraw.Draw(sheet)
d.text((370, 856), 'Dark icon', font=font(True, 32), fill=BLACK)
d.text((370, 900), 'Same mark,', font=font(False, 28), fill=GRAY)
d.text((370, 938), 'black glass.', font=font(False, 28), fill=GRAY)
sx = 110
for sz in (120, 84, 56):
    sheet.alpha_composite(apple_logo(sz), (sx, 1080 + (120 - sz)))
    sx += sz + 48
d = ImageDraw.Draw(sheet)
d.text((110, 1240), 'Zyro', font=font(True, 44), fill=BLACK)
d.text((110, 1300), 'Photo & PDF', font=font(False, 32), fill=GRAY)

for i, scr in enumerate([home_screen(), tool_screen()]):
    px = 700 + i * 640
    shadow(sheet, [px + 8, 210, px + 552, 1358], 84, blur=36, alpha=70)
    sheet.alpha_composite(scr, (px, 200))

sheet.convert('RGB').save(os.path.join(OUT, 'apple-style-concept.png'))
apple_logo(1024).save(os.path.join(OUT, 'logo-apple-style.png'))
apple_logo(1024, dark=True).save(os.path.join(OUT, 'logo-apple-style-dark.png'))
print('done')
