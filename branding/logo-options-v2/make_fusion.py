import os
from PIL import Image, ImageDraw, ImageFilter

SRC = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'make_liquid_glass.py')
code = open(SRC).read()
exec(code[:code.index('# ---- sheet ----')])

def fusion_home():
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
    d.text((x, 212), 'Photo & PDF', font=font(True, 54), fill=WHITE)
    d.text((x, 282), 'Liquid. Private. Yours.', font=font(False, 26), fill=(203, 213, 255))
    # Google: search pill with dynamic-color dots
    glass(img, [x, 336, 508, 412], 38, fill_alpha=120, shadow=False)
    d = ImageDraw.Draw(img)
    d.ellipse([x + 26, 360, x + 50, 384], outline=(90, 100, 140), width=4)
    d.line([(x + 46, 380), (x + 59, 393)], fill=(90, 100, 140), width=4)
    d.text((x + 74, 356), 'Search tools', font=font(False, 27), fill=(90, 100, 140))
    for i, c in enumerate([(0, 122, 255), (255, 45, 85), (255, 204, 0), (175, 82, 222)]):
        cx = 408 + i * 26
        d.ellipse([cx - 8, 366, cx + 8, 382], fill=c)
    # Meta: gradient share hero with avatar stack
    hero = mesh(456, 168, (0, 122, 255), [(40, 0, 220, (56, 189, 248), 230),
                                          (300, 170, 260, (147, 51, 234), 240),
                                          (470, 20, 200, (255, 45, 85), 230)])
    _h = clip_rounded(hero, [0, 0, 455, 167], 38)
    img.paste(_h, (x, 436), _h)
    glass(img, [x, 436, x + 456, 604], 38, fill_alpha=22, shadow=False)
    d = ImageDraw.Draw(img)
    d.text((x + 30, 464), 'Share in one tap', font=font(True, 32), fill=WHITE)
    d.text((x + 30, 506), 'Result seedha WhatsApp par', font=font(False, 23), fill=(226, 236, 255))
    for i, c in enumerate([(255, 204, 0), (255, 45, 85), (175, 82, 222), (56, 189, 248)]):
        cx = x + 52 + i * 44
        d.ellipse([cx - 24, 540, cx + 24, 588], fill=c, outline=WHITE, width=3)
        d.ellipse([cx - 8, 552, cx + 8, 568], fill=WHITE)
        d.pieslice([cx - 14, 566, cx + 14, 594], 180, 360, fill=WHITE)
    glass(img, [372, 536, 486, 592], 28, fill_alpha=110, shadow=False)
    d = ImageDraw.Draw(img)
    d.text((429, 551), 'Share', font=font(True, 23), fill=WHITE, anchor='ma')
    # Microsoft: precise 2x2 acrylic grid
    tiles = [('Photo Size', 'Exact KB', (0, 122, 255), 'photo'),
             ('Passport', 'Print sheet', (175, 82, 222), 'person'),
             ('Image to PDF', 'A4 · Letter', (255, 45, 85), 'doc'),
             ('PDF to Images', 'Every page', (255, 149, 0), 'grid')]
    ty = 632
    for i, (t, s, c, k) in enumerate(tiles):
        tx = x + (i % 2) * 234
        tyy = ty + (i // 2) * 168
        glass(img, [tx, tyy, tx + 222, tyy + 154], 34, fill_alpha=46)
        chip_icon(img, tx + 20, tyy + 20, 52, c, k)
        d = ImageDraw.Draw(img)
        d.text((tx + 20, tyy + 88), t, font=font(True, 24), fill=WHITE)
        d.text((tx + 20, tyy + 118), s, font=font(False, 20), fill=(190, 200, 240))
    # Apple: floating glass tab bar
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

def fusion_tool():
    img = tool_white()
    d = ImageDraw.Draw(img)
    # Microsoft command bar dots + Meta share pill in header
    glass(img, [352, 112, 508, 168], 28, fill_alpha=110, shadow=False)
    d = ImageDraw.Draw(img)
    for i, c in enumerate([(0, 122, 255), (255, 45, 85), (255, 204, 0)]):
        cx = 392 + i * 42
        d.ellipse([cx - 9, 131, cx + 9, 149], fill=c)
    return img

W, H = 2100, 1440
sheet = mesh(W, H, (238, 242, 255), [(150, 80, 620, (191, 219, 254), 220),
                                      (2050, 240, 560, (233, 213, 255), 220),
                                      (500, 1500, 640, (251, 207, 232), 200)])
d = ImageDraw.Draw(sheet)
d.text((90, 58), 'Chaaron mil kar banayein to', font=font(True, 62), fill=BLACK)
d.text((90, 140), 'Apple ka sheesha, Google ki samajh, Meta ka rang, Microsoft ki tartib.', font=font(False, 30), fill=(90, 100, 140))
sh = Image.new('RGBA', sheet.size, (0, 0, 0, 0))
ImageDraw.Draw(sh).rounded_rectangle([118, 268, 488, 638], 84, fill=(30, 27, 75, 80))
sheet.alpha_composite(sh.filter(ImageFilter.GaussianBlur(30)))
sheet.alpha_composite(liquid_logo(370), (110, 250))
d = ImageDraw.Draw(sheet)
d.text((110, 648), 'Zyro · Photo & PDF', font=font(True, 36), fill=BLACK)
rows = [('Apple', 'Liquid Glass, safai, privacy', (20, 20, 26)),
        ('Google', 'Search, dynamic rang, saaf label', (0, 122, 255)),
        ('Meta', 'Gradient, gol dostana shape, share', (175, 82, 222)),
        ('Microsoft', 'Grid, acrylic depth, kaam ki tartib', (255, 45, 85))]
ry = 730
for name, desc, c in rows:
    glass(sheet, [100, ry, 560, ry + 108], 30, fill_alpha=120, shadow=False)
    d = ImageDraw.Draw(sheet)
    d.ellipse([132, ry + 34, 172, ry + 74], fill=c)
    d.text((196, ry + 20), name, font=font(True, 30), fill=BLACK)
    d.text((196, ry + 58), desc, font=font(False, 23), fill=(90, 100, 140))
    ry += 128
for i, scr in enumerate([fusion_home(), fusion_tool()]):
    px = 690 + i * 650
    sh = Image.new('RGBA', sheet.size, (0, 0, 0, 0))
    ImageDraw.Draw(sh).rounded_rectangle([px + 10, 232, px + 550, 1372], 86, fill=(30, 27, 75, 90))
    sheet.alpha_composite(sh.filter(ImageFilter.GaussianBlur(36)))
    sheet.alpha_composite(scr, (px, 220))
sheet.convert('RGB').save(os.path.join(OUT, 'four-companies-fusion.png'))
print('done')
