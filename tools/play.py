"""Plays the game by touch on a 1080x2400 phone emulator and keeps screenshots.

python tools/play.py <debug apk> <re-signed release apk> <output folder> [play | shell]
Two parts that do not need each other (CI runs them side by side): "play" is the table itself, opened at once and without ads (--ez play true --ez ads false);
"shell" is what is around it (see tools/shell.py): the title and its pages, the pause, the ads, the release build. Without a part named, both.
What a touch did is read back from the app's own save (who is in turn, the throws in hand, where the eight pieces are), so a touch that only looks right does not pass.
The sticks fall as they will, so nothing here expects a particular throw: positions that need one are written into the save before the game is started.
"""
import re, subprocess, sys, time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent)); import shell

DEBUG, RELEASE, OUT = sys.argv[1], sys.argv[2], Path(sys.argv[3]); PART = sys.argv[4] if len(sys.argv) > 4 else ""
PKG = "com.jeiel85.yutmadang.debug"; WAIT, HOME, OUT_OF_BOARD = 0, 20, 30
STEPS = {"D": 1, "G": 2, "L": 3, "Y": 4, "M": 5}; WORDS = {"D": "도", "G": "개", "L": "걸", "Y": "윷", "M": "모"}
OUT.mkdir(parents=True, exist_ok=True)

def adb(*a, raw=False, wait=240):
    # A command the emulator never answers is named at once, instead of holding the whole run until its time is up.
    try: r = subprocess.run(["adb", *a], capture_output=True, check=True, timeout=wait).stdout
    except subprocess.TimeoutExpired: print(f"FAILED adb {' '.join(a)[:90]} gave no answer in {wait} s", flush=True); raise
    return r if raw else r.decode("utf-8", "replace")
def sh(c): return adb("shell", c)
def shot(name): (OUT / f"{name}.png").write_bytes(adb("exec-out", "screencap", "-p", raw=True)); print("shot", name, flush=True)
def save(): return sh(f"run-as {PKG} cat shared_prefs/play.xml 2>/dev/null || true")
def screen(tries=3):
    xml = sh("uiautomator dump /data/local/tmp/u.xml >/dev/null 2>&1; cat /data/local/tmp/u.xml 2>/dev/null; rm -f /data/local/tmp/u.xml")
    # Another app of the emulator that hangs puts its dialog over the game: it is told to wait, and the screen is read again.
    m = re.search(r'text="Wait"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml)
    if not m or not tries: return xml
    x0, y0, x1, y1 = map(int, m.groups()); sh(f"input tap {(x0 + x1) // 2} {(y0 + y1) // 2}"); time.sleep(1)
    return screen(tries - 1)
def tap(p): sh(f"input tap {int(p[0])} {int(p[1])}"); time.sleep(.6)
def check(ok, what, seconds=8):
    """ok may be a function: it is then asked again for a few seconds. The game writes its save at once, but pieces take a moment to walk and the computer takes its time."""
    if callable(ok):
        end = time.time() + seconds; good = ok()
        while not good and time.time() < end: time.sleep(.5); good = ok()
        ok = good
    print("ok" if ok else "FAILED", what, flush=True)
    if not ok:
        shot("failed"); xml = screen(); (OUT / "failed.xml").write_text(xml, "utf-8")
        print("on the screen:", re.findall(r'(?:text|content-desc)="([^"]+)"', xml)[:60], "| saved:", state(), flush=True)
        raise SystemExit(what)
def wait(f, seconds=8):
    end = time.time() + seconds; v = f()
    while not v and time.time() < end: time.sleep(.5); v = f()
    return v
def box(words, xml=None, starts=False):
    """Where the thing on the screen is that says exactly these words (or begins with them), or None."""
    more = '[^"]*' if starts else ""
    m = re.search(rf'(?:text|content-desc)="{re.escape(words)}{more}"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml or screen())
    return tuple(int(m[k]) for k in (1, 2, 3, 4)) if m else None
def find(words, xml=None, starts=False):
    b = box(words, xml, starts); return ((b[0] + b[2]) / 2, (b[1] + b[3]) / 2) if b else None
def said(xml=None): return re.findall(r'(?:text|content-desc)="([^"]+)"', xml or screen())
def state():
    """What the game last wrote down: whose turn, how many throws it still has to make, the throws in hand, and where each side's four pieces are. Nothing before the first throw of a new game."""
    s = save(); m = re.search(r'name="log">([^<]*)<', s); n = lambda k: int((re.search(rf'name="{k}" value="(\d+)"', s) or [0, 0])[1])
    got = {"won": n("won"), "lost": n("lost"), "log": m[1] if m else ""}
    p = got["log"].split(";")
    if len(p) != 6: return {**got, "turn": 0, "casts": 1, "hand": "", "at": [[0] * 4, [0] * 4], "new": True}
    return {**got, "turn": int(p[1]), "casts": int(p[2]), "hand": p[3], "at": [[int(v) for v in p[4].split(".")], [int(v) for v in p[5].split(".")]], "new": False}
def sound(s): return (re.search(r'name="sound" value="(\w+)"', s) or [0, "true"])[1]
def start(log=None, fresh=False, won=0, lost=0):
    """Starts the game: as it was left, with a position written down, or `fresh` with nothing written down at all. Gives the screen as it came up."""
    sh(f"am force-stop {PKG}")
    if log is not None or fresh:
        xml = '<?xml version="1.0" encoding="utf-8" standalone="yes" ?><map>' + (f'<string name="log">{log}</string>' if log else "") + f'<int name="won" value="{won}" /><int name="lost" value="{lost}" /></map>'
        subprocess.run(["adb", "shell", f"run-as {PKG} sh -c 'mkdir -p shared_prefs; cat > shared_prefs/play.xml'"], input=xml.encode(), check=True)
    sh(f"am start -W -n {PKG}/com.jeiel85.yutmadang.ui.MainActivity --ez play true --ez ads false"); began = time.time(); xml = screen()
    while not box("윷판", xml):
        if time.time() - began > 40: check(False, "the game came up")
        xml = screen()
    return xml
def mine(xml=None):
    """Whether it is the player's turn with nothing in the air: the words under the board say so."""
    return any(w in said(xml) for w in ("내 차례 · 윷을 던져요", "한 번 더 던져요", "옮길 말을 골라요", "갈 곳을 골라요"))
def legal(s):
    a, b = s["at"]; places = lambda side: [v for v in side if v not in (WAIT, OUT_OF_BOARD)]
    return all(v == WAIT or v == OUT_OF_BOARD or 1 <= v <= 29 for v in a + b) and not set(places(a)) & set(places(b)) and set(s["hand"]) <= set(STEPS) and s["turn"] in (0, 1) and (s["casts"] > 0 or s["hand"])
def my_move(xml=None):
    """One thing done in the player's turn: a throw, or a piece moved (the first that can; where it has a choice, the first place offered). Gives what was done."""
    xml = xml or screen(); s = state()
    if s["casts"] > 0:
        tap(find("윷 던지기", xml)); check(lambda: state()["log"] != s["log"], "a throw was written down"); return "throw"
    # A piece of mine that is still walking is not yet offered: the screen is read again until one is.
    mark = r'content-desc="((?:기다리는 )?내 말 \d개[^"]*옮길 수 있음)"'; can = re.search(mark, xml) or wait(lambda: re.search(mark, screen()), 8); check(bool(can), f"with {s['hand']} in hand a piece can move")
    tap(find(can[1]))
    def after():
        """Either the piece has gone (it had one place to go), or the places it can go to are offered, each named by its throw."""
        if state()["log"] != s["log"]: return "moved"
        to = re.search(r'content-desc="((?:도|개|걸|윷|모): [^"]+)"', screen()); return to[1] if to else None
    got = wait(after, 8); check(bool(got), "the piece moved, or the places it can go to are offered")
    if got != "moved": tap(find(got))
    check(lambda: state()["log"] != s["log"], "the move was written down"); return "move"

if PART in ("", "play"):
    adb("install", "-r", DEBUG)
    sh("settings put global hide_error_dialogs 1")  # dialogs about other apps of the emulator would cover the game
    sh("cmd overlay enable com.android.internal.systemui.navbar.gestural || true"); time.sleep(3)
    def settle(limit=90):
        """For a minute or so after the emulator says it is up it is still busy starting its own apps. The game is started once the processors are mostly idle."""
        def idle():
            try: a = [int(v) for v in sh("head -1 /proc/stat").split()[1:9]]; time.sleep(2); b = [int(v) for v in sh("head -1 /proc/stat").split()[1:9]]
            except (ValueError, subprocess.CalledProcessError): return None
            d = [y - x for x, y in zip(a, b)]; return d[3] / max(1, sum(d))
        began = time.time(); share = idle()
        while share is not None and share < .6 and time.time() - began < limit: time.sleep(3); share = idle()
        print("how busy the emulator is could not be read" if share is None else f"the emulator was {share:.0%} idle after {time.time() - began:.0f} s", flush=True)

    # A new game.
    settle(); xml = start(fresh=True); shot("1-new"); words = said(xml)
    check("0승 0패" in words and "내 차례 · 윷을 던져요" in words and "기다리는 내 말 4개" in words and "기다리는 컴퓨터 말 4개" in words, f"a new game: nothing won or lost, four pieces waiting on each side, mine to throw: {words[:14]}")
    x0, y0, x1, y1 = box("윷판", xml); check(abs((x1 - x0) - (y1 - y0)) <= 2 and x1 - x0 >= 900, f"the board is a square as wide as the phone: {(x0, y0, x1, y1)}")
    check(all(find(w, xml) for w in ("잠깐 멈춤", "윷 던지기", "윷가락")), "the button that stops the game, the sticks and the button to throw are there")
    tap(find("윷 던지기")); s = wait(lambda: (lambda s: s if not s["new"] else None)(state()))
    check(s and len(s["hand"]) == 1 and s["turn"] == 0 and s["casts"] == (1 if s["hand"] in "YM" else 0), f"a throw was written down, with another to make only after yut or mo: {s}")
    check(lambda: f"윷가락: {WORDS[s['hand']]}" in said(), "and the sticks say what fell"); shot("2-thrown")

    # Turns: whatever falls, each side throws and moves, and what is written down stays a position of the game. Mine are played here, the computer's by itself.
    moves = 0; turns = set(); began = time.time()
    while moves < 14 and time.time() - began < 240:
        s = state(); check(legal(s), f"what is written down is a position of the game: {s['log']}"); turns.add(s["turn"])
        if s["won"] + s["lost"]: break
        xml = screen()
        if s["turn"] == 0 and mine(xml): my_move(xml); moves += 1
        else: time.sleep(.7)
    check(moves >= 6 and turns == {0, 1}, f"both sides had their turns: {moves} things done by hand"); time.sleep(2); shot("3-middle")
    s = state(); xml = start(); t = state()
    check(t["log"] == s["log"] or t["turn"] == 1 or s["turn"] == 1, "closed and opened again, the game is as it was left (or the computer has gone on with its turn)")

    # Catching: a piece two steps behind two of the computer's, with gae in hand. They go back to wait, and there is one more throw.
    xml = start("1;0;0;G;3.0.0.0;5.5.9.0"); words = said(xml)
    check("내 말 1개, 걸, 옮길 수 있음" in words and "컴퓨터 말 2개, 모" in words and "컴퓨터 말 1개, 뒷윷" in words, f"the position written down is on the board, each place by its name: {words[:16]}")
    tap(find("내 말 1개, 걸, 옮길 수 있음", xml)); check(lambda: state()["at"] == [[5, 0, 0, 0], [0, 0, 9, 0]] and state()["casts"] == 1 and state()["turn"] == 0, "my piece took the corner, the two went back to wait, and I throw once more")
    check(lambda: "한 번 더 던져요" in said() or "내 차례 · 윷을 던져요" in said(), "the words say so"); shot("4-caught")

    # Riding together, and a choice of places: two throws in hand, a piece one step behind another.
    xml = start("1;0;0;DG;3.2.0.0;9.0.0.0"); tap(find("내 말 1개, 개, 옮길 수 있음", xml)); time.sleep(.5); xml = screen(); offers = [w for w in said(xml) if re.match(r"(도|개|걸|윷|모): ", w)]
    check(sorted(offers) == ["개: 윷까지", "도: 걸까지"] and "갈 곳을 골라요" in said(xml), f"with two throws the piece is offered two places: {offers}"); shot("5-choice")
    tap(find("도: 걸까지", xml)); check(lambda: state()["at"][0] == [3, 3, 0, 0] and state()["hand"] == "G", "it joined the other, and gae is left")
    check(lambda: "내 말 2개, 걸, 옮길 수 있음" in said(), "the two are told as one")
    tap(find("내 말 2개, 걸, 옮길 수 있음")); check(lambda: state()["at"][0] == [5, 5, 0, 0], "and they went on together")

    # Winning and losing.
    xml = start("1;0;0;D;20.30.30.30;0.3.27.30", won=2, lost=1); check("2승 1패" in said(xml), "what was won and lost before is told")
    tap(find("내 말 1개, 참먹이, 옮길 수 있음", xml)); check(lambda: state()["won"] == 3, "the last piece left the board and the game is won")
    check(lambda: all(w in said() for w in ("이겼어요", "3승 1패", "한 판 더")), "the end says so"); time.sleep(1); shot("6-won")
    tap(find("한 판 더")); check(lambda: "기다리는 내 말 4개" in said() and "이겼어요" not in said() and state()["won"] == 3, "another game begins, the count kept")
    start("1;1;1;;0.0.0.0;20.30.30.30"); check(lambda: state()["lost"] == 1, "the computer threw, took its last piece out, and that game is lost", 15)
    check(lambda: "졌어요" in said() and "0승 1패" in said(), "the end says so"); xml = start(); check("기다리는 내 말 4개" in said(xml) and "졌어요" not in said(xml), "a finished game is not come back to")

    # The rules, the sound, and a new game in the middle of one: all by way of the stopped game.
    def hold(): tap(find("잠깐 멈춤")); check(lambda: "계속하기" in said(), "the game is stopped")
    start("1;0;0;DG;3.2.0.0;9.0.0.0"); hold(); tap(find("놀이 방법")); check(lambda: "닫기" in said() and any("도(1칸)" in w for w in said()), "the rules are shown"); shot("7-rules"); tap(find("닫기")); check(lambda: "계속하기" in said(), "and closed")
    tap(find("소리")); check(lambda: sound(save()) == "false", "the sound can be turned off, and that is kept"); tap(find("소리")); check(lambda: sound(save()) == "true", "and on again")
    def title(): tap(find("처음 화면으로")); check(lambda: "새로 하기" in said(), "the title offers a new game and the one left"); time.sleep(1.2)
    title(); shot("8-title"); tap(find("이어 하기")); check(lambda: "내 말 1개, 개, 옮길 수 있음" in said() and state()["at"][0] == [3, 2, 0, 0], "gone on with, the pieces stand as they stood")
    time.sleep(1); hold(); title(); tap(find("새로 하기")); check(lambda: "기다리는 내 말 4개" in said() and state()["new"], "a new game begins with every piece waiting")
    # The computer waits while the game is stopped: stopped as soon as it is its turn, nothing more is written down until the game goes on.
    xml = start("1;0;0;D;3.0.0.0;9.0.0.0"); piece = find("내 말 1개, 걸, 옮길 수 있음", xml); stop = find("잠깐 멈춤", xml); sh(f"input tap {int(piece[0])} {int(piece[1])}; input tap {int(stop[0])} {int(stop[1])}")
    check(lambda: "계속하기" in said(), "stopped right after a move of mine"); time.sleep(1.5); s = state(); time.sleep(4); check(state()["log"] == s["log"], f"the computer waits while the game is stopped: {s['log']}")
    tap(find("계속하기")); check(lambda: state()["log"] != s["log"], "and goes on with it", 15)

    # Other shapes of screen: on its side, a short window, a narrow one, and large letters. The board stays a whole square, the button stays in reach, a piece still moves.
    def fits(what, width, height):
        xml = start("1;0;0;G;3.0.0.0;5.5.9.0"); b = box("윷판", xml); x0, y0, x1, y1 = b
        check(0 <= x0 < x1 <= width and 0 <= y0 < y1 <= height and abs((x1 - x0) - (y1 - y0)) <= 2 and x1 - x0 >= 400, f"{what}: the board is a whole square on the screen: {b}")
        t = box("윷 던지기", xml); check(t and t[3] <= height and all(find(w, xml) for w in ("잠깐 멈춤", "윷가락")), f"{what}: the button to throw and the one that stops the game are on the screen")
        tap(find("내 말 1개, 걸, 옮길 수 있음", xml)); check(lambda: state()["at"][0][0] == 5, f"{what}: a touch moves the piece"); shot(f"size-{what}")
    for size in ("2400x1080", "1080x1300", "720x1600"):
        sh(f"wm size {size}"); time.sleep(3); fits(size, *map(int, size.split("x")))
    sh("wm size reset"); time.sleep(3)
    sh("settings put system font_scale 1.3"); time.sleep(2); fits("large-letters", 1080, 2400); sh("settings put system font_scale 1.0"); time.sleep(2)

    start("1;0;0;DG;3.2.0.0;9.0.0.0")
    print(sh(f"monkey -p {PKG} -s 7 --throttle 15 --pct-touch 80 --pct-motion 10 --pct-rotation 5 --pct-syskeys 0 --pct-appswitch 5 --ignore-security-exceptions 3000 2>&1 | tail -3"))
    sh("cmd statusbar collapse"); sh("input keyevent 4")  # the monkey sometimes leaves the shade of the system, or a dialog opened from it, over the game
    # Other apps on the emulator crash too, so keep every trace but judge only by this game's.
    crashes = adb("logcat", "-b", "crash", "-d"); (OUT / "crashes.txt").write_text(crashes, "utf-8")
    check(f"Process: {PKG}" not in crashes and f">>> {PKG} <<<" not in crashes, "the game never crashed"); print(adb("logcat", "-d", "-s", "Yutmadang:W")[-300:])
    s = state(); check(s["new"] or legal(s), f"and what it wrote down is still a position of the game: {s['log']}")

if PART in ("", "shell"):
    # A new game begins two moves from its end here: my last piece is a step from the corner, with two throws of one step in hand.
    def step(place): p = shell.wait(lambda: find(f"내 말 1개, {place}, 옮길 수 있음"), 10); check(p is not None, f"my last piece stands at {place}"); sh(f"input tap {int(p[0])} {int(p[1])}")
    def begin(): step("날윷"); check(lambda: state()["at"][0][0] == HOME, "it goes on to the corner"); time.sleep(.8)
    def finish(): begin(); step("참먹이"); check(lambda: "이겼어요" in said(), "and off the board: the game is won")
    def released():
        tap(find("윷 던지기")); check(lambda: any(w.startswith("윷가락: ") for w in said()), "the sticks are thrown in the release build", 15)
    shell.run(shell.Game(tag="yutmadang", name="윷마당", out=OUT, debug=DEBUG, release=RELEASE, how=["평평한 쪽이 위로", "한 번 더"], rules="윷가락 넷을 던져", begin=begin, finish=finish, again="한 판 더", counts=False,
                         own="--es from '1;0;0;DD;19.30.30.30;0.0.0.0'", playing=lambda xml: box("윷판", xml) is not None, released=released))
print("all good", flush=True)
