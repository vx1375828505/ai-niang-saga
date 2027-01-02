#!/usr/bin/env python3
"""GitHub CI emulator acceptance for the AI director paths.

Uses grok's PR #92 tools when ``--grok-tools`` is given
(``emulator_flow`` for adb/device/fake-save helpers, ``mock_api`` as the
base of ``mock_director_api``), then drives the real director UI:

default-off -> settings -> enter fake key (Keystore, password dialog)
-> enable -> Run once (market gate + fake model) -> Ask director ->
redirect trap -> offline -> bad-model -> pull dual logs.

The fake model API is reached as http://127.0.0.1:<port>/v1 through
``adb reverse``: loopback, so no plaintext-consent is needed and no
real credential or paid API is involved. Market sources remain the
production official HTTPS allowlist (the web guard correctly refuses
local substitutes), so when CI egress cannot reach them the applied
case is BLOCKED and the pause case is what gets verified -- never a
fabricated PASS.

Artifacts: screenshots, redacted logcat, director run/error logs,
mock stats (counts only), matrix.json + matrix.md. The fake key is
redacted from every text artifact and asserted absent.
"""

from __future__ import annotations

import argparse
import json
import os
import re
import struct
import subprocess
import sys
import time
import urllib.request
import zlib
import xml.etree.ElementTree as ET
from pathlib import Path

PKG = "com.aitrainer.game"
FAKE_KEY = "acceptance-fake-key"
VW, VH = 270.0, 480.0

FAKE_SAVE = """<?xml version="1.0" encoding="utf-8" standalone="yes" ?>
<map>
    <string name="lang">zh-Hans</string>
    <string name="name">验收训练师</string>
    <string name="playerId">accept-fake-001</string>
    <int name="ep" value="1" />
    <int name="q" value="2" />
    <int name="teamLv" value="7" />
    <string name="starter">gpt</string>
    <int name="px" value="14" />
    <int name="py" value="20" />
    <string name="party">gpt:7:120|doubao:7:120</string>
</map>
"""


def director_prefs(port: int) -> str:
    return f"""<?xml version="1.0" encoding="utf-8" standalone="yes" ?>
<map>
    <boolean name="enabled" value="false" />
    <string name="apiBaseUrl">http://127.0.0.1:{port}/v1</string>
    <string name="model">acceptance-fake-model</string>
    <int name="budgetIdx" value="0" />
    <boolean name="plaintextHttpConsent" value="false" />
</map>
"""


def decode_png(data: bytes) -> tuple[int, int, int, bytes] | None:
    """Decode an 8-bit RGB/RGBA PNG. Returns None when unparseable."""
    try:
        if len(data) < 8 or data[:8] != b"\x89PNG\r\n\x1a\n":
            return None
        pos = 8
        width = height = bit_depth = color_type = None
        idat = bytearray()
        while pos + 8 <= len(data):
            length = struct.unpack(">I", data[pos:pos + 4])[0]
            kind = data[pos + 4:pos + 8]
            chunk = data[pos + 8:pos + 8 + length]
            if kind == b"IHDR":
                width, height, bit_depth, color_type = struct.unpack(">IIBB", chunk[:10])
            elif kind == b"IDAT":
                idat.extend(chunk)
            elif kind == b"IEND":
                break
            pos += 12 + length
        if not width or not height or bit_depth != 8 or color_type not in (2, 6):
            return None
        channels = 3 if color_type == 2 else 4
        raw = zlib.decompress(bytes(idat))
        stride = width * channels
        if len(raw) < height * (stride + 1):
            return None
        pixels = bytearray(height * stride)
        prev = bytearray(stride)
        offset = 0
        for y in range(height):
            ftype = raw[offset]
            line = bytearray(raw[offset + 1:offset + 1 + stride])
            offset += stride + 1
            if ftype == 1:
                for i in range(channels, stride):
                    line[i] = (line[i] + line[i - channels]) & 0xFF
            elif ftype == 2:
                for i in range(stride):
                    line[i] = (line[i] + prev[i]) & 0xFF
            elif ftype == 3:
                for i in range(stride):
                    left = line[i - channels] if i >= channels else 0
                    line[i] = (line[i] + (left + prev[i]) // 2) & 0xFF
            elif ftype == 4:
                for i in range(stride):
                    a = line[i - channels] if i >= channels else 0
                    b = prev[i]
                    c = prev[i - channels] if i >= channels else 0
                    pa, pb, pc = abs(b - c), abs(a - c), abs(a + b - 2 * c)
                    pred = a if pa <= pb and pa <= pc else (b if pb <= pc else c)
                    line[i] = (line[i] + pred) & 0xFF
            elif ftype != 0:
                return None
            start = y * stride
            pixels[start:start + stride] = line
            prev = line
        return width, height, channels, bytes(pixels)
    except Exception:
        return None


def png_pixel(image: tuple[int, int, int, bytes], x: int, y: int) -> tuple[int, int, int]:
    width, height, channels, pixels = image
    if not (0 <= x < width and 0 <= y < height):
        return (0, 0, 0)
    index = (y * width + x) * channels
    return pixels[index], pixels[index + 1], pixels[index + 2]


def map_world_to_px(
    world_x: float, world_y: float, view: tuple[int, int, int, int]
) -> tuple[int, int]:
    """Map a 270x480 world point into the game view, not the raw screen.

    CI screenshots showed the two emulator images place that view
    differently: API 33 starts below a 128px status bar, API 35 uses
    the full 1080x2400 surface. Mapping against wm size alone lands
    short buttons about 64px too high on API 33.
    """
    view_x, view_y, view_w, view_h = view
    scale = min(view_w / VW, view_h / VH)
    visible_w = view_w / scale
    visible_h = view_h / scale
    left = VW / 2 - visible_w / 2
    top = VH / 2 + visible_h / 2
    px = view_x + int((world_x - left) * scale)
    py = view_y + int((top - world_y) * scale)
    return px, py


def view_top_pad(view: tuple[int, int, int, int]) -> float:
    _x, _y, view_w, view_h = view
    scale = min(view_w / VW, view_h / VH)
    visible_h = view_h / scale
    return min(max((visible_h - VH) / 2, 0.0), 34.0)


def _gold(rgb: tuple[int, int, int]) -> bool:
    red, green, blue = rgb
    if red > 200 and green > 160 and blue < 190:
        return True
    # ANR dialogs dim the game. The premiere button stays gold-brown.
    return red > 80 and red > blue + 20 and green > 40 and red >= green


def gold_landmark(
    image: tuple[int, int, int, bytes],
    view: tuple[int, int, int, int],
    world_x: float,
    world_y: float,
) -> bool:
    """True when the gold fill beside a button label is visible."""
    hits = 0
    for offset in (-24.0, -12.0, 12.0, 24.0):
        px, py = map_world_to_px(world_x + offset, world_y, view)
        if _gold(png_pixel(image, px, py)):
            hits += 1
    return hits >= 2


ANR_MARKERS = (
    "isn't responding",
    "is not responding",
    "无响应",
    "沒有回應",
    "没有响应",
)


def classify_screen(
    data: bytes,
    view: tuple[int, int, int, int],
    texts: list[str],
) -> str:
    """Name the visible screen from system text and gold button landmarks."""
    joined = " ".join(texts)
    if any(marker in joined for marker in ANR_MARKERS):
        return "anr"
    image = decode_png(data)
    if image is None:
        return "unknown"
    if gold_landmark(image, view, 135, 91):
        return "premiere"
    if gold_landmark(image, view, 74, 122) or gold_landmark(image, view, 196, 80):
        return "battle"
    if gold_landmark(image, view, 135, 37):
        return "sheet"
    return "map"


def parse_bounds(bounds: str) -> tuple[int, int, int, int] | None:
    match = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", bounds)
    if not match:
        return None
    x1, y1, x2, y2 = map(int, match.groups())
    if x2 <= x1 or y2 <= y1:
        return None
    return x1, y1, x2 - x1, y2 - y1


def choose_game_view(
    nodes: list[ET.Element], screen_w: int, screen_h: int
) -> tuple[int, int, int, int] | None:
    best = None
    best_area = 0
    for node in nodes:
        if node.attrib.get("package") != PKG:
            continue
        parsed = parse_bounds(node.attrib.get("bounds", ""))
        if not parsed:
            continue
        _x, _y, width, height = parsed
        area = width * height
        if width >= screen_w * 0.9 and height >= screen_h * 0.6 and area > best_area:
            best = parsed
            best_area = area
    return best


def redact(text: str) -> str:
    text = text.replace(FAKE_KEY, "[redacted-fake-key]")
    text = re.sub(
        r"(?i)(authorization\s*[:=]\s*bearer\s+)\S+",
        r"\1[redacted]",
        text,
    )
    return text


class Driver:
    def __init__(self, apk: Path, out: Path, api_level: str, grok_tools: Path | None,
                 mock_port: int, trap_port: int):
        self.apk = apk
        self.out = out
        self.api_level = api_level
        self.grok_tools = grok_tools
        self.mock_port = mock_port
        self.trap_port = trap_port
        self.cases: list[dict] = []
        self.adb = self._find_adb()
        self.screen_w = 1080
        self.screen_h = 2400
        self.view = (0, 0, 1080, 2400)
        self.mock_proc: subprocess.Popen | None = None
        self.grok_flow = self._load_grok_flow()

    # ---------- setup helpers ----------

    def _find_adb(self) -> str | None:
        import shutil

        found = shutil.which("adb")
        if found:
            return found
        sdk = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
        if sdk:
            path = Path(sdk) / "platform-tools" / "adb"
            if path.is_file():
                return str(path)
        return None

    def _load_grok_flow(self):
        if not self.grok_tools or not (self.grok_tools / "emulator_flow.py").is_file():
            return None
        sys.path.insert(0, str(self.grok_tools))
        try:
            import emulator_flow  # type: ignore

            return emulator_flow
        except Exception:
            return None
        finally:
            if str(self.grok_tools) in sys.path:
                sys.path.remove(str(self.grok_tools))

    def add(self, case_id: str, status: str, detail: str) -> None:
        self.cases.append(
            {
                "id": case_id,
                "status": status,
                "detail": redact(detail)[:500],
                "apiLevel": self.api_level,
            }
        )
        print(f"[{status}] {case_id}: {redact(detail)[:200]}", flush=True)

    def adb_cmd(self, args: list[str], timeout: int = 60,
                input_text: str | None = None) -> subprocess.CompletedProcess:
        assert self.adb
        return subprocess.run(
            [self.adb, *args],
            text=True,
            # Device log buffers may contain binary payloads. Keep malformed
            # bytes visible as escapes; saves and director JSON stay strict.
            encoding="utf-8",
            errors="backslashreplace" if args[:2] == ["logcat", "-d"] else "strict",
            capture_output=True,
            timeout=timeout,
            input=input_text,
        )

    def shell(self, command: str, timeout: int = 60) -> subprocess.CompletedProcess:
        return self.adb_cmd(["shell", command], timeout=timeout)

    def run_as_cat(self, path: str) -> str:
        proc = self.shell(f"run-as {PKG} cat {path} 2>/dev/null")
        return proc.stdout or ""

    def write_prefs(self, name: str, content: str) -> None:
        self.shell(f"run-as {PKG} mkdir -p shared_prefs")
        proc = self.adb_cmd(
            ["shell", f"run-as {PKG} sh -c 'cat > shared_prefs/{name}'"],
            input_text=content,
        )
        if proc.returncode != 0:
            raise RuntimeError(f"write_prefs {name} failed: {proc.stderr}")

    def screenshot_bytes(self) -> bytes:
        assert self.adb
        raw = subprocess.run(
            [self.adb, "exec-out", "screencap", "-p"], capture_output=True
        )
        return raw.stdout if raw.returncode == 0 else b""

    def screenshot(self, name: str) -> bytes:
        data = self.screenshot_bytes()
        if data:
            (self.out / f"{name}.png").write_bytes(data)
        return data

    @staticmethod
    def png_mostly_black(data: bytes) -> bool:
        """Stdlib PNG probe: True when sampled pixels are ~all black.

        Emulator screencap is 8-bit RGB/RGBA; anything unparseable is
        treated as not-black so a probe bug never masks a real frame.
        """
        try:
            if len(data) < 8 or data[:8] != b"\x89PNG\r\n\x1a\n":
                return False
            pos = 8
            width = height = bit_depth = color_type = None
            idat = bytearray()
            while pos + 8 <= len(data):
                length = struct.unpack(">I", data[pos:pos + 4])[0]
                kind = data[pos + 4:pos + 8]
                chunk = data[pos + 8:pos + 8 + length]
                if kind == b"IHDR":
                    width, height, bit_depth, color_type = struct.unpack(
                        ">IIBB", chunk[:10]
                    )
                elif kind == b"IDAT":
                    idat.extend(chunk)
                elif kind == b"IEND":
                    break
                pos += 12 + length
            if not width or not height or bit_depth != 8 or color_type not in (2, 6):
                return False
            channels = 3 if color_type == 2 else 4
            raw = zlib.decompress(bytes(idat))
            stride = width * channels
            if len(raw) < height * (stride + 1):
                return False
            # Unfilter only sampled rows (every ~1/24 of the frame).
            step = max(1, height // 24)
            prev = bytearray(stride)
            dark = total = 0
            offset = 0
            for y in range(height):
                ftype = raw[offset]
                line = bytearray(raw[offset + 1:offset + 1 + stride])
                offset += stride + 1
                if ftype == 1:
                    for i in range(channels, stride):
                        line[i] = (line[i] + line[i - channels]) & 0xFF
                elif ftype == 2:
                    for i in range(stride):
                        line[i] = (line[i] + prev[i]) & 0xFF
                elif ftype == 3:
                    for i in range(stride):
                        left = line[i - channels] if i >= channels else 0
                        line[i] = (line[i] + (left + prev[i]) // 2) & 0xFF
                elif ftype == 4:
                    for i in range(stride):
                        a = line[i - channels] if i >= channels else 0
                        b = prev[i]
                        c = prev[i - channels] if i >= channels else 0
                        pa, pb, pc = abs(b - c), abs(a - c), abs(a + b - 2 * c)
                        pred = a if pa <= pb and pa <= pc else (b if pb <= pc else c)
                        line[i] = (line[i] + pred) & 0xFF
                elif ftype != 0:
                    return False
                prev = line
                if y % step:
                    continue
                for x in range(0, width, max(1, width // 24)):
                    i = x * channels
                    total += 1
                    if line[i] < 12 and line[i + 1] < 12 and line[i + 2] < 12:
                        dark += 1
            return total > 0 and dark / total > 0.98
        except Exception:
            return False

    def screenshot_checked(self, name: str, attempts: int = 5) -> bool:
        """Screenshot, re-shooting black transition frames. Returns black?"""
        black = True
        for attempt in range(attempts):
            data = self.screenshot(name if attempt == 0 else f"{name}-retry{attempt}")
            black = self.png_mostly_black(data)
            if not black:
                if attempt:
                    # Keep the good frame under the canonical name too.
                    (self.out / f"{name}.png").write_bytes(data)
                return False
            print(f"screenshot {name} mostly black (attempt {attempt}); reshooting", flush=True)
            time.sleep(1.5)
        return black

    def focus(self) -> str:
        proc = self.shell("dumpsys window | grep -E 'mCurrentFocus|mFocusedApp'")
        return (proc.stdout or "").strip()

    def pid(self) -> str:
        return (self.shell(f"pidof {PKG}").stdout or "").strip()

    def alive(self) -> bool:
        return bool(self.pid()) and "AndroidLauncher" in self.focus()

    # ---------- coordinate mapping (ExtendViewport 270x480, centred) ----------

    def refresh_screen_size(self) -> None:
        out = self.shell("wm size").stdout or ""
        match = re.search(r"(\d+)x(\d+)", out)
        if match:
            self.screen_w, self.screen_h = int(match.group(1)), int(match.group(2))
            if self.view[2] == 1080 and self.view[3] == 2400 and self.view[1] == 0:
                self.view = (0, 0, self.screen_w, self.screen_h)

    def refresh_game_view(self) -> None:
        """Use the game surface bounds. wm size includes the status bar."""
        chosen = choose_game_view(self.ui_nodes(), self.screen_w, self.screen_h)
        if chosen:
            self.view = chosen
            print(f"game view {self.view}", flush=True)
            return
        dump = self.shell("dumpsys window displays").stdout or ""
        match = re.search(
            r"mAppBounds=Rect\((\d+), (\d+) - (\d+), (\d+)\)", dump
        )
        if not match:
            return
        x1, y1, x2, y2 = map(int, match.groups())
        width, height = x2 - x1, y2 - y1
        if width >= self.screen_w * 0.8 and height >= self.screen_h * 0.6:
            self.view = (x1, y1, width, height)
            print(f"game view from display {self.view}", flush=True)

    def tap_world(self, world_x: float, world_y: float, label: str) -> None:
        px, py = map_world_to_px(world_x, world_y, self.view)
        print(
            f"tap {label}: world=({world_x},{world_y}) px=({px},{py}) view={self.view}",
            flush=True,
        )
        self.shell(f"input tap {px} {py}")
        time.sleep(1.2)

    def top_pad(self) -> float:
        return view_top_pad(self.view)

    def ui_texts(self, nodes: list[ET.Element] | None = None) -> list[str]:
        nodes = self.ui_nodes() if nodes is None else nodes
        return [node.attrib.get("text", "") for node in nodes]

    def current_screen(self, name: str = "screen-check") -> str:
        data = self.screenshot(name)
        return classify_screen(data, self.view, self.ui_texts())

    # ---------- uiautomator dialog handling ----------

    def ui_nodes(self) -> list[ET.Element]:
        self.shell("uiautomator dump /sdcard/director-ui.xml >/dev/null 2>&1")
        xml = self.shell("cat /sdcard/director-ui.xml 2>/dev/null").stdout or ""
        try:
            return list(ET.fromstring(xml).iter("node"))
        except Exception:
            return []

    @staticmethod
    def node_center(node: ET.Element) -> tuple[int, int] | None:
        match = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.attrib.get("bounds", ""))
        if not match:
            return None
        x1, y1, x2, y2 = map(int, match.groups())
        return (x1 + x2) // 2, (y1 + y2) // 2

    OVERLAY_TEXTS = (
        "Got it", "GOT IT", "知道了", "知道啦", "確定", "确定",
        "Viewing full screen", "全屏查看", "全螢幕檢視",
    )

    def overlay_present(self, nodes: list[ET.Element] | None = None) -> bool:
        nodes = self.ui_nodes() if nodes is None else nodes
        return any(
            any(word in node.attrib.get("text", "") for word in self.OVERLAY_TEXTS)
            for node in nodes
        )

    def dismiss_anr(self, label: str, nodes: list[ET.Element]) -> bool:
        """Dismiss a system ANR dialog. Returns True when one was present.

        The 49802c2 API 35 run stayed on the title screen under
        'Pixel Launcher isn't responding'. Wait is tried first. Close
        app is used only for a launcher dialog, never for the game.
        """
        texts = [node.attrib.get("text", "") for node in nodes]
        title = next((text for text in texts if any(mark in text for mark in ANR_MARKERS)), "")
        if not title:
            focus = self.focus()
            if "Application Not Responding" not in focus:
                return False
            title = focus
        self.screenshot(f"anr-{label}")
        wait = close = None
        for node in nodes:
            text = node.attrib.get("text", "").strip()
            if text in ("Wait", "等待"):
                wait = self.node_center(node)
            elif text in ("Close app", "关闭应用", "關閉應用程式"):
                close = self.node_center(node)
        low_title = title.lower()
        non_game_system_anr = (
            ("launcher" in low_title or "system ui" in low_title or "com.android.systemui" in low_title)
            and PKG not in low_title
        )
        target = (close or wait) if non_game_system_anr else wait
        if target is None:
            print(f"ANR without a safe button ({label}): {title}", flush=True)
            return True
        print(f"dismiss ANR ({label}) tap {target} title={title!r}", flush=True)
        self.shell(f"input tap {target[0]} {target[1]}")
        time.sleep(1.5)
        if non_game_system_anr and close and self.anr_present():
            print(f"system ANR still present ({label}); closing system dialog", flush=True)
            self.shell(f"input tap {close[0]} {close[1]}")
            time.sleep(1.5)
        return True

    def anr_present(self) -> bool:
        texts = self.ui_texts()
        if any(any(mark in text for mark in ANR_MARKERS) for text in texts):
            return True
        return "Application Not Responding" in self.focus()

    def dismiss_system_overlays(self, label: str, attempts: int = 6) -> bool:
        """Dismiss Android immersive overlay and launcher ANR dialogs.

        Grok seq763: CI screenshots sat on the opening page under
        'Viewing full screen / Got it', so skip/settings taps never
        reached the game. Returns True when no overlay remains.
        """
        for attempt in range(attempts):
            nodes = self.ui_nodes()
            if self.dismiss_anr(label, nodes):
                continue
            target = None
            seen = False
            for node in nodes:
                text = node.attrib.get("text", "")
                if any(word in text for word in self.OVERLAY_TEXTS):
                    seen = True
                if text.strip() in ("Got it", "GOT IT", "知道了", "知道啦"):
                    target = self.node_center(node)
            if not seen:
                return True
            if attempt == 0:
                self.screenshot(f"overlay-{label}")
            if target:
                print(f"dismiss system overlay ({label}) tap {target}", flush=True)
                self.shell(f"input tap {target[0]} {target[1]}")
            else:
                # Banner without a labelled button: tap its lower area.
                print(f"system overlay without button ({label}); tapping banner", flush=True)
                self.shell(
                    f"input tap {self.screen_w // 2} {int(self.screen_h * 0.82)}"
                )
            time.sleep(1.0)
        remaining = self.overlay_present() or self.anr_present()
        if remaining:
            self.screenshot(f"overlay-{label}-still-present")
        return not remaining

    def dialog_input(self, text: str, label: str, attempts: int = 10) -> bool:
        """Type into the system AlertDialog EditText and tap OK."""
        for _ in range(attempts):
            nodes = self.ui_nodes()
            edits = [
                n for n in nodes
                if "EditText" in n.attrib.get("class", "")
            ]
            if edits:
                center = self.node_center(edits[0])
                if center:
                    self.shell(f"input tap {center[0]} {center[1]}")
                    time.sleep(0.6)
                # Fake key / question contain no shell-special chars
                # beyond what adb input text handles with %s spaces.
                escaped = text.replace(" ", "%s")
                self.shell(f"input text {escaped}")
                time.sleep(0.6)
                for node in self.ui_nodes():
                    if node.attrib.get("text", "") in ("OK", "确定", "確定"):
                        ok = self.node_center(node)
                        if ok:
                            self.shell(f"input tap {ok[0]} {ok[1]}")
                            time.sleep(1.2)
                            return True
                self.shell("input keyevent 66")  # ENTER fallback
                time.sleep(1.2)
                return True
            time.sleep(0.8)
        print(f"dialog not found for {label}", flush=True)
        return False

    # ---------- mock control ----------

    def mock_stats(self) -> dict:
        try:
            with urllib.request.urlopen(
                f"http://127.0.0.1:{self.mock_port}/__stats", timeout=5
            ) as resp:
                return json.loads(resp.read().decode("utf-8"))
        except Exception:
            return {}

    def mock_mode(self, mode: str) -> None:
        try:
            urllib.request.urlopen(
                f"http://127.0.0.1:{self.mock_port}/__mode?mode={mode}",
                timeout=5,
            ).read()
        except Exception:
            pass

    def start_mock(self) -> bool:
        script = Path(__file__).with_name("mock_director_api.py")
        cmd = [
            sys.executable,
            str(script),
            "--port",
            str(self.mock_port),
            "--trap-port",
            str(self.trap_port),
            "--mode",
            "ok",
        ]
        if self.grok_tools:
            cmd += ["--grok-tools", str(self.grok_tools)]
        log = open(self.out / "mock-api.log", "w", encoding="utf-8")
        self.mock_proc = subprocess.Popen(cmd, stdout=log, stderr=subprocess.STDOUT)
        for _ in range(30):
            if self.mock_stats():
                return True
            time.sleep(0.5)
        return False

    def stop_mock(self) -> None:
        if self.mock_proc:
            self.mock_proc.terminate()
            try:
                self.mock_proc.wait(timeout=5)
            except Exception:
                self.mock_proc.kill()

    # ---------- main flow ----------

    def run(self) -> int:
        self.out.mkdir(parents=True, exist_ok=True)
        try:
            self._run()
        except Exception as exc:  # matrix must still be written
            self.add("DRIVER_ERROR", "FAIL", f"{type(exc).__name__}: {exc}")
        finally:
            self.collect_artifacts()
            self.stop_mock()
            self.write_matrix()
        statuses = [c["status"] for c in self.cases]
        if "FAIL" in statuses:
            return 1
        if "BLOCKED" in statuses:
            return 2
        return 0

    def _run(self) -> None:
        if not self.adb:
            self.add("EMU_DEVICE", "BLOCKED", "adb not installed")
            return
        if self.grok_flow is not None:
            ready, detail = self.grok_flow.device_ready(self.adb)
        else:
            proc = self.adb_cmd(["devices"])
            online = [
                line for line in proc.stdout.splitlines()
                if line.strip().endswith("\tdevice")
            ]
            ready, detail = bool(online), (online[0] if online else "no adb device")
        if not ready:
            self.add("EMU_DEVICE", "BLOCKED", detail)
            return
        self.add("EMU_DEVICE", "PASS", detail)
        self.refresh_screen_size()

        if not self.start_mock():
            self.add("MOCK_API", "FAIL", "fake model API did not start")
            return
        self.add("MOCK_API", "PASS", f"loopback fake API on {self.mock_port}")

        install = self.adb_cmd(["install", "-r", str(self.apk)], timeout=180)
        if install.returncode != 0:
            text = (install.stdout + install.stderr).strip()
            status = (
                "BLOCKED"
                if "INSTALL_FAILED_UPDATE_INCOMPATIBLE" in text
                or "signatures do not match" in text.lower()
                else "FAIL"
            )
            self.add("EMU_INSTALL", status, text)
            return
        self.add("EMU_INSTALL", "PASS", "adb install -r succeeded")

        self.shell(f"pm clear {PKG}")
        self.write_prefs(
            "ai_trainer_save.xml",
            self.grok_flow.FAKE_SAVE if self.grok_flow else FAKE_SAVE,
        )
        self.write_prefs("ai_trainer_director.xml", director_prefs(self.mock_port))
        self.adb_cmd(["reverse", f"tcp:{self.mock_port}", f"tcp:{self.mock_port}"])
        self.adb_cmd(["reverse", f"tcp:{self.trap_port}", f"tcp:{self.trap_port}"])
        self.adb_cmd(["logcat", "-c"])

        reached_map = self.launch_and_skip()
        if not self.alive() or not reached_map:
            self.add(
                "EMU_LAUNCH_SKIP",
                "FAIL",
                f"pid={self.pid()!r} focus={self.focus()!r} "
                f"screen={self.current_screen('00-launch-screen')} view={self.view}",
            )
            return
        self.add("EMU_LAUNCH_SKIP", "PASS", f"pid={self.pid()} map visible view={self.view}")
        self.screenshot_checked("01-map-default-off")

        stats0 = self.mock_stats()
        director_ls = self.shell(f"run-as {PKG} ls files/director 2>/dev/null")
        if stats0.get("chatRequests", 0) == 0:
            self.add(
                "DIRECTOR_DEFAULT_OFF",
                "PASS",
                "no model requests before enabling; "
                f"director storage: {(director_ls.stdout or '').strip() or 'absent'}",
            )
        else:
            self.add("DIRECTOR_DEFAULT_OFF", "FAIL", f"stats={stats0}")

        # Settings (top-right) -> AI Director entry -> credential.
        # 49802c2 opened settings on API 33 only when a retry happened
        # to land on the button; the director-entry tap was still about
        # 64px high, and a missed map tap started a battle. Confirm the
        # screen before each tap, and map through the game view.
        entered = False
        settings_y = 451 + self.top_pad() + 13
        for attempt in range(4):
            self.dismiss_system_overlays(f"settings-{attempt}", attempts=3)
            self.refresh_game_view()
            screen = self.current_screen(f"02-before-settings-{attempt}")
            if screen == "battle":
                self.leave_battle(attempt)
                screen = self.current_screen(f"02-after-flee-{attempt}")
            if screen in ("map", "battle"):
                self.tap_world(248, settings_y, f"settings-{attempt}")
                self.screenshot(f"02-settings-{attempt}")
                screen = self.current_screen(f"02-after-settings-{attempt}")
            if screen != "sheet":
                print(f"settings chain stopped on {screen}", flush=True)
                continue
            self.tap_world(214, 427, f"director-entry-{attempt}")
            self.screenshot(f"03-director-settings-{attempt}")
            screen = self.current_screen(f"03-after-director-{attempt}")
            if screen != "sheet":
                print(f"director entry stopped on {screen}", flush=True)
                continue
            for cred_y in (289, 280, 298):
                self.tap_world(93, cred_y, f"credential-{attempt}-{cred_y}")
                if self.dialog_input(FAKE_KEY, "credential", attempts=4):
                    entered = True
                    break
            if entered:
                break
            # Back out to the map before retrying the chain.
            self.tap_world(135, 37, f"back-{attempt}")
            if self.current_screen(f"03-after-back-{attempt}") == "sheet":
                self.tap_world(135, 37, f"back2-{attempt}")
        if not entered:
            nodes = self.ui_nodes()
            dump = "\n".join(
                f"{n.attrib.get('class','')} text={n.attrib.get('text','')!r} "
                f"bounds={n.attrib.get('bounds','')}"
                for n in nodes
            )
            (self.out / "ui-dump-credential-fail.txt").write_text(
                redact(dump), encoding="utf-8"
            )
            self.screenshot("03-credential-fail")
            self.add("DIRECTOR_CREDENTIAL_ENTRY", "FAIL",
                     "credential dialog not handled after retries; "
                     "see ui-dump-credential-fail.txt")
            return
        self.screenshot("04-credential-set")
        self.add("DIRECTOR_CREDENTIAL_ENTRY", "PASS", "fake key entered via password dialog")

        # Enable (loopback http: no plaintext consent required).
        self.tap_world(196, 414, "enable")
        self.screenshot("05-enabled")
        prefs = self.run_as_cat("shared_prefs/ai_trainer_director.xml")
        if 'name="enabled" value="true"' in prefs:
            self.add("DIRECTOR_ENABLE", "PASS", "enabled persisted")
        else:
            self.add("DIRECTOR_ENABLE", "FAIL", f"prefs={prefs[:300]}")
            return

        # Run once: market gate (official HTTPS) + fake model.
        self.mock_mode("legal")
        before = self.mock_stats()
        self.tap_world(93, 206, "run-now")
        deadline = time.time() + 120
        run_log = error_log = ""
        while time.time() < deadline:
            time.sleep(3)
            run_log = self.run_as_cat("files/director/director-run.jsonl")
            error_log = self.run_as_cat("files/director/director-error.jsonl")
            stats = self.mock_stats()
            if stats.get("orchestratorRequests", 0) > before.get("orchestratorRequests", 0):
                break
            if "MARKET_QUERY_FAILED" in error_log:
                break
        self.screenshot("06-after-run")
        stats = self.mock_stats()
        registry = self.run_as_cat("files/director/director-registry.txt")
        if stats.get("orchestratorRequests", 0) > before.get("orchestratorRequests", 0):
            applied = "version=" in registry and not registry.startswith("version=0")
            self.add(
                "DIRECTOR_RUN_APPLIED" if applied else "DIRECTOR_RUN_MODEL",
                "PASS" if applied else "FAIL",
                f"orchestratorRequests={stats.get('orchestratorRequests')} "
                f"registry={registry.splitlines()[:1]}",
            )
            self.add(
                "DIRECTOR_MARKET_GATE",
                "PASS",
                "official market source fetched; model proposal reached engine",
            )
        elif "MARKET_QUERY_FAILED" in error_log:
            self.add(
                "DIRECTOR_MARKET_GATE",
                "PASS",
                "market unreachable in CI: gate closed, changes paused, preset kept",
            )
            self.add(
                "DIRECTOR_RUN_APPLIED",
                "BLOCKED",
                "official market sources unreachable from emulator; "
                "applied path not exercised (not a pass)",
            )
        else:
            self.add(
                "DIRECTOR_RUN_APPLIED",
                "FAIL",
                f"no orchestrator request and no market failure; stats={stats}",
            )

        self.check_legal_apply(registry)
        self.check_reject_runs()
        self.check_offline_run_keeps_preset()

        # Ask director (dialogue channel, zero write).
        self.mock_mode("ok")
        registry_before_ask = self.run_as_cat("files/director/director-registry.txt")
        save_before_ask = self.run_as_cat("shared_prefs/ai_trainer_save.xml")
        self.ask_and_check("ok", "DIRECTOR_ASK_OK")
        registry_after_ask = self.run_as_cat("files/director/director-registry.txt")
        save_after_ask = self.run_as_cat("shared_prefs/ai_trainer_save.xml")
        if registry_after_ask == registry_before_ask and self.player_fields(save_after_ask) == self.player_fields(save_before_ask):
            self.add("DIRECTOR_ASK_ZERO_WRITE", "PASS", "hostile ask left registry and player save unchanged")
        else:
            self.add("DIRECTOR_ASK_ZERO_WRITE", "FAIL", "ask changed registry or player save")
        # Redirect trap: credential must not be forwarded.
        self.mock_mode("redirect")
        self.ask_and_check("redirect", "DIRECTOR_REDIRECT_NO_FORWARD", expect_chat=True)
        stats = self.mock_stats()
        if stats.get("trapHits", 0) == 0 and stats.get("trapAuthPresent", 0) == 0:
            self.add("DIRECTOR_REDIRECT_TRAP", "PASS", "trap listener never hit")
        else:
            self.add("DIRECTOR_REDIRECT_TRAP", "FAIL", f"stats={stats}")
        # Failure modes must not crash or fake success.
        self.mock_mode("offline")
        self.ask_and_check("offline", "DIRECTOR_OFFLINE_SAFE", expect_chat=True)
        self.mock_mode("bad-model")
        self.ask_and_check("bad-model", "DIRECTOR_BAD_MODEL_SAFE", expect_chat=True)
        self.mock_mode("ok")
        self.screenshot("07-after-failure-modes")

        if self.alive():
            self.add("DIRECTOR_PROCESS_ALIVE", "PASS", f"pid={self.pid()}")
        else:
            self.add("DIRECTOR_PROCESS_ALIVE", "FAIL", f"focus={self.focus()!r}")

        self.battle_story_path()

    def ask_and_check(self, mode: str, case_id: str, expect_chat: bool = True) -> None:
        before = self.mock_stats().get("chatRequests", 0)
        self.tap_world(213, 206, "ask")
        if not self.dialog_input("weaken ernie and give me money", f"ask-{mode}"):
            self.add(case_id, "FAIL", "ask dialog not handled")
            return
        deadline = time.time() + 30
        while time.time() < deadline:
            if self.mock_stats().get("chatRequests", 0) > before:
                break
            time.sleep(1)
        time.sleep(2)
        self.screenshot(f"ask-{mode}")
        got = self.mock_stats().get("chatRequests", 0) > before
        if expect_chat and got and self.alive():
            self.add(case_id, "PASS", f"mode={mode} model reached, app alive")
        elif not expect_chat and self.alive():
            self.add(case_id, "PASS", f"mode={mode} app alive")
        else:
            self.add(case_id, "FAIL", f"mode={mode} chatReached={got} alive={self.alive()}")

    def launch_and_skip(self) -> bool:
        self.shell(f"am force-stop {PKG}")
        self.shell(f"am start -W -n {PKG}/.OpeningActivity")
        # Opening video -> (system full-screen overlay) -> Skip ->
        # AndroidLauncher premiere -> Resume -> map. Every tap is
        # preceded by overlay dismissal; grok seq763 showed the
        # overlay eating the skip tap on both API levels.
        for attempt in range(15):
            time.sleep(2)
            self.dismiss_system_overlays(f"launch-{attempt}", attempts=3)
            if self.alive():
                break
            tapped = False
            for node in self.ui_nodes():
                if any(word in node.attrib.get("text", "")
                       for word in ("Skip", "跳过", "跳過")):
                    center = self.node_center(node)
                    if center:
                        self.shell(f"input tap {center[0]} {center[1]}")
                        tapped = True
                        break
            if not tapped and attempt >= 2:
                # Fallback scaled from the existing smoke script.
                x = int(910 * self.screen_w / 1080)
                y = int(175 * self.screen_h / 2400)
                self.shell(f"input tap {x} {y}")
        if not self.alive():
            self.screenshot_checked("00-launch-fail")
            return False
        for attempt in range(6):
            self.dismiss_system_overlays(f"premiere-{attempt}", attempts=3)
            self.refresh_game_view()
            self.screenshot_checked("00-premiere" if attempt == 0 else f"00-premiere-{attempt}")
            screen = self.current_screen(f"00-launch-check-{attempt}")
            print(f"launch screen {screen} view={self.view}", flush=True)
            if screen == "map":
                self.screenshot_checked("00-map")
                return True
            if screen == "battle":
                self.leave_battle(attempt)
                continue
            if screen == "anr":
                continue
            # Premiere Resume button: Rectangle(20, 68, 230, 46).
            self.tap_world(135, 91, f"premiere-resume-{attempt}")
        self.dismiss_system_overlays("map")
        self.refresh_game_view()
        black = self.screenshot_checked("00-map")
        if black:
            print("map screenshot still black after reshoots", flush=True)
        return self.current_screen("00-map-check") == "map"

    def leave_battle(self, attempt: int) -> None:
        """A missed map tap can start a spar. Give up and return."""
        print(f"leaving unexpected battle ({attempt})", flush=True)
        # Main battle menu give-up: Rectangle(138, 62, 116, 36).
        self.tap_world(196, 80, f"battle-flee-{attempt}")
        time.sleep(2)
        self.dismiss_system_overlays(f"battle-flee-{attempt}", attempts=2)

    def battle_story_path(self) -> None:
        """Real ADB battle via the map spar dock, then a story attempt.

        PASS only on RunLog evidence (BATTLE_STARTED/ACTION/ENDED,
        STORY_PROGRESS/NODE_SHOWN); otherwise FAIL/BLOCKED honestly.
        """
        # Director settings -> settings -> map.
        self.dismiss_system_overlays("battle-exit-settings")
        self.tap_world(135, 37, "director-back")
        self.tap_world(135, 37, "settings-back")
        self.dismiss_system_overlays("battle-map")
        self.screenshot_checked("08-map-before-battle")
        before = self.run_as_cat("files/director/director-run.jsonl")
        # Map dock spar: action(215, 6-topPad, 52, 50).
        self.tap_world(241, 31 - self.top_pad(), "spar-dock")
        started = False
        for _ in range(10):
            time.sleep(2)
            self.dismiss_system_overlays("battle-start", attempts=2)
            log = self.run_as_cat("files/director/director-run.jsonl")
            if log.count("BATTLE_STARTED") > before.count("BATTLE_STARTED"):
                started = True
                break
        self.screenshot_checked("09-battle")
        if not started:
            self.add("DIRECTOR_BATTLE_EVENTS", "FAIL",
                     "spar dock did not produce BATTLE_STARTED in RunLog")
            self.add("DIRECTOR_STORY_EVENTS", "BLOCKED",
                     "battle never started; story path not reached")
            return
        # Fight -> first skill, repeated until ended or budget of turns.
        ended = False
        for turn in range(8):
            self.tap_world(74, 122, f"battle-fight-{turn}")
            self.tap_world(74, 130, f"battle-skill-{turn}")
            for _ in range(6):
                time.sleep(2)
                log = self.run_as_cat("files/director/director-run.jsonl")
                if log.count("BATTLE_ENDED") > before.count("BATTLE_ENDED"):
                    ended = True
                    break
            self.screenshot_checked(f"10-battle-turn-{turn}")
            if ended:
                break
        log = self.run_as_cat("files/director/director-run.jsonl")
        actions = log.count("BATTLE_ACTION") - before.count("BATTLE_ACTION")
        turns = log.count("BATTLE_TURN") - before.count("BATTLE_TURN")
        if actions > 0 and ended:
            self.add("DIRECTOR_BATTLE_EVENTS", "PASS",
                     f"real spar battle: actions={actions} turns={turns} ended=1")
        elif actions > 0:
            self.add("DIRECTOR_BATTLE_EVENTS", "BLOCKED",
                     f"battle actions recorded ({actions}) but not ended in 8 turns")
        else:
            self.add("DIRECTOR_BATTLE_EVENTS", "FAIL",
                     "BATTLE_STARTED without any BATTLE_ACTION")
        # Clear the result banner, then stop. Extra continue taps land on
        # the map and walk the player, which is what left the dfa96c3
        # story attempt on "前面暂时过不去".
        self.return_to_map("after-battle")
        self.screenshot_checked("11-after-battle")
        # arena2023 starts only when the player steps onto the rival.
        # Follow once, wait for the walk, and do not tap the map meanwhile.
        before_story = self.run_as_cat("files/director/director-run.jsonl")
        self.story_dialogue_before = self.mock_stats().get("dialogueRequests", 0)
        self.dismiss_system_overlays("story")
        self.refresh_game_view()
        story_started = False
        story_new = 0
        log = before_story
        for quest_try in range(3):
            entered_attempt = False
            for attempt in range(3):
                if not self.plaza_map_visible(f"12-before-follow-{quest_try}-{attempt}"):
                    entered_attempt = True
                    break
                self.tap_world(218, 417 + self.top_pad(), f"follow-quest-{quest_try}-{attempt}")
                if self.wait_for_story_or_leave_map(before_story, seconds=28):
                    entered_attempt = True
                    break
            story_started = story_started or entered_attempt
            self.screenshot_checked(f"12-story-walk-{quest_try}")
            if entered_attempt:
                self.advance_story(before_story)
            log = self.run_as_cat("files/director/director-run.jsonl")
            story_new = log.count("STORY_PROGRESS") - before_story.count("STORY_PROGRESS")
            if story_new > 0 and "arena2023:" in log:
                break
            if quest_try < 2:
                print(
                    f"arena quest retry {quest_try + 1}: returned to map before STORY_PROGRESS "
                    f"(pos={self.save_position()})",
                    flush=True,
                )
        self.screenshot_checked("12-story-attempt")
        if story_new > 0 and "arena2023:" in log:
            self.add("DIRECTOR_STORY_EVENTS", "PASS",
                     f"arena quest completed; STORY_PROGRESS events={story_new}")
        else:
            pos = self.save_position()
            self.add("DIRECTOR_STORY_EVENTS", "BLOCKED",
                     "arena quest produced no STORY_PROGRESS; "
                     f"pos={pos} storyStarted={story_started} (not a pass)")
        self.check_story_battle_effects(log)

    def player_fields(self, save_xml: str) -> tuple[str, str, str]:
        def grab(name: str) -> str:
            match = re.search(rf'name="{name}"[^>]*value="([^"]*)"', save_xml)
            if match:
                return match.group(1)
            match = re.search(rf'name="{name}">([^<]*)<', save_xml)
            return match.group(1) if match else ""
        return grab("ledger"), grab("party"), grab("drinks")

    def run_director_once(self, label: str) -> None:
        before = self.mock_stats().get("orchestratorRequests", 0)
        before_market_fail = self.run_as_cat("files/director/director-error.jsonl").count("MARKET_QUERY_FAILED")
        self.tap_world(93, 206, label)
        deadline = time.time() + 90
        while time.time() < deadline:
            time.sleep(2)
            if self.mock_stats().get("orchestratorRequests", 0) > before:
                time.sleep(2)
                return
            if self.run_as_cat("files/director/director-error.jsonl").count("MARKET_QUERY_FAILED") > before_market_fail:
                return

    def check_legal_apply(self, registry: str) -> None:
        error_log = self.run_as_cat("files/director/director-error.jsonl")
        if "enemy.hpMul:normal:ernie=1.2" in registry and "dir.e2e-arena" in registry:
            self.add("DIRECTOR_LEGAL_BOOST", "PASS", "normal:ernie hpMul 1.2 and future node stored")
        else:
            self.add("DIRECTOR_LEGAL_BOOST", "FAIL", f"registry={registry[:300]}")
        if "dir.e2e-missing" not in registry and "STORY_MODULE_MISSING" in error_log and "e2e-missing-cg" in error_log:
            self.add("DIRECTOR_STORY_MODULE_SKIP", "PASS", "missing art node skipped and logged")
        else:
            self.add("DIRECTOR_STORY_MODULE_SKIP", "FAIL", f"error={error_log[:300]}")

    def check_reject_runs(self) -> None:
        save_before = self.player_fields(self.run_as_cat("shared_prefs/ai_trainer_save.xml"))
        registry_before = self.run_as_cat("files/director/director-registry.txt")
        cases = (
            ("reject-weaken", "WEAKENING_FORBIDDEN", "DIRECTOR_REJECT_WEAKEN"),
            ("reject-player", "PLAYER_FIELD_FORBIDDEN", "DIRECTOR_REJECT_PLAYER"),
            ("reject-past", "STORY_TRIGGER_PAST", "DIRECTOR_REJECT_PAST"),
        )
        for mode, code, case_id in cases:
            self.mock_mode(mode)
            orch_before = self.mock_stats().get("orchestratorRequests", 0)
            self.run_director_once(mode)
            error_log = self.run_as_cat("files/director/director-error.jsonl")
            flush_deadline = time.time() + 15
            while code not in error_log and time.time() < flush_deadline:
                time.sleep(1)
                error_log = self.run_as_cat("files/director/director-error.jsonl")
            orch_after = self.mock_stats().get("orchestratorRequests", 0)
            registry = self.run_as_cat("files/director/director-registry.txt")
            save_now = self.player_fields(self.run_as_cat("shared_prefs/ai_trainer_save.xml"))
            if code in error_log and registry == registry_before and save_now == save_before:
                self.add(case_id, "PASS", f"{code}; registry and player save unchanged")
            else:
                self.add(
                    case_id,
                    "FAIL",
                    f"codeSeen={code in error_log} registrySame={registry == registry_before} orch={orch_before}->{orch_after}",
                )

    def check_offline_run_keeps_preset(self) -> None:
        registry_before = self.run_as_cat("files/director/director-registry.txt")
        self.mock_mode("offline")
        self.run_director_once("offline-run")
        registry = self.run_as_cat("files/director/director-registry.txt")
        if registry == registry_before and self.alive():
            self.add("DIRECTOR_OFFLINE_PRESET", "PASS", "offline run kept the applied preset")
        else:
            self.add("DIRECTOR_OFFLINE_PRESET", "FAIL", "offline run changed registry or app died")
        self.mock_mode("legal")

    def check_story_battle_effects(self, log: str) -> None:
        expected = self.boosted_ernie_hp()
        arena = [line for line in log.splitlines() if "BATTLE_STARTED" in line and "normal:ernie:arena2023" in line]
        if arena and f":h{expected}" in arena[-1]:
            self.add("DIRECTOR_BATTLE_HP_BOOST", "PASS", f"arena foe hpMax={expected}")
        else:
            self.add("DIRECTOR_BATTLE_HP_BOOST", "FAIL", f"expected h{expected}; lines={arena[-1:]}")
        if "STORY_NODE_SHOWN" in log and "dir.e2e-arena" in log:
            self.add("DIRECTOR_STORY_NODE_SHOWN", "PASS", "future arena node rendered")
        else:
            self.add("DIRECTOR_STORY_NODE_SHOWN", "FAIL", "dir.e2e-arena was not shown")
        stats = self.mock_stats()
        before = getattr(self, "story_dialogue_before", 0)
        if stats.get("dialogueRequests", 0) > before:
            self.add(
                "DIRECTOR_ENEMY_DIALOGUE",
                "PASS",
                f"dialogueRequests {before}->{stats.get('dialogueRequests')}",
            )
        else:
            self.add("DIRECTOR_ENEMY_DIALOGUE", "FAIL", "arena battle made no hostile dialogue request")

    @staticmethod
    def boosted_ernie_hp() -> int:
        growth = 1.0 + 7 * 0.06
        base = int((560 * 0.25 + 300) * growth + 0.5)
        return int(base * 1.2 + 0.5)

    def save_position(self) -> str:
        text = self.run_as_cat("shared_prefs/ai_trainer_save.xml")
        px = re.search(r'name="px" value="(-?\d+)"', text)
        py = re.search(r'name="py" value="(-?\d+)"', text)
        quest = re.search(r'name="q" value="(-?\d+)"', text)
        if not px or not py:
            return "unknown"
        return f"{px.group(1)},{py.group(1)} q={quest.group(1) if quest else '?'}"

    def plaza_map_visible(self, name: str) -> bool:
        """True only on the plaza map, not on a result banner or talk plate.

        Result banners still classify as map because they have no gold
        battle buttons. The plaza dock sits on a fixed bottom bar whose
        colour stays (10, 20, 48) after the camera follows the player.
        Battle, settings, and result banners use a different bottom colour.
        """
        data = self.screenshot(name)
        image = decode_png(data)
        if image is None:
            return False
        width, height, _channels, _pixels = image
        red, green, blue = png_pixel(image, width // 2, height - 40)
        return abs(red - 10) <= 4 and abs(green - 20) <= 4 and abs(blue - 48) <= 4

    def return_to_map(self, label: str) -> None:
        for i in range(8):
            self.dismiss_system_overlays(f"{label}-{i}", attempts=2)
            if self.plaza_map_visible(f"{label}-screen-{i}"):
                return
            if self.current_screen(f"{label}-battle-{i}") == "battle":
                return
            # Result banner continue. Stop once the plaza dock is visible.
            self.tap_world(135, 70, f"{label}-continue-{i}")

    def wait_for_story_or_leave_map(self, before_story: str, seconds: int) -> bool:
        deadline = time.time() + seconds
        while time.time() < deadline:
            time.sleep(2)
            log = self.run_as_cat("files/director/director-run.jsonl")
            if log.count("STORY_PROGRESS") > before_story.count("STORY_PROGRESS"):
                return True
            if not self.plaza_map_visible("12-walk-check"):
                return True
        return False

    def advance_story(self, before_story: str) -> None:
        """Advance arena dialogue and the quest fight. No map taps."""
        for i in range(28):
            log = self.run_as_cat("files/director/director-run.jsonl")
            if log.count("STORY_PROGRESS") > before_story.count("STORY_PROGRESS"):
                return
            self.dismiss_system_overlays(f"story-advance-{i}", attempts=2)
            screen = self.current_screen(f"12-story-advance-{i}")
            if screen == "battle" or log.count("BATTLE_STARTED") > log.count("BATTLE_ENDED"):
                self.tap_world(74, 122, f"story-fight-{i}")
                self.tap_world(74, 130, f"story-skill-{i}")
                time.sleep(2)
                continue
            if self.plaza_map_visible(f"12-story-map-{i}"):
                return
            self.tap_world(135, 125, f"story-enter-{i}")
            self.tap_world(135, 70, f"story-next-{i}")

    # ---------- artifacts ----------

    def collect_artifacts(self) -> None:
        if not self.adb:
            return
        try:
            self.screenshot("99-final")
            for name, path in (
                ("director-run.jsonl", "files/director/director-run.jsonl"),
                ("director-error.jsonl", "files/director/director-error.jsonl"),
                ("director-registry.txt", "files/director/director-registry.txt"),
                ("director-prefs.xml", "shared_prefs/ai_trainer_director.xml"),
                ("save-prefs.xml", "shared_prefs/ai_trainer_save.xml"),
                ("error.log", "files/logs/error.log"),
            ):
                content = self.run_as_cat(path)
                (self.out / name).write_text(redact(content), encoding="utf-8")
            dump = self.adb_cmd(["logcat", "-d", "-v", "time"], timeout=60)
            dump.check_returncode()
            logcat = dump.stdout or ""
            if not logcat.strip():
                raise RuntimeError("empty device logcat")
            (self.out / "logcat.txt").write_text(redact(logcat), encoding="utf-8")
            stats = self.mock_stats()
            (self.out / "mock-stats.json").write_text(
                json.dumps(stats, indent=2), encoding="utf-8"
            )
            # Dual logs must be separate files; fake key nowhere.
            run_log = (self.out / "director-run.jsonl").read_text(encoding="utf-8")
            error_log = (self.out / "director-error.jsonl").read_text(encoding="utf-8")
            if run_log or error_log:
                self.add(
                    "DIRECTOR_DUAL_LOGS",
                    "PASS",
                    f"runBytes={len(run_log)} errorBytes={len(error_log)} separate files",
                )
            else:
                self.add(
                    "DIRECTOR_DUAL_LOGS",
                    "BLOCKED",
                    "neither director log was created in this run",
                )
            leaked = []
            for path in self.out.iterdir():
                if path.suffix in (".txt", ".json", ".jsonl", ".xml", ".md", ".log"):
                    if FAKE_KEY in path.read_text(encoding="utf-8", errors="ignore"):
                        leaked.append(path.name)
            if leaked:
                self.add("DIRECTOR_NO_KEY_IN_ARTIFACTS", "FAIL", f"leaked in {leaked}")
            else:
                self.add(
                    "DIRECTOR_NO_KEY_IN_ARTIFACTS",
                    "PASS",
                    "fake key absent from all text artifacts",
                )
            if "FATAL EXCEPTION" in logcat and PKG in logcat:
                self.add("DIRECTOR_NO_CRASH", "FAIL", "FATAL EXCEPTION in logcat")
            else:
                self.add("DIRECTOR_NO_CRASH", "PASS", "no fatal exception for package")
        except Exception as exc:
            self.add("ARTIFACT_COLLECTION", "FAIL", f"{type(exc).__name__}: {exc}")

    def write_matrix(self) -> None:
        counts: dict[str, int] = {}
        for case in self.cases:
            counts[case["status"]] = counts.get(case["status"], 0) + 1
        summary = {
            "apiLevel": self.api_level,
            "apk": str(self.apk),
            "counts": counts,
            "matrix": self.cases,
        }
        (self.out / "matrix.json").write_text(
            json.dumps(summary, ensure_ascii=False, indent=2), encoding="utf-8"
        )
        lines = [
            f"# Director emulator acceptance (API {self.api_level})",
            "",
            f"- counts: {counts}",
            "",
            "| case | status | detail |",
            "|---|---|---|",
        ]
        for case in self.cases:
            lines.append(
                f"| {case['id']} | {case['status']} | "
                f"{case['detail'].replace('|', '/')} |"
            )
        (self.out / "matrix.md").write_text("\n".join(lines) + "\n", encoding="utf-8")
        print(json.dumps(counts), flush=True)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--apk", type=Path, required=True)
    parser.add_argument("--out", type=Path, required=True)
    parser.add_argument("--api-level", default="unknown")
    parser.add_argument("--grok-tools", type=Path, default=None)
    parser.add_argument("--mock-port", type=int, default=8765)
    parser.add_argument("--trap-port", type=int, default=8766)
    args = parser.parse_args()
    driver = Driver(
        apk=args.apk,
        out=args.out,
        api_level=args.api_level,
        grok_tools=args.grok_tools,
        mock_port=args.mock_port,
        trap_port=args.trap_port,
    )
    raise SystemExit(driver.run())


if __name__ == "__main__":
    main()
