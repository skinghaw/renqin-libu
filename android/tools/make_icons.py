from PIL import Image, ImageDraw, ImageFont, ImageFilter
import os, math

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, 'res')

def font(size, bold=True):
    paths = [
        '/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf',
        '/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf',
    ]
    for p in paths:
        if os.path.exists(p):
            return ImageFont.truetype(p, size)
    return ImageFont.load_default()

def draw_icon(size=1024, round_bg=False, foreground=False):
    S = size
    img = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    if not foreground:
        # rounded / circular warm background
        if round_bg:
            d.ellipse([0, 0, S-1, S-1], fill='#F7EAD3')
        else:
            r = int(S * 0.225)
            d.rounded_rectangle([0, 0, S-1, S-1], radius=r, fill='#F7EAD3')
        # soft vignette ring
        d.rounded_rectangle([int(S*.025)]*2 + [int(S*.975)]*2, radius=int(S*.21), outline=(255,255,255,120), width=max(2,int(S*.008)))
        # decorative faint circles
        d.ellipse([int(S*.68), int(S*.05), int(S*.98), int(S*.35)], fill=(255,255,255,70))
        d.ellipse([int(S*.02), int(S*.67), int(S*.28), int(S*.93)], fill=(224,178,120,55))

    # For adaptive foreground, keep content inside safe zone (about 62% of canvas)
    scale = 0.70 if foreground else 0.86
    W = int(S * scale)
    ox = (S - W) // 2
    oy = (S - W) // 2 + int(S * (0.01 if foreground else 0.0))

    # shadow layer
    shadow = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    sd = ImageDraw.Draw(shadow)
    pad = int(W*.07)
    # notebook body coordinates in local W space
    nx0, ny0, nx1, ny1 = int(W*.12), int(W*.13), int(W*.88), int(W*.91)
    sd.rounded_rectangle([ox+nx0+int(W*.018), oy+ny0+int(W*.03), ox+nx1+int(W*.018), oy+ny1+int(W*.03)], radius=int(W*.085), fill=(92,51,29,85))
    shadow = shadow.filter(ImageFilter.GaussianBlur(max(3, int(W*.028))))
    img.alpha_composite(shadow)

    d = ImageDraw.Draw(img)
    # back cover (orange leather / dark amber)
    cover_margin = int(W*.028)
    d.rounded_rectangle([ox+nx0-cover_margin, oy+ny0-cover_margin, ox+nx1+cover_margin, oy+ny1+cover_margin], radius=int(W*.10), fill='#C8693F')
    # paper
    d.rounded_rectangle([ox+nx0, oy+ny0, ox+nx1, oy+ny1], radius=int(W*.065), fill='#FFFDF7')
    # spine shading
    d.rounded_rectangle([ox+nx0, oy+ny0, ox+nx0+int(W*.045), oy+ny1], radius=int(W*.045), fill='#F1E5D1')
    # ruled lines
    line_x0 = ox+nx0+int(W*.105)
    line_x1 = ox+nx1-int(W*.065)
    for i, ly in enumerate([0.285, 0.365, 0.445, 0.525, 0.605, 0.685, 0.765]):
        y = oy + int(W*ly)
        d.line([line_x0, y, line_x1, y], fill='#D9E4EE', width=max(2, int(W*.009)))
    # top margin line
    d.line([ox+nx0+int(W*.07), oy+int(W*.225), ox+nx1-int(W*.06), oy+int(W*.225)], fill='#E9B7A0', width=max(2, int(W*.010)))
    # spiral rings at top
    ring_y = oy + ny0
    n_rings = 7
    for i in range(n_rings):
        cx = ox + nx0 + int(W * (0.14 + i * 0.12))
        rw, rh = int(W*.032), int(W*.070)
        # ring as arc over top edge
        d.arc([cx-rw, ring_y-rh, cx+rw, ring_y+rh], start=190, end=350, fill='#7A4A2B', width=max(3, int(W*.018)))
        d.ellipse([cx-int(W*.022), ring_y-int(W*.024), cx+int(W*.022), ring_y+int(W*.012)], fill='#F7EAD3')
        d.arc([cx-rw, ring_y-rh, cx+rw, ring_y+rh], start=180, end=360, fill='#7A4A2B', width=max(3, int(W*.018)))
    # circle badge (orange-red) with white ¥
    cx = ox + int(W*.665)
    cy = oy + int(W*.665)
    rad = int(W*.185)
    # subtle white ring behind circle so it sits on paper
    d.ellipse([cx-rad-int(W*.022), cy-rad-int(W*.022), cx+rad+int(W*.022), cy+rad+int(W*.022)], fill=(255,253,247,255))
    d.ellipse([cx-rad, cy-rad, cx+rad, cy+rad], fill='#D9542F')
    # highlight arc
    d.arc([cx-rad+int(W*.02), cy-rad+int(W*.02), cx+rad-int(W*.02), cy+rad-int(W*.02)], start=200, end=320, fill='#F07B54', width=max(2, int(W*.014)))
    # yen sign
    f = font(int(rad*1.30), bold=True)
    bbox = d.textbbox((0,0), '¥', font=f)
    tw, th = bbox[2]-bbox[0], bbox[3]-bbox[1]
    d.text((cx - tw/2 - bbox[0], cy - th/2 - bbox[1] - int(rad*.03)), '¥', font=f, fill='#FFFFFF')
    return img

base = draw_icon(1024, round_bg=False, foreground=False)
base_round = draw_icon(1024, round_bg=True, foreground=False)
fg = draw_icon(1024, foreground=True)

for folder, px, im in [('mipmap-mdpi',48,base),('mipmap-hdpi',72,base),('mipmap-xhdpi',96,base),('mipmap-xxhdpi',144,base),('mipmap-xxxhdpi',192,base)]:
    p=os.path.join(RES,folder); os.makedirs(p, exist_ok=True)
    im.resize((px,px), Image.LANCZOS).save(os.path.join(p,'ic_launcher.png'))
    base_round.resize((px,px), Image.LANCZOS).save(os.path.join(p,'ic_launcher_round.png'))
    # adaptive foreground at 108dp: mdpi 108, hdpi 162, xhdpi 216, xxhdpi 324, xxxhdpi 432
    fpx = px*108//48
    fg.resize((fpx,fpx), Image.LANCZOS).save(os.path.join(p,'ic_launcher_foreground.png'))

# Play-store style preview
os.makedirs(os.path.join(ROOT,'tools','preview'), exist_ok=True)
base.save(os.path.join(ROOT,'tools','preview','icon_1024.png'))
print('icons generated')
