"""Tiny adb + uiautomator helper used by the Daily Challenge regression suite.

No third-party deps: drives the device with `adb shell input` and reads the
screen via `uiautomator dump`. Compose Text nodes show up in the dump with their
`text` attribute, so we can locate elements by visible (Russian) text.
"""

from __future__ import annotations

import os
import re
import shutil
import subprocess
import time
import xml.etree.ElementTree as ET
from dataclasses import dataclass
from pathlib import Path

PACKAGE = "kz.yers.quiz"


def find_adb() -> str:
    for env in ("ADB",):
        if os.environ.get(env):
            return os.environ[env]
    for env in ("ANDROID_HOME", "ANDROID_SDK_ROOT"):
        root = os.environ.get(env)
        if root:
            cand = Path(root) / "platform-tools" / ("adb.exe" if os.name == "nt" else "adb")
            if cand.exists():
                return str(cand)
    # Fall back to sdk.dir from the project's local.properties.
    props = Path(__file__).resolve().parents[2] / "local.properties"
    if props.exists():
        m = re.search(r"^sdk\.dir=(.*)$", props.read_text(encoding="utf-8"), re.M)
        if m:
            sdk = m.group(1).strip().replace("\\:", ":").replace("\\\\", "\\")
            cand = Path(sdk) / "platform-tools" / ("adb.exe" if os.name == "nt" else "adb")
            if cand.exists():
                return str(cand)
    found = shutil.which("adb")
    if found:
        return found
    raise RuntimeError("adb not found: set ADB or ANDROID_HOME")


@dataclass
class Node:
    text: str
    desc: str
    clickable: bool
    bounds: tuple[int, int, int, int]

    @property
    def center(self) -> tuple[int, int]:
        l, t, r, b = self.bounds
        return (l + r) // 2, (t + b) // 2


def png_pixel(data: bytes, x: int, y: int) -> tuple[int, int, int]:
    """Read one RGB pixel from an 8-bit RGB/RGBA PNG (what `screencap -p` writes). No Pillow needed."""
    import struct
    import zlib

    pos, idat, width, height, ctype = 8, b"", 0, 0, 6
    while pos < len(data):
        length, kind = struct.unpack(">I4s", data[pos : pos + 8])
        chunk = data[pos + 8 : pos + 8 + length]
        if kind == b"IHDR":
            width, height, _depth, ctype = struct.unpack(">IIBB", chunk[:10])
        elif kind == b"IDAT":
            idat += chunk
        pos += 12 + length
    bpp = 4 if ctype == 6 else 3
    raw = zlib.decompress(idat)
    stride = width * bpp
    prev = bytearray(stride)
    for row in range(y + 1):
        start = row * (stride + 1)
        ftype, line = raw[start], bytearray(raw[start + 1 : start + 1 + stride])
        for i in range(stride):
            a = line[i - bpp] if i >= bpp else 0
            b = prev[i]
            c = prev[i - bpp] if i >= bpp else 0
            if ftype == 1:
                line[i] = (line[i] + a) & 0xFF
            elif ftype == 2:
                line[i] = (line[i] + b) & 0xFF
            elif ftype == 3:
                line[i] = (line[i] + (a + b) // 2) & 0xFF
            elif ftype == 4:
                p = a + b - c
                pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
                pr = a if pa <= pb and pa <= pc else (b if pb <= pc else c)
                line[i] = (line[i] + pr) & 0xFF
        prev = line
    o = x * bpp
    return prev[o], prev[o + 1], prev[o + 2]


_BOUNDS = re.compile(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]")


class Device:
    def __init__(self, serial: str | None = None):
        self.adb = find_adb()
        self.serial = serial

    # ---- raw adb -------------------------------------------------------
    def run(self, *args: str, check: bool = True, timeout: int = 60) -> str:
        cmd = [self.adb] + (["-s", self.serial] if self.serial else []) + list(args)
        res = subprocess.run(cmd, capture_output=True, timeout=timeout)
        out = res.stdout.decode("utf-8", "replace")
        if check and res.returncode != 0:
            raise RuntimeError(f"{' '.join(cmd)} failed: {res.stderr.decode('utf-8', 'replace')}")
        return out

    def shell(self, cmd: str, check: bool = True) -> str:
        return self.run("shell", cmd, check=check)

    # ---- app lifecycle -------------------------------------------------
    def install(self, apk: str) -> None:
        self.run("install", "-r", "-t", apk, timeout=300)

    def clear_data(self) -> None:
        self.shell(f"pm clear {PACKAGE}")
        # Pre-grant notifications so the Android 13+ runtime prompt doesn't block the UI.
        self.shell(f"pm grant {PACKAGE} android.permission.POST_NOTIFICATIONS", check=False)

    def launch(self) -> None:
        self.shell(f"monkey -p {PACKAGE} -c android.intent.category.LAUNCHER 1")

    def force_stop(self) -> None:
        self.shell(f"am force-stop {PACKAGE}")

    def is_app_alive(self) -> bool:
        return bool(self.shell(f"pidof {PACKAGE}", check=False).strip())

    def foreground_package(self) -> str:
        out = self.shell("dumpsys window | grep -E 'mCurrentFocus|mFocusedApp'", check=False)
        return out

    # ---- screen --------------------------------------------------------
    def screenshot(self, path: Path) -> Path:
        path.parent.mkdir(parents=True, exist_ok=True)
        cmd = [self.adb] + (["-s", self.serial] if self.serial else []) + ["exec-out", "screencap", "-p"]
        data = subprocess.run(cmd, capture_output=True, timeout=30).stdout
        path.write_bytes(data)
        return path

    def pixel(self, png: Path, x: int, y: int) -> tuple[int, int, int]:
        return png_pixel(png.read_bytes(), x, y)

    def dump(self) -> list[Node]:
        last_err = None
        for _ in range(4):
            try:
                # A failed dump leaves the old file behind; reading it would show the previous screen.
                self.shell("rm -f /sdcard/qa_ui.xml; uiautomator dump /sdcard/qa_ui.xml")
                xml = self.shell("cat /sdcard/qa_ui.xml")
                xml = xml[xml.find("<?xml"):]
                root = ET.fromstring(xml)
                nodes = []
                for el in root.iter("node"):
                    m = _BOUNDS.match(el.get("bounds", ""))
                    if not m:
                        continue
                    nodes.append(
                        Node(
                            text=el.get("text", ""),
                            desc=el.get("content-desc", ""),
                            clickable=el.get("clickable") == "true",
                            bounds=tuple(int(x) for x in m.groups()),
                        )
                    )
                return nodes
            except Exception as e:  # uiautomator occasionally fails while animating
                last_err = e
                time.sleep(0.7)
        raise RuntimeError(f"uiautomator dump failed: {last_err}")

    def texts(self) -> list[str]:
        return [n.text for n in self.dump() if n.text]

    def find(self, pattern: str, nodes: list[Node] | None = None) -> Node | None:
        rx = re.compile(pattern, re.I | re.S)
        for n in nodes if nodes is not None else self.dump():
            if (n.text and rx.search(n.text)) or (n.desc and rx.search(n.desc)):
                return n
        return None

    def wait_for(self, pattern: str, timeout: float = 15.0) -> Node:
        deadline = time.time() + timeout
        while time.time() < deadline:
            n = self.find(pattern)
            if n:
                return n
            time.sleep(0.5)
        raise AssertionError(f"Timed out waiting for /{pattern}/. Screen texts: {self.texts()}")

    def wait_any(self, patterns: list[str], timeout: float = 15.0) -> tuple[str, Node]:
        deadline = time.time() + timeout
        while time.time() < deadline:
            nodes = self.dump()
            for p in patterns:
                n = self.find(p, nodes)
                if n:
                    return p, n
            time.sleep(0.5)
        raise AssertionError(f"Timed out waiting for any of {patterns}. Screen texts: {self.texts()}")

    # ---- input ---------------------------------------------------------
    def tap(self, x: int, y: int) -> None:
        self.shell(f"input tap {x} {y}")

    def tap_node(self, node: Node) -> None:
        self.tap(*node.center)

    def tap_text(self, pattern: str, timeout: float = 15.0) -> None:
        self.tap_node(self.wait_for(pattern, timeout))

    def back(self) -> None:
        self.shell("input keyevent KEYCODE_BACK")

    def swipe_up(self) -> None:
        self.shell("input swipe 540 1800 540 700 300")

    def set_network(self, enabled: bool) -> None:
        state = "enable" if enabled else "disable"
        self.shell(f"svc wifi {state}", check=False)
        self.shell(f"svc data {state}", check=False)

    def logcat_clear(self) -> None:
        self.run("logcat", "-c", check=False)

    def logcat_crashes(self) -> str:
        out = self.run("logcat", "-d", "-b", "crash", check=False)
        return out if PACKAGE in out else ""
