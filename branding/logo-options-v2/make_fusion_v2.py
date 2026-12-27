import os
from PIL import Image, ImageDraw, ImageFilter

SRC = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'make_liquid_glass.py')
code = open(SRC).read()
exec(code[:code.index('# ---- sheet ----')])

def calm_bg(dark):
    w, h = 560, 1160
    if dark:
        bg = mesh(w, h, (10, 12, 30), [(60, 60, 300, (30, 64, 175), 150),
                                       (560, 380, 280, (91, 33, 182), 135),
                                       (160, 1120, 340, (131, 24, 93), 110)])
    else:
        bg = mesh(w, h, (240, 245, 255), [(50, 60, 320, (191, 219, 254), 200),
                                          (560, 320, 280, (233, 213, 255), 190),
                                          (120, 1120, 360, (252, 231, 243), 190)])
    return clip_rounded(bg, [14, 14, w - 15, h - 15], 74)

def tab_icon(d, cx, cy, kind, col):
    if kind == 'tools':
        for dx in (-13, 3):
            for dy in (-13, 3):
                d.rounded_rectangle([cx + dx, cy + dy, cx + dx + 11, cy + dy + 11], 3, fill=col)
    elif kind == 'history':
        d.ellipse([cx - 14, cy - 14, cx + 14, cy + 14], outline=col, width=4)
        d.line([(cx, cy - 8), (cx, cy), (cx + 7, cy + 4)], fill=col, width=4)
    else:
        d.polygon([(cx, cy - 16), (cx + 5, cy - 5), (cx + 16, cy - 4), (cx + 7, cy + 3),
                   (cx + 10, cy + 15), (cx, cy + 8), (cx - 10, cy + 15), (cx - 7, cy + 3),
                   (cx - 16, cy - 4), (cx - 5, cy - 5)], fill=col)

def home_v2():
    img = phone_frame()
    img.alpha_composite(calm_bg(True))
    d = ImageDraw.Draw(img)
    status(d, True)
    x = 52
    img.alpha_composite(liquid_logo(60, dark=True), (x, 116))
    d = ImageDraw.Draw(img)
    d.text((x + 76, 127), 'Zyro', font=font(True, 33), fill=WHITE)
    d.text((x, 212), 'Photo & PDF', font=font(True, 54), fill=WHITE)
    d.text((x, 282), 'Your files never leave this phone.', font=font(False, 25), fill=(203, 213, 255))
    # Google: one calm search, no decoration
    glass(img, [x, 338, 508, 410], 36, fill_alpha=52, shadow=False)
    d = ImageDraw.Draw(img)
    d.ellipse([x + 26, 360, x + 50, 384], outline=(203, 213, 255), width=4)
    d.line([(x + 46, 380), (x + 59, 393)], fill=(203, 213, 255), width=4)
    d.text((x + 74, 355), 'Search tools', font=font(False, 27), fill=(203, 213, 255))
    # Microsoft grid: all five tools, exact spacing, wide fifth tile
    tiles = [('Photo Size', 'Exact KB, form ready', (0, 122, 255), 'photo'),
             ('Passport Photo', 'Print-ready sheet', (175, 82, 222), 'person'),
             ('Image to PDF', 'A4 · Letter · Fit', (255, 45, 85), 'doc'),
             ('PDF to Images', 'Every page', (255, 149, 0), 'grid')]
    ty = 446
    for i, (t, s, c, k) in enumerate(tiles):
        tx = x + (i % 2) * 234
        tyy = ty + (i // 2) * 176
        glass(img, [tx, tyy, tx + 222, tyy + 160], 34, fill_alpha=52)
        chip_icon(img, tx + 20, tyy + 20, 52, c, k)
        d = ImageDraw.Draw(img)
        d.text((tx + 20, tyy + 90), t, font=font(True, 23), fill=WHITE)
        d.text((tx + 20, tyy + 122), s, font=font(False, 19), fill=(195, 205, 242))
    glass(img, [x, 806, 508, 922], 34, fill_alpha=52)
    chip_icon(img, x + 22, 838, 52, (0, 199, 190), 'resize')
    d = ImageDraw.Draw(img)
    d.text((x + 96, 832), 'Resize & Convert', font=font(True, 26), fill=WHITE)
    d.text((x + 96, 868), 'JPG, PNG, WebP', font=font(False, 21), fill=(195, 205, 242))
    d.text((486, 852), '›', font=font(False, 38), fill=(180, 190, 230), anchor='ra')
    # Meta: share lives after the result; here only a quiet privacy line
    d.text((280, 962), 'Offline · No account · No tracking', font=font(False, 22), fill=(180, 190, 230), anchor='ma')
    glass(img, [64, 1050, 496, 1134], 42, fill_alpha=64)
    d = ImageDraw.Draw(img)
    for i, (lab, kind) in enumerate([('Tools', 'tools'), ('History', 'history'), ('Premium', 'star')]):
        cx = 136 + i * 144
        col = WHITE if i == 0 else (185, 195, 235)
        if i == 0:
            glass(img, [cx - 58, 1060, cx + 58, 1124], 32, fill_alpha=76, shadow=False)
            d = ImageDraw.Draw(img)
        tab_icon(d, cx, 1082, kind, col)
        d.text((cx, 1100), lab, font=font(True, 18), fill=col, anchor='ma')
    return img

def tool_v2():
    img = phone_frame()
    img.alpha_composite(calm_bg(False))
    d = ImageDraw.Draw(img)
    status(d, False)
    x = 52
    glass(img, [x, 112, x + 132, 168], 28, fill_alpha=120, shadow=False)
    d = ImageDraw.Draw(img)
    d.text((x + 66, 126), '‹ Tools', font=font(True, 25), fill=(30, 41, 82), anchor='ma')
    # Microsoft command bar: real actions, not dots
    glass(img, [356, 112, 508, 168], 28, fill_alpha=120, shadow=False)
    d = ImageDraw.Draw(img)
    d.text((432, 127), 'Share', font=font(True, 24), fill=(0, 102, 255), anchor='ma')
    d.text((x, 196), 'Photo Size', font=font(True, 54), fill=BLACK)
    pv = mesh(456, 330, (147, 197, 253), [(350, 40, 190, (253, 224, 71), 210),
                                           (40, 320, 250, (99, 102, 241), 220),
                                           (440, 330, 220, (217, 70, 239), 180)])
    _pv = clip_rounded(pv, [0, 0, 455, 329], 40)
    img.paste(_pv, (x, 278), _pv)
    d = ImageDraw.Draw(img)
    d.polygon([(x, 608), (x + 170, 430), (x + 272, 528), (x + 342, 464), (x + 456, 608)], fill=(38, 34, 92, 235))
    d.ellipse([x + 326, 316, x + 392, 382], fill=(255, 214, 10))
    glass(img, [x, 278, x + 456, 608], 40, fill_alpha=14, shadow=False)
    # result card: the answer, first
    glass(img, [x, 640, 508, 756], 34, fill_alpha=130)
    d = ImageDraw.Draw(img)
    d.text((x + 28, 664), 'Original', font=font(False, 22), fill=(90, 100, 140))
    d.text((x + 28, 694), '4.8 MB', font=font(True, 32), fill=BLACK)
    d.text((280, 682), '→', font=font(False, 36), fill=(150, 160, 200), anchor='ma')
    d.text((480, 664), 'Result', font=font(False, 22), fill=(90, 100, 140), anchor='ra')
    d.text((480, 694), '48 KB', font=font(True, 32), fill=(0, 102, 255), anchor='ra')
    glass(img, [x, 788, 508, 862], 37, fill_alpha=105, shadow=False)
    d = ImageDraw.Draw(img)
    for i, lab in enumerate(['20 KB', '50 KB', '100 KB', '200 KB']):
        cx = x + 57 + i * 114
        if i == 1:
            glass(img, [cx - 53, 796, cx + 53, 854], 29, fill_alpha=220, shadow=False)
            d = ImageDraw.Draw(img)
        d.text((cx, 810), lab, font=font(True, 24), fill=BLACK if i == 1 else (90, 100, 140), anchor='ma')
    glass(img, [x, 904, 508, 922], 9, fill_alpha=120, shadow=False)
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([x, 904, x + 282, 922], 9, fill=(0, 122, 255))
    glass(img, [x + 282 - 26, 887, x + 282 + 26, 939], 26, fill_alpha=215, shadow=True)
    d = ImageDraw.Draw(img)
    d.text((x, 952), 'Smaller file', font=font(False, 21), fill=(90, 100, 140))
    d.text((508, 952), 'Better quality', font=font(False, 21), fill=(90, 100, 140), anchor='ra')
    # Apple: one calm, solid primary action
    d.rounded_rectangle([x, 1002, 508, 1086], 42, fill=(0, 122, 255))
    d.text((280, 1028), 'Reduce & Save', font=font(True, 30), fill=WHITE, anchor='ma')
    d.text((280, 1106), 'Nothing is uploaded. Ever.', font=font(False, 21), fill=(90, 100, 140), anchor='ma')
    return img

W, H = 2100, 1440
sheet = mesh(W, H, (240, 244, 255), [(150, 80, 620, (191, 219, 254), 200),
                                      (2050, 240, 560, (233, 213, 255), 200),
                                      (500, 1500, 640, (251, 207, 232), 180)])
d = ImageDraw.Draw(sheet)
d.text((90, 58), 'Chaaron ki tanqeed ke baad', font=font(True, 60), fill=BLACK)
d.text((90, 140), 'Kam rang, zyada saans. Har cheez apni jagah, koi cheez bila wajah nahi.', font=font(False, 30), fill=(90, 100, 140))
sh = Image.new('RGBA', sheet.size, (0, 0, 0, 0))
ImageDraw.Draw(sh).rounded_rectangle([118, 268, 488, 638], 84, fill=(30, 27, 75, 80))
sheet.alpha_composite(sh.filter(ImageFilter.GaussianBlur(30)))
sheet.alpha_composite(liquid_logo(370), (110, 250))
d = ImageDraw.Draw(sheet)
d.text((110, 648), 'Zyro · Photo & PDF', font=font(True, 36), fill=BLACK)
fixes = [('Apple', 'Rang halka, khali jagah zyada', (20, 20, 26)),
         ('Google', 'Search saaf, label seedha', (0, 122, 255)),
         ('Meta', 'Share result ke baad, pehle nahi', (175, 82, 222)),
         ('Microsoft', 'Paanchon tools, ek grid, asal button', (255, 45, 85))]
ry = 730
for name, desc, c in fixes:
    glass(sheet, [100, ry, 560, ry + 108], 30, fill_alpha=130, shadow=False)
    d = ImageDraw.Draw(sheet)
    d.ellipse([132, ry + 34, 172, ry + 74], fill=c)
    d.text((196, ry + 20), name, font=font(True, 30), fill=BLACK)
    d.text((196, ry + 58), desc, font=font(False, 22), fill=(90, 100, 140))
    ry += 128
for i, scr in enumerate([home_v2(), tool_v2()]):
    px = 690 + i * 650
    sh = Image.new('RGBA', sheet.size, (0, 0, 0, 0))
    ImageDraw.Draw(sh).rounded_rectangle([px + 10, 232, px + 550, 1372], 86, fill=(30, 27, 75, 90))
    sheet.alpha_composite(sh.filter(ImageFilter.GaussianBlur(36)))
    sheet.alpha_composite(scr, (px, 220))
sheet.convert('RGB').save(os.path.join(OUT, 'four-companies-fusion-v2.png'))
print('done')
