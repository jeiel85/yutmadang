"""Turns the pictures in art/ into the game's resources.

python tools/art.py [--preview sheet.png]
The sticks and the pieces were drawn on one plain colour: that colour is taken away (see-through), the picture is cut to the thing itself and made small.
The mat is only made small.
"""
import sys
from pathlib import Path
import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent; ART = ROOT / "art"; RES = ROOT / "app/src/main/res/drawable-nodpi"
RES.mkdir(parents=True, exist_ok=True)

def cut(name, size, square=False):
    """The thing of a picture without the plain colour around it: see-through where the colour is the ground's, with the ground's tint taken out of the soft edge."""
    rgb = np.asarray(Image.open(ART / f"{name}.png").convert("RGB")).astype(np.float32)
    edge = np.concatenate([rgb[:12].reshape(-1, 3), rgb[-12:].reshape(-1, 3), rgb[:, :12].reshape(-1, 3), rgb[:, -12:].reshape(-1, 3)]); ground = np.median(edge, axis=0)
    far = np.sqrt(((rgb - ground) ** 2).sum(axis=2)); a = np.clip((far - 16) / 28, 0, 1); a = a * a * (3 - 2 * a)
    clear = np.clip((rgb - (1 - a[..., None]) * ground) / np.maximum(a[..., None], .05), 0, 255)
    ys, xs = np.where(a > .04); x0, x1, y0, y1 = xs.min(), xs.max() + 1, ys.min(), ys.max() + 1
    if square:  # a round piece keeps its middle in the middle
        half = max(x1 - x0, y1 - y0) // 2 + 4; cx, cy = (x0 + x1) // 2, (y0 + y1) // 2; x0, x1, y0, y1 = cx - half, cx + half, cy - half, cy + half
    im = Image.fromarray(np.dstack([clear, a * 255]).astype(np.uint8), "RGBA").crop((int(x0), int(y0), int(x1), int(y1)))
    im = im.resize((size, size) if square else (round(im.width * size / im.height), size), Image.LANCZOS)
    out = RES / f"{name.replace('-', '_')}.webp"; im.save(out, "WEBP", quality=90, method=6)
    print(f"{name}: ground #{int(ground[0]):02X}{int(ground[1]):02X}{int(ground[2]):02X}, {im.size}, {out.stat().st_size // 1024} KB"); return im

made = [cut("stick-flat", 420), cut("stick-round", 420), cut("token-gam", 220, True), cut("token-jjok", 220, True)]
mat = Image.open(ART / "mat.png").convert("RGB").resize((640, 640), Image.LANCZOS); mat.save(RES / "mat.webp", "WEBP", quality=78, method=6)
print("mat:", mat.size, (RES / "mat.webp").stat().st_size // 1024, "KB")

# The title: the yard at dusk. The sticks that were drawn in the air are taken out of the sky (on the title the menu's own sticks fall): each is a slanting box, filled anew from the sky around it.
yard = np.asarray(Image.open(ART / "title.png").convert("RGB")).astype(np.float32); ys, xs = np.mgrid[0:yard.shape[0], 0:yard.shape[1]]
# (`wall` is where a house stands beside the second of them: nothing is taken from it.)
for cx, cy, half, wide, slant, wall in ((195, 383, 128, 34, 40.8, 0), (199, 592, 120, 30, -37, 100), (812, 370, 124, 30, -51, 0), (850, 554, 134, 34, -43.4, 0)):
    c, s = np.cos(np.radians(slant)), np.sin(np.radians(slant)); u = (xs - cx) * c + (ys - cy) * s; v = -(xs - cx) * s + (ys - cy) * c
    box = (abs(u) < half + 9) & (abs(v) < wide + 9) & (xs >= wall); y0, y1, x0, x1 = ys[box].min() - 2, ys[box].max() + 3, max(xs[box].min() - 2, wall), xs[box].max() + 3
    part = yard[y0:y1, x0:x1].copy(); hole = box[y0:y1, x0:x1]
    # (Begun with what is straight above and below, then let settle until every point is the mean of its neighbours.)
    for x in range(part.shape[1]):
        rows = np.where(hole[:, x])[0]
        if len(rows): a, b = rows[0] - 1, rows[-1] + 1; k = ((rows - a) / (b - a))[:, None]; part[rows, x] = part[a, x] * (1 - k) + part[b, x] * k
    for n in range(500):
        big = np.pad(part, ((1, 1), (1, 1), (0, 0)), mode="edge"); part[hole] = ((big[:-2, 1:-1] + big[2:, 1:-1] + big[1:-1, :-2] + big[1:-1, 2:]) / 4)[hole]
    yard[y0:y1, x0:x1][hole] = (part + np.random.default_rng(1).normal(0, 1.2, part.shape))[hole]
out = RES / "title.webp"; Image.fromarray(yard.clip(0, 255).astype(np.uint8)).save(out, "WEBP", quality=84, method=6); print("title:", out.stat().st_size // 1024, "KB; foot", yard[1530, 500].round())
if "--preview" in sys.argv:
    # Everything laid on the mat and on a dark ground, to see the cut edges.
    sheet = Image.new("RGB", (1280, 640), "#2A2A2A"); sheet.paste(mat, (0, 0))
    for left in (30, 670):
        x = left
        for im in made: sheet.paste(im, (x, 100), im); x += im.width + 24
    sheet.save(sys.argv[sys.argv.index("--preview") + 1])
