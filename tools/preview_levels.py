#!/usr/bin/env python3
"""Software-render each level (isometric painter) for a visual layout audit.
Approximates the GL scene: parts sorted by z, top/side faces for depth,
screws as coloured discs with symbols, boxes row + tray."""
import math
from PIL import Image, ImageDraw, ImageFont

COLORS = {"RED": (226,59,59), "BLUE": (46,125,224), "GREEN": (53,181,88),
          "AMBER": (242,164,19), "PURPLE": (139,79,216), "TEAL": (18,181,165)}
SYMBOLS = {"RED": "★", "BLUE": "●", "GREEN": "▲", "AMBER": "■", "PURPLE": "◆", "TEAL": "♥"}

levels = []
cur = None
for line in open("build/levels.txt"):
    t = line.split()
    if t[0] == "LEVEL":
        cur = {"n": int(t[1]), "name": " ".join(t[2:]), "parts": [], "screws": [], "queue": []}
        levels.append(cur)
    elif t[0] == "PART":
        cur["parts"].append(dict(id=int(t[1]), name=t[2], x=float(t[3]), y=float(t[4]),
            z=float(t[5]), w=float(t[6]), h=float(t[7]), d=float(t[8]), rot=float(t[9]),
            worn=int(t[10]), restored=int(t[11]), core=t[12] == "true", shape=t[13]))
    elif t[0] == "SCREW":
        cur["screws"].append(dict(id=int(t[1]), part=int(t[2]), x=float(t[3]),
            y=float(t[4]), z=float(t[5]), color=t[6]))
    elif t[0] == "QUEUE":
        cur["queue"] = t[1].split(",")

def rgb(c, f=1.0):
    return tuple(min(255, int(((c >> s) & 0xFF) * f)) for s in (16, 8, 0))

W, H = 460, 760
montage = Image.new("RGB", (W * 5, H * 2), (20, 20, 20))
try:
    font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 22)
    font_s = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 15)
except Exception:
    font = font_s = ImageFont.load_default()

for li, level in enumerate(levels):
    img = Image.new("RGB", (W, H), (46, 95, 99))
    d = ImageDraw.Draw(img, "RGBA")
    # scene coords x[-2.85,2.85] y[-4.35,4.35] -> px; slight camera offset for depth
    def px(x, y, z=0.0):
        return ((x + 2.85) / 5.7 * W + z * 13, (4.35 - y) / 8.7 * H - z * 9)
    scale = W / 5.7
    # pegboard dots
    for gx in range(20, W, 42):
        for gy in range(20, H, 42):
            d.ellipse([gx-3, gy-3, gx+3, gy+3], fill=(38, 78, 82))
    # bench
    bx0, by0 = px(-3.4, -2.55); bx1, by1 = px(3.4, -2.9)
    d.rectangle([bx0, by0, bx1, by1], fill=(169, 111, 53))
    # boxes (first two of queue)
    for i, cname in enumerate(level["queue"][:2]):
        cx = (i - 0.5) * 1.5
        x0, y0 = px(cx - 0.64, 3.42 + 0.46, 0.55); x1, y1 = px(cx + 0.64, 3.42 - 0.46, 0.55)
        d.rounded_rectangle([x0, y0, x1, y1], 8, fill=COLORS[cname],
                            outline=tuple(int(v*0.6) for v in COLORS[cname]), width=4)
        d.text(((x0+x1)/2, (y0+y1)/2), SYMBOLS[cname], fill="white", font=font, anchor="mm")
    # tray
    tx0, ty0 = px(-2.1, -3.3, 0.5); tx1, ty1 = px(2.1, -3.85, 0.5)
    d.rounded_rectangle([tx0, ty0, tx1, ty1], 8, fill=(107, 79, 53))
    for i in range(5):
        sx, sy = px((i - 2) * 0.74, -3.58, 0.55)
        d.ellipse([sx-16, sy-16, sx+16, sy+16], outline=(70, 50, 32), width=3)
    # parts back-to-front with depth faces
    for p in sorted(level["parts"], key=lambda p: p["z"]):
        cx, cy = px(p["x"], p["y"], p["z"])
        hw, hh = p["w"] / 2 * scale, p["h"] / 2 * scale
        dep = p["d"] * 16
        base = rgb(p["worn"])
        if p["shape"] == "SPHERE":
            d.ellipse([cx-hw, cy-hh, cx+hw, cy+hh], fill=base,
                      outline=rgb(p["worn"], 0.6), width=3)
            continue
        if p["shape"] == "CYLINDER_Y":
            d.rounded_rectangle([cx-hw, cy-hh, cx+hw, cy+hh], max(1,int(min(hw,hh))-1),
                                fill=base, outline=rgb(p["worn"], 0.6), width=3)
            continue
        corners = [(-hw, -hh), (hw, -hh), (hw, hh), (-hw, hh)]
        a = math.radians(-p["rot"])
        def rot(pt):
            return (cx + pt[0]*math.cos(a) - pt[1]*math.sin(a),
                    cy + pt[0]*math.sin(a) + pt[1]*math.cos(a))
        front = [rot(c) for c in corners]
        back = [(x + dep, y - dep * 0.7) for x, y in front]
        # top + right side faces
        d.polygon([front[0], front[1], back[1], back[0]], fill=rgb(p["worn"], 1.18))
        d.polygon([front[1], front[2], back[2], back[1]], fill=rgb(p["worn"], 0.72))
        d.polygon(front, fill=base, outline=rgb(p["worn"], 0.55), width=2)
    # screws
    for s in sorted(level["screws"], key=lambda s: s["z"]):
        sx, sy = px(s["x"], s["y"], s["z"])
        r = 0.175 * scale
        d.ellipse([sx-r, sy-r*0.92+3, sx+r, sy+r*0.92+3], fill=tuple(int(v*0.55) for v in COLORS[s["color"]]))
        d.ellipse([sx-r, sy-r*0.92, sx+r, sy+r*0.92], fill=COLORS[s["color"]],
                  outline=(40, 40, 40), width=2)
        d.line([sx-r*0.6, sy, sx+r*0.6, sy], fill=(50, 50, 50), width=4)
        d.line([sx, sy-r*0.55, sx, sy+r*0.55], fill=(50, 50, 50), width=4)
        d.text((sx, sy), SYMBOLS[s["color"]], fill="white", font=font_s, anchor="mm")
    d.rectangle([0, 0, W, 34], fill=(0, 0, 0, 140))
    d.text((10, 6), f"L{level['n']} {level['name']}  ({len(level['screws'])} screws)",
           fill="white", font=font_s)
    montage.paste(img, ((li % 5) * W, (li // 5) * H))

montage.save("build/levels-preview.png")
print("saved build/levels-preview.png", montage.size)
