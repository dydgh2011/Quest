"""Import the hero evolution sprites into the app.

Reads hero_evolution_front/hero_lv*.png (10 files, sorted by level), crops every
image with the SAME box (so the character doesn't jump between tiers) and writes
app/src/main/res/drawable-nodpi/hero_tier_01.png … hero_tier_10.png at 1x.

Tier n is used for Lv (n-1)*10 … n*10-1 (tier 1 = Lv1–9, tier 10 = Lv90–99).
To replace art: drop new hero_lv*.png files in hero_evolution_front/ and run
    python tools/sprites/import_hero.py
"""
import glob
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
sys.path.insert(0, HERE)
import pngutil as P  # noqa: E402

src = sorted(glob.glob(os.path.join(ROOT, 'hero_evolution_front', 'hero_lv*.png')))
assert len(src) == 10, f'expected 10 sprites, found {len(src)}'
imgs = [P.read(f) for f in src]

x0 = y0 = 10 ** 9
x1 = y1 = -1
for w, h, px in imgs:
    for y in range(h):
        for x in range(w):
            if px[y][x][3] > 0:
                x0, x1, y0, y1 = min(x0, x), max(x1, x), min(y0, y), max(y1, y)

out_dir = os.path.join(ROOT, 'app', 'src', 'main', 'res', 'drawable-nodpi')
os.makedirs(out_dir, exist_ok=True)
for i, (f, (w, h, px)) in enumerate(zip(src, imgs), 1):
    crop = [row[x0:x1 + 1] for row in px[y0:y1 + 1]]
    P.write(os.path.join(out_dir, f'hero_tier_{i:02d}.png'), x1 - x0 + 1, y1 - y0 + 1, crop)
    print(f'tier {i:2d} <- {os.path.basename(f)}')
print('size', x1 - x0 + 1, 'x', y1 - y0 + 1)
