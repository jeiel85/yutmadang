"""Makes every sound and the music of the game (assets/sound/*.ogg). Nothing is recorded or taken from elsewhere: sticks that clack on matting, wooden hooves, brass coins, and a village band (hourglass drum, barrel drum, small gong, twelve-stringed zither, bamboo flute) are worked out here.

python tools/sound.py [name ...]     (needs numpy, scipy and ffmpeg)
"""
import subprocess, sys
from pathlib import Path
import numpy as np
from scipy.signal import butter, sosfilt, fftconvolve
R = 44100; OUT = Path(__file__).resolve().parent.parent / "assets/sound"; rng = np.random.default_rng(3)

def t(s): return np.arange(int(R * s)) / R
def noise(s): return rng.standard_normal(int(R * s))
def band(x, lo, hi, order=2):
    lo = max(lo, 20); hi = min(hi, R / 2 - 200); return sosfilt(butter(order, [lo, hi], "band", fs=R, output="sos"), x)
def low(x, f, order=2): return sosfilt(butter(order, f, "low", fs=R, output="sos"), x)
def high(x, f, order=2): return sosfilt(butter(order, f, "high", fs=R, output="sos"), x)
def decay(s, k, attack=.001): x = t(s); return np.exp(-k * x) * np.minimum(1, x / attack)
def mix(*parts):
    """(when, sound, how loud) laid over one another."""
    n = max(int(R * a) + len(x) for a, x, _ in parts); out = np.zeros(n)
    for a, x, g in parts: i = int(R * a); out[i:i + len(x)] += x * g
    return out
def room(x, s=.5, wet=.25, tone=3500):
    ir = low(noise(s) * np.exp(-6.5 / s * t(s)), tone); ir /= np.sqrt((ir ** 2).sum()); return mix((0, x, 1), (.012, fftconvolve(x, ir), wet))
def grains(s, count, lo, hi, k, shape=lambda u: 1):
    """Many tiny clicks: thick at first, then thinning out."""
    out = np.zeros(int(R * s))
    for _ in range(count):
        u = rng.random() ** 1.8; at = int(u * s * R * .9); f = rng.uniform(lo, hi); d = rng.uniform(.01, .05); g = np.sin(2 * np.pi * f * t(d) + rng.random() * 6) * decay(d, k / d, .0004) * rng.uniform(.3, 1) * shape(u); end = min(len(out), at + len(g)); out[at:end] += g[:end - at]
    return out
def boom(f0, f1, s, k): x = t(s); f = f1 + (f0 - f1) * np.exp(-x * 14); return np.sin(2 * np.pi * np.cumsum(f) / R) * decay(s, k, .003)
def pluck(f, s, bright=.5, damp=.996):
    """A string, plucked (Karplus and Strong)."""
    n = int(R / f); buf = low(rng.uniform(-1, 1, n), 800 + bright * 7000); out = np.empty(int(R * s)); prev = 0.0
    whole = len(out) // n + 1; line = buf.copy(); parts = []
    for _ in range(whole): parts.append(line); line = damp * .5 * (line + np.roll(line, 1))
    return np.concatenate(parts)[:len(out)] * np.minimum(1, t(s)[:len(out)] / .001)
def bar(f, s, k=7): x = t(s); return (np.sin(2 * np.pi * f * x) * np.exp(-k * x) + .35 * np.sin(2 * np.pi * f * 3.93 * x) * np.exp(-k * 3 * x) + .1 * np.sin(2 * np.pi * f * 9.2 * x) * np.exp(-k * 7 * x)) * np.minimum(1, x / .0015)
def hz(n): return 440 * 2 ** ((n - 69) / 12)

def save(name, x, peak=.85, loop=False, quality=4):
    x = np.asarray(x, float); x = x / max(1e-9, np.abs(x).max()) * peak
    if not loop: n = min(len(x), 900); x[-n:] *= np.linspace(1, 0, n)
    raw = (np.clip(np.tanh(x * 1.05), -1, 1) * 32000).astype("<i2").tobytes(); path = OUT / f"{name}.ogg"
    subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-f", "s16le", "-ar", str(R), "-ac", "1", "-i", "-", "-c:a", "libvorbis", "-q:a", str(quality), "-map_metadata", "-1", str(path)], input=raw, check=True)
    print(f"{name:10} {len(x) / R:5.2f} s {path.stat().st_size // 1024:4} KB")

def bell(f, s=1.0, hard=.6): x = t(s); return (np.sin(2 * np.pi * f * x) * np.exp(-3.6 * x) + hard * .45 * np.sin(2 * np.pi * f * 2.76 * x) * np.exp(-8 * x) + hard * .3 * np.sin(2 * np.pi * f * 5.4 * x) * np.exp(-19 * x)) * np.minimum(1, x / .001) * np.minimum(1, (s - x) / .02).clip(0, 1)
def smack(hard=1.0, deep=1.0):
    """Something flat dropped on wood: the crack, the air under it, the wood."""
    s = .24; return mix((0, high(noise(.02), 2600) * decay(.02, 190, .0002), 1.1 * hard), (0, band(noise(.07), 700, 3600) * decay(.07, 60, .0004), .9), (.001, boom(210 * deep, 84 * deep, s, 24), .9), (.004, bar(330 * deep, .12, 34), .35))
def wood(f=900, s=.12, k=38, hollow=.5): x = t(s); return mix((0, np.sin(2 * np.pi * f * x) * np.exp(-k * x) + hollow * np.sin(2 * np.pi * f * 1.47 * x) * np.exp(-k * 1.6 * x) + .3 * np.sin(2 * np.pi * f * 2.9 * x) * np.exp(-k * 3 * x), 1), (0, band(noise(.012), 1500, 7000) * decay(.012, 260, .0002), .6))
def clack(f=1.0): return mix((0, wood(1150 * f, .14, 34), .8), (.003, wood(760 * f, .16, 30), .6), (.0, low(noise(.09), 900) * decay(.09, 50, .001), .5))
def left(g=1.0): """The deep skin of the hourglass drum."""; return mix((0, boom(150 * g, 88 * g, .34, 11), 1), (0, low(noise(.05), 700) * decay(.05, 70, .001), .4))
def right(s=.12, k=36): """Its thin skin, hit with a bamboo stick."""; return mix((0, band(noise(s), 900, 5200) * decay(s, k, .0004), .8), (0, boom(520, 410, s, 34), .5))
def drum(g=1.0): return mix((0, boom(120 * g, 62 * g, .55, 7.5), 1.1), (0, low(noise(.08), 1200) * decay(.08, 44, .001), .5))
def gong(f=1180, s=.5, k=9):
    """The small brass gong: bright, a little out of tune with itself, its pitch falling."""
    x = t(s); p = 2 * np.pi * np.cumsum(f * (1 + .018 * np.exp(-x * 22))) / R; return sum(a * np.sin(r * p + r) * np.exp(-k * d * x) for r, a, d in ((1, 1, 1), (1.505, .7, 1.3), (2.01, .6, 1.5), (2.66, .5, 1.9), (3.42, .35, 2.4), (4.5, .3, 3.2))) * np.minimum(1, x / .0008)
def big_gong(s=3.0): x = t(s); return sum(a * np.sin(2 * np.pi * f * x * (1 + .004 * np.exp(-x * 2))) * np.exp(-d * x) for f, a, d in ((98, 1, .9), (147, .6, 1.2), (201, .5, 1.6), (262, .3, 2.2), (333, .22, 3))) * np.minimum(1, x / .006)
def zither(n, s=1.4, bend=0.0, sway=.0):
    """A silk string over a bridge; the left hand presses it: the tone starts `bend` half-tones off and sways."""
    y = pluck(hz(n), s, .42, .9968); x = t(s)
    if bend or sway: at = np.cumsum(2 ** ((bend * np.exp(-x * 16) + sway * np.sin(2 * np.pi * 5.2 * x) * np.minimum(1, np.maximum(0, x - .14) / .2)) / 12)); y = np.interp(at, np.arange(len(y)), y, right=0)
    return low(y, 5200) * np.exp(-1.1 * x)
def flute(n, s, up=0.0, soft=1.0):
    """A bamboo flute: breath, and a sway that grows with the tone."""
    x = t(s); f = hz(n) * 2 ** ((up * -np.exp(-x * 13) + .32 * np.minimum(1, np.maximum(0, x - .22) / .3) * np.sin(2 * np.pi * 5 * x)) / 12); p = 2 * np.pi * np.cumsum(f) / R; y = np.sin(p) + .32 * np.sin(2 * p) + .14 * np.sin(3 * p) + .05 * np.sin(5 * p); return (y + band(noise(s), hz(n) * .9, hz(n) * 3) * .10) * np.minimum(1, x / .05) * np.minimum(1, (s - x) / .07).clip(0, 1) * soft
def coin(f=1.0, s=.34): x = t(s); return (np.sin(2 * np.pi * 2480 * f * x) * np.exp(-13 * x) + .6 * np.sin(2 * np.pi * 3710 * f * x) * np.exp(-17 * x) + .4 * np.sin(2 * np.pi * 5920 * f * x) * np.exp(-26 * x)) * np.minimum(1, x / .0006)
def whoosh(s, lo, hi): x = np.linspace(0, 1, int(R * s)); return (band(noise(s), lo, hi)) * np.sin(np.pi * x) ** 1.6
def reed(f, s): x = t(s); p = 2 * np.pi * f * x; return band(np.tanh(3 * (np.sin(p) + .6 * np.sin(2 * p + .5))), 500, 3200) * np.minimum(1, x / .012) * np.minimum(1, (s - x) / .03).clip(0, 1)

S = {}
S["throw"] = lambda: (mix((0, whoosh(.42, 500, 2600), .8), *[(.02 + .05 * k + .01 * (k % 2), clack(1.1 + .1 * k), .22) for k in range(3)]), .6)
S["clack"] = lambda: (mix((0, clack(), 1), (.045, clack(1.25), .35), (.08, clack(.9), .16)), .8)
S["roll"] = lambda: (mix(*[(k * .055, clack(1 + .08 * (k * 7 % 5)), .3) for k in range(5)]), .4)
S["do"] = lambda: (mix((0, left(1.1), .9), (0, right(), .5), (.02, zither(64, .8), .7)), .7)
S["yut"] = lambda: (room(mix((0, drum(), 1.2), (0, gong(1180, .7, 5), .5), (.11, gong(1180, .3, 12), .35), (.17, gong(1250, .9, 4), .55), (.17, drum(1.1), 1), *[(.17 + .05 * k, zither(n, 1.2), .35) for k, n in enumerate((69, 74, 76, 81))]), .5, .2), 1.0)
S["out"] = lambda: (mix((0, clack(.7), .6), (.12, reed(196, .16), .5), (.30, reed(147, .34), .6)), .6)
S["hop"] = lambda: (mix((0, wood(620, .1, 44, .7), .9), (.022, wood(540, .08, 50, .7), .35)), .55)
S["coin"] = lambda: (mix((0, coin(.8), .7)), .45)
S["pay"] = lambda: (mix((0, coin(1.0), .7), (.045, coin(1.18), .7), (.0, wood(420, .1, 40), .5)), .7)
S["big"] = lambda: (room(mix(*[(k * .035, coin(.8 + .12 * (k * 3 % 7)), .4) for k in range(9)], (0, drum(1.2), .9)), .3, .15), .85)
S["double"] = lambda: (room(mix((0, gong(980, .6, 6), .5), (0, left(.8), .9), (.07, zither(69, .8), .5), (.13, zither(76, 1.0), .6)), .4, .2), .8)
S["extra"] = lambda: (room(mix((0, gong(1180, .25, 12), .4), (.1, gong(1180, .25, 12), .4), (.2, gong(1320, .7, 5), .5), (.2, zither(76, 1), .5), (.26, zither(81, 1.1), .5)), .4, .2), .8)
S["stack"] = lambda: (mix((0, wood(480, .14, 28, .8), .9), (.09, wood(600, .14, 28, .8), .9), (.09, left(1.2), .5)), .7)
S["caught"] = lambda: (room(mix((0, smack(1.3, .8), 1), (0, drum(1.1), .9), (.05, reed(520, .07), .3), (.13, reed(390, .07), .3), (.2, reed(280, .2), .35), (.1, gong(1180, .6, 6), .4)), .3, .15), .95)
S["goblin"] = lambda: (mix((0, wood(300, .1, 30, .9), .6), (.11, wood(250, .1, 30, .9), .5)), .35)
S["sent"] = lambda: (mix((0, smack(1.1, .7), .9), (.03, np.sin(2 * np.pi * np.cumsum(900 - 640 * t(.4) / .4) / R) * decay(.4, 4, .01), .45), (.42, wood(380, .14, 26), .6)), .8)
S["home"] = lambda: (room(mix(*[(k * .08, zither(n, 1.5), .5) for k, n in enumerate((62, 64, 69, 71, 74, 76, 81))], (0, drum(), .9), (.24, drum(1.15), .8), (.48, gong(1180, .9, 4), .5), (.48, drum(), 1)), .6, .22), .95)
S["ferry"] = lambda: (mix((0, whoosh(.5, 250, 1400), .8), *[(.06 + k * .1, np.sin(2 * np.pi * np.cumsum(260 + 500 * t(.07) / .07) / R) * decay(.07, 30, .004), .35) for k in range(4)]), .6)
S["build"] = lambda: (room(mix((0, smack(1.2, .7), .9), (.13, wood(520, .14, 30), .8), (.26, wood(620, .14, 30), .9), (.39, smack(1.3, .9), 1), (.39, zither(74, 1), .5)), .3, .15), .9)
S["enough"] = lambda: (room(mix(*[(a, flute(n, d, .8), .4) for a, n, d in ((0, 74, .16), (.16, 76, .16), (.32, 81, .7))], (0, drum(), .8), (.16, right(), .5), (.32, drum(1.1), 1), (.32, gong(1180, .8, 4), .4)), .5, .22), .9)
S["won"] = lambda: (room(mix(*[(k * .11, right(), .5 + .06 * k) for k in range(5)], *[(k * .22, drum(1 + .06 * k), .8) for k in range(3)], (.55, drum(.9), 1.3), (.55, gong(1180, 1.2, 3), .5), (.55, big_gong(2.2), .7), *[(.0 + .11 * k, zither(n, 1.4), .45) for k, n in enumerate((69, 71, 74, 76, 78, 81))], (.55, flute(81, 1.0, 1), .3), (.55, flute(76, 1.0, 1), .2)), .7, .22), .95)
S["lost"] = lambda: (room(mix((0, big_gong(2.6), .9), *[(a, zither(n, 1.6, 1.0, .5), .6) for a, n in ((0, 69), (.34, 66), (.68, 64), (1.02, 57))]), .8, .28), .8)
S["over"] = lambda: (room(mix(*[(a, zither(n, 1.6, .5, .3), .5) for a, n in ((0, 57), (.14, 64), (.28, 69), (.42, 71), (.56, 74), (.84, 76))], (.84, left(.9), .7)), .8, .25), .8)
S["part"] = lambda: (mix((0, wood(700, .12, 34), .7), (.08, zither(76, .8), .6), (.15, zither(81, 1), .6)), .7)
S["wrong"] = lambda: (mix((0, wood(240, .14, 26, .9), .9), (.1, wood(200, .16, 24, .9), .8)), .55)
S["button"] = lambda: (mix((0, wood(820, .08, 52), .9)), .5)
S["tick"] = lambda: (wood(1200, .07, 60, .3), .45)

def band_(slow):
    """The village band. The yard: jajinmori, twelve quick beats a bar in four groups of three, zither over drums, the flute joins in the second half. The village: the same scale in slow gutgeori, zither and flute almost alone. Scale: D E G A B (from A)."""
    global rng; rng = np.random.default_rng(4 if slow else 9); beat = 60 / (150 if slow else 318); bars = 8 if slow else 16; total = int(R * beat * 12 * bars); out = np.zeros(total + R * 4)
    def at(bar_, b, x, g): i = max(0, int(((bar_ * 12 + b) * beat + rng.normal(0, .003)) * R)); out[i:i + len(x)] += x[:len(out) - i] * g * rng.uniform(.92, 1.06)
    # (beat, note, bend): four bars asked, four bars answered.
    A = [[(0, 69, 0), (3, 69, 0), (5, 71, 0), (6, 74, .8), (9, 71, 0), (11, 69, 0)], [(0, 64, 0), (3, 67, 0), (5, 69, 0), (6, 69, 1), (9, 67, 0), (11, 64, 0)], [(0, 62, 0), (2, 64, 0), (3, 67, 0), (5, 69, 0), (6, 71, .8), (8, 69, 0), (9, 67, 0), (11, 64, 0)], [(0, 64, 1), (3, 62, 0), (6, 57, 0), (9, 62, 0), (10, 64, 0), (11, 67, 0)]]
    B = [[(0, 74, 0), (2, 76, 0), (3, 79, .8), (6, 76, 0), (8, 74, 0), (9, 71, 0)], [(0, 76, 1), (3, 74, 0), (5, 71, 0), (6, 69, 0), (9, 71, 0), (11, 74, 0)], [(0, 71, 0), (2, 69, 0), (3, 67, 0), (5, 64, 0), (6, 67, 0), (8, 69, 0), (9, 71, 0), (11, 69, 0)], [(0, 69, 1), (3, 64, 0), (6, 62, 0), (9, 57, 0)]]
    order = [A, B] if slow else [A, A, B, A]
    for b in range(bars):
        part = order[b // 4 % len(order)]; second = b >= bars // 2
        for q, n, bend in part[b % 4]:
            at(b, q, zither(n, 1.5 if slow else .9, bend, .35 if slow else .12), .34); 
            if q in (0, 6): at(b, q, zither(n - 12, 1.8, 0), .22)
        if slow:
            at(b, 0, left(.9), .42); at(b, 5, right(.08, 60), .07); at(b, 6, left(1.05), .26); at(b, 9, right(.1, 44), .10); at(b, 11, right(.08, 60), .06)
            if b % 2: q = part[b % 4]; [at(b, k, flute(n + 12, 2.4 * beat * 1.0 * (3 if j == 0 else 1.4), 1.0), .055) for j, (k, n, _) in enumerate(q[:3])]
        else:
            at(b, 0, drum(), .55); at(b, 0, right(), .20); at(b, 3, right(), .22); at(b, 5, right(.07, 60), .12); at(b, 6, left(1.05), .50); at(b, 6, right(), .16); at(b, 8, right(.07, 60), .13); at(b, 9, right(), .24); at(b, 11, right(.07, 60), .14); at(b, 9, left(1.2), .26)
            if second: [at(b, k, gong(1180, .2 if k not in (0,) else .5, 14 if k else 7), g) for k, g in ((0, .085), (3, .05), (5, .035), (6, .07), (8, .035), (9, .055), (11, .035))]
            if b % 4 == 3: [at(b, 9 + k * .75, right(.07, 50), .16 + .05 * k) for k in range(4)]
            if second: [at(b, k, flute(n + 12, beat * (2.7 if k % 3 == 0 else .95), .7 if bend else 0), .085) for k, n, bend in part[b % 4]]
            if b % 8 == 0: at(b, 0, big_gong(2.6), .16)
    ir = low(noise(.6) * np.exp(-8 * t(.6)), 3800); ir /= np.sqrt((ir ** 2).sum()); out = out + fftconvolve(out, ir)[:len(out)] * (.26 if slow else .12); loop = out[:total].copy(); tail = out[total:]; m = min(len(tail), len(loop)); loop[:m] += tail[:m]; return loop
S["village"] = lambda: (band_(True), .6, True, 3)
S["yard"] = lambda: (band_(False), .62, True, 3)

if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    for name in sys.argv[1:] or S: x, peak, *more = S[name](); save(name, x, peak, *more)
