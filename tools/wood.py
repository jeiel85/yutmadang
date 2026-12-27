"""Carves everything that is not drawn by hand: the boards of the buttons (nearly white wood with worn paint, coloured in the game), the beam at the top, and the name of the game, cut from planks and painted.
Everything is worked out: year rings from a warped distance, facets from a coarse height that a low sun lights, paint that is gone where edges stand out.

python tools/wood.py [boards|logo]
"""
import sys
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFont
from scipy.ndimage import binary_dilation, distance_transform_edt, gaussian_filter, map_coordinates
ROOT = Path(__file__).resolve().parent.parent; OUT = ROOT / "assets/gfx"; OUT.mkdir(parents=True, exist_ok=True); rng = np.random.default_rng(8)

def noise(h, w, s): a = gaussian_filter(rng.standard_normal((h, w)), s, mode="wrap"); return a / a.std()
def grain(h, w, fine=1.0, upright=False):
    """Wood seen along the plank: long lines that bend round a knot or two. -1 to 1."""
    if upright: return grain(w, h, fine).T
    y, x = np.mgrid[0:h, 0:w].astype(float); v = y + noise(h, w, (18, 90)) * 9 + noise(h, w, (5, 40)) * 1.6
    for _ in range(max(1, h * w // 260000)): kx, ky = rng.uniform(0, w), rng.uniform(h * .15, h * .85); d = np.hypot((x - kx) / 2.6, y - ky); v += np.sign(y - ky) * 26 * np.exp(-(d / 30) ** 2)
    lines = np.sin(v * .62 * fine) * .5 + np.sin(v * 1.9 * fine + noise(h, w, (3, 60))) * .3; fibre = noise(h, w, (.7, 14)) * .28; return np.clip(lines + fibre, -1.4, 1.4)
def lit(height, sun=(-.55, -.75), strong=1.0):
    """How bright a place is under a low sun from the upper left. 0 is level ground."""
    gy, gx = np.gradient(height); return np.clip(-(gx * -sun[0] * -1 + gy * -sun[1] * -1) * strong, -1, 1)
def facets(h, w, size=26):
    """The flat cuts of a knife: each place takes the slope of the nearest of many points."""
    n = max(6, h * w // (size * size)); at = np.stack([rng.uniform(0, h, n), rng.uniform(0, w, n)], 1); from scipy.spatial import cKDTree; y, x = np.mgrid[0:h, 0:w]; _, k = cKDTree(at).query(np.stack([y.ravel() + noise(h, w, 6).ravel() * 1.2, x.ravel() * .62 + noise(h, w, 6).ravel() * 1.2], 1) * [1, 1]); tone = rng.normal(0, 1, n); return gaussian_filter(tone[k].reshape(h, w), .8)
def corner(w, h, r): im = Image.new("L", (w * 2, h * 2), 0); ImageDraw.Draw(im).rounded_rectangle((0, 0, w * 2 - 1, h * 2 - 1), r * 2, fill=255); return np.asarray(im.resize((w, h), Image.LANCZOS)) / 255
def save(rgb, a, name): Image.fromarray(np.dstack([rgb.clip(0, 255), np.clip(a, 0, 1) * 255]).astype(np.uint8), "RGBA").save(OUT / f"{name}.png", optimize=True); print(name, (OUT / f"{name}.png").stat().st_size // 1024, "KB")

def board(name, w, h, r, pegs=True):
    """A painted board, a little crooked, its edge cut by hand; bare wood shows at the rim. White paint: the game colours it."""
    y, x = np.mgrid[0:h, 0:w].astype(float); m = corner(w - 12, h - 12, r); a = np.zeros((h, w)); a[6:-6, 6:-6] = m; sy = noise(h, w, 22) * 2.2; sx = noise(h, w, 22) * 2.2; a = map_coordinates(a, [y + sy, x + sx], order=1); d = distance_transform_edt(a > .5)
    g = grain(h, w); f = facets(h, w, 34); up = np.minimum(d, 11) * 1.15 + gaussian_filter(f, 2) * .9 + g * .35; light = lit(gaussian_filter(up, 1.1), strong=.85)
    paint = 246 + g * 6 + f * 3.2; worn = np.clip((9 + noise(h, w, 7) * 4.5 + g * 3 - d) / 4, 0, 1); worn = np.maximum(worn, np.clip((noise(h, w, (4, 26)) + g * .55 - 2.35) * 2.2, 0, 1) * .8)
    rgb = paint[..., None] * np.array([1, 1, 1.0]) * (1 - worn[..., None]) + (np.array([236, 206, 160.]) + g[..., None] * 18) * worn[..., None]; rgb = rgb * (1 + .30 * np.minimum(light, 0) + 0 * light)[..., None] + np.maximum(light, 0)[..., None] * 26; rgb *= np.clip(.74 + d / 9, 0, 1)[..., None]
    if pegs:
        for px, py in ((26, h / 2), (w - 26, h / 2)) if h < 260 else ((34, 34), (w - 34, 34), (34, h - 34), (w - 34, h - 34)): q = np.hypot(x - px, y - py); rgb = np.where((q < 9)[..., None], np.array([170, 132, 92.]) * (1 + .3 * np.clip((py - y + px - x) / 14, -1, 1))[..., None], rgb); rgb *= (1 - .45 * np.exp(-((q - 10) / 2.2) ** 2))[..., None]
    save(rgb, a, name)
def beam():
    w, h = 1080, 260; g = grain(h, w); f = facets(h, w, 44); y = np.mgrid[0:h, 0:w][0]; d = h - y + noise(h, w, 26)[-1] * 1.5; light = lit(gaussian_filter(f * 1.1 + g * .5 + np.minimum(d, 10), 1.2), strong=.7); rgb = np.full((h, w, 3), 250.) + (g * 9 + f * 5)[..., None]; rgb *= (1 + .28 * light)[..., None]; rgb *= np.clip(.55 + d / 14, 0, 1)[..., None]; save(rgb, np.clip(d - 2, 0, 1), "band")
def logo():
    """The name in thick letters sawn from planks, each painted in its own colour and worn, on a dark board's shadow."""
    w, h = 1500, 760; im = Image.new("RGBA", (w, h), (0, 0, 0, 0)); inks = [(196, 66, 42), (226, 164, 48), (66, 132, 96)]
    for ch, cx, cy, turn, ink, size in (("윷", 300, 392, 7, inks[0], 520), ("마", 770, 356, -4, inks[1], 500), ("당", 1210, 400, 5, inks[2], 500)):
        n = 640; font = ImageFont.truetype(str(ROOT / "assets/fonts/title.ttf"), size); q = Image.new("L", (n, n), 0); b = font.getbbox(ch); ImageDraw.Draw(q).text(((n - b[0] - b[2]) / 2, (n - b[1] - b[3]) / 2), ch, 255, font); y, x = np.mgrid[0:n, 0:n].astype(float); a = map_coordinates(np.asarray(q).astype(float) / 255, [y + noise(n, n, 16) * 2.6, x + noise(n, n, 16) * 2.6], order=1); m = binary_dilation(a > .5, iterations=5); d = distance_transform_edt(m)
        g = grain(n, n, .8, upright=ch == "마"); f = facets(n, n, 40); light = lit(gaussian_filter(np.minimum(d, 20) * 1.25 + f * 1.3 + g * .55, 1.5), strong=.75); worn = np.clip((9 + noise(n, n, 9) * 6 + g * 4 - d) / 5, 0, 1); worn = np.maximum(worn, np.clip((noise(n, n, (5, 30)) + g * .5 - 2.0) * 2, 0, 1)); bare = np.array([206, 158, 100.]) + g[..., None] * 24
        rgb = (np.array(ink, float) + (g * 9 + f * 7)[..., None]) * (1 - worn[..., None]) + bare * worn[..., None]; rgb = rgb * (1 + .55 * np.minimum(light, 0))[..., None] + (np.maximum(light, 0) * 74)[..., None]
        # The side of the plank below the face, sawn wood in shadow.
        deep = 34; body = m.copy()
        for k in range(1, deep): body |= np.roll(np.roll(m, k, 0), k // 5, 1)
        side = np.array([112, 74, 44.]) + (grain(n, n, 1.6, upright=True) * 16)[..., None]; low = distance_transform_edt(body); side *= np.clip(.55 + low / 16, .55, 1)[..., None]; face = np.clip(d, 0, 1)[..., None]; rgb = np.where(m[..., None], rgb * face + side * (1 - face), side); al = gaussian_filter(body.astype(float), .7); piece = Image.fromarray(np.dstack([rgb.clip(0, 255), al * 255]).astype(np.uint8), "RGBA").rotate(turn, Image.BICUBIC)
        sh = Image.fromarray(np.dstack([np.zeros((n, n, 3)) + [42, 26, 16], gaussian_filter(np.asarray(piece.split()[3]).astype(float), 9) * .62]).astype(np.uint8), "RGBA"); im.alpha_composite(sh, (max(0, cx - n // 2 + 14), max(0, cy - n // 2 + 24))); im.alpha_composite(piece, (max(0, cx - n // 2), max(0, cy - n // 2)))
    im = im.crop(im.getbbox()); im.thumbnail((1200, 640), Image.LANCZOS); im.save(OUT / "logo.png", optimize=True); print("logo", im.size, (OUT / "logo.png").stat().st_size // 1024, "KB")

if __name__ == "__main__":
    only = sys.argv[1:]
    if not only or "boards" in only: board("bar", 640, 150, 22); board("slab", 640, 800, 34); beam()
    if not only or "logo" in only: logo()
