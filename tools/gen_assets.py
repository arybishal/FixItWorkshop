#!/usr/bin/env python3
"""Generate sound effects (wav) and launcher icon (png) for Fix-It Workshop."""
import math, struct, wave
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).parent.parent
RAW = ROOT / "app/src/main/res/raw"
RAW.mkdir(parents=True, exist_ok=True)
SR = 22050

def write_wav(name, samples):
    samples = [max(-1.0, min(1.0, s)) for s in samples]
    with wave.open(str(RAW / name), "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
        w.writeframes(b"".join(struct.pack("<h", int(s * 32000)) for s in samples))
    print(name, len(samples))

def tone(freq, dur, vol=0.6, slide=0.0, decay=6.0):
    n = int(SR * dur); out = []
    phase = 0.0
    for i in range(n):
        t = i / SR
        f = freq + slide * t
        phase += 2 * math.pi * f / SR
        out.append(math.sin(phase) * vol * math.exp(-decay * t))
    return out

def mix(*tracks):
    n = max(len(t) for t in tracks)
    out = [0.0] * n
    for t in tracks:
        for i, s in enumerate(t):
            out[i] += s
    return out

def delay(samples, sec):
    return [0.0] * int(SR * sec) + samples

# UI click
write_wav("click.wav", tone(900, 0.07, 0.35, decay=30))
# Screw pop out: quick pitch-up blip + ratchet clicks
ratchet = []
for k in range(5):
    ratchet = mix(ratchet, delay(tone(2400 - k * 200, 0.03, 0.25, decay=60), k * 0.035))
write_wav("screw.wav", mix(tone(500, 0.16, 0.5, slide=1400, decay=10), ratchet))
# Screw lands in box/tray
write_wav("land.wav", mix(tone(700, 0.1, 0.45, slide=-300, decay=18),
                          tone(1400, 0.06, 0.2, decay=30)))
# Box full: happy two-note chime
write_wav("boxfull.wav", mix(tone(880, 0.22, 0.45, decay=8),
                             delay(tone(1318, 0.3, 0.45, decay=8), 0.09)))
# Part falls: low thud
write_wav("fall.wav", mix(tone(110, 0.35, 0.8, slide=-50, decay=9),
                          tone(65, 0.4, 0.6, decay=7)))
# Covered screw denied buzz
write_wav("denied.wav", tone(180, 0.16, 0.4, decay=8))
# Booster sparkle
spark = []
for k, f in enumerate([1046, 1318, 1568, 2093]):
    spark = mix(spark, delay(tone(f, 0.18, 0.35, decay=10), k * 0.06))
write_wav("booster.wav", spark)
# Win arpeggio
win = []
for k, f in enumerate([523, 659, 784, 1046, 1318]):
    win = mix(win, delay(tone(f, 0.45, 0.45, decay=5), k * 0.11))
write_wav("win.wav", win)
# Fail descending
fail = []
for k, f in enumerate([392, 330, 262]):
    fail = mix(fail, delay(tone(f, 0.35, 0.45, decay=5), k * 0.16))
write_wav("fail.wav", fail)

# ---------------- Icon: 3D-ish screw over a wooden plank, no text ----------------
S = 1024
img = Image.new("RGB", (S, S), (38, 92, 96))  # teal workshop wall
d = ImageDraw.Draw(img, "RGBA")
# pegboard dots
for gx in range(64, S, 96):
    for gy in range(64, S, 96):
        d.ellipse([gx - 10, gy - 10, gx + 10, gy + 10], fill=(30, 74, 78))
# wooden plank (isometric-ish, with thickness)
d.polygon([(110, 700), (914, 700), (914, 800), (110, 800)], fill=(169, 111, 53))   # front face
d.polygon([(110, 700), (210, 610), (1014 - 100, 610), (914, 700)], fill=(201, 138, 75))  # top face
for i, y in enumerate(range(716, 796, 22)):  # wood grain
    d.line([(130, y), (894, y + (8 if i % 2 else -6))], fill=(140, 90, 42), width=7)
# big screw: shaft going into plank
cx, cy = 512, 470
d.polygon([(cx - 52, cy + 90), (cx + 52, cy + 90), (cx + 20, cy + 235), (cx - 20, cy + 235)],
          fill=(150, 158, 170))
for k in range(4):  # thread ridges
    y = cy + 115 + k * 32
    w = 58 - k * 8
    d.polygon([(cx - w, y), (cx + w, y - 16), (cx + w, y + 8), (cx - w, y + 24)],
              fill=(110, 118, 132))
# screw head (red, with shading)
d.ellipse([cx - 235, cy - 150, cx + 235, cy + 150], fill=(176, 44, 40))          # rim/shadow side
d.ellipse([cx - 235, cy - 185, cx + 235, cy + 115], fill=(226, 59, 59))          # top face
d.ellipse([cx - 185, cy - 160, cx + 60, cy - 40], fill=(255, 255, 255, 70))      # highlight
# cross slot
d.rounded_rectangle([cx - 150, cy - 62, cx + 150, cy - 8], radius=26, fill=(96, 26, 24))
d.rounded_rectangle([cx - 27, cy - 158, cx + 27, cy + 88], radius=26, fill=(96, 26, 24))
# small screws in corners of plank
for (sx, sy, col) in [(215, 660, (46, 125, 224)), (810, 660, (53, 181, 88))]:
    d.ellipse([sx - 52, sy - 34, sx + 52, sy + 34], fill=tuple(max(0, c - 50) for c in col))
    d.ellipse([sx - 52, sy - 44, sx + 52, sy + 24], fill=col)
    d.line([(sx - 34, sy - 10), (sx + 34, sy - 10)], fill=(40, 40, 40), width=13)
    d.line([(sx, sy - 34), (sx, sy + 14)], fill=(40, 40, 40), width=13)

for name, size in [("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)]:
    out = ROOT / f"app/src/main/res/mipmap-{name}"
    out.mkdir(parents=True, exist_ok=True)
    img.resize((size, size), Image.LANCZOS).save(out / "ic_launcher.png")
    print("icon", name, size)
img.resize((512, 512), Image.LANCZOS).save(ROOT / "icon-preview.png")
print("done")
