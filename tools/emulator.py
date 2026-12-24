"""Throwaway emulator for checks that must not reach real players' data.

    python tools/emulator.py run [--size 1080x2400] [--port 5554]   # stays running: start it in the background
    python tools/emulator.py prepare [--port 5554] [--online]       # waits for boot, blocks servers, installs the debug APK
    python tools/emulator.py stop [--port 5554]                     # shuts it down; "run" then deletes its files

"prepare" sends Firebase, analytics and ad hosts to 127.0.0.1 inside the emulator, so test runs
stay out of the leaderboard, daily stats, Analytics and Crashlytics. Music still loads.
"""

import argparse
import os
import pathlib
import platform
import re
import subprocess
import sys
import tempfile
import time

ROOT = pathlib.Path(__file__).resolve().parent.parent
APK = ROOT / "app" / "build" / "outputs" / "apk" / "debug" / "app-debug.apk"
EXE = ".exe" if os.name == "nt" else ""
BLOCKED = """
firestore.googleapis.com identitytoolkit.googleapis.com securetoken.googleapis.com
app-measurement.com region1.app-measurement.com www.google-analytics.com ssl.google-analytics.com
firebaselogging.googleapis.com firebaselogging-pa.googleapis.com firebaseinstallations.googleapis.com
firebase-settings.crashlytics.com crashlyticsreports-pa.googleapis.com
yandexadexchange.net an.yandex.ru adsdk.yandex.ru adfox.yandex.ru startup.mobile.yandex.net
report.appmetrica.yandex.net googleads.g.doubleclick.net pagead2.googlesyndication.com
""".split()


def sdk():
    for name in ("ANDROID_HOME", "ANDROID_SDK_ROOT"):
        if os.environ.get(name):
            return pathlib.Path(os.environ[name])
    found = re.search(r"^sdk\.dir=(.*)$", (ROOT / "local.properties").read_text(encoding="utf-8"), re.M)
    if not found:
        sys.exit("Android SDK not found: set ANDROID_HOME")
    return pathlib.Path(found.group(1).strip().replace("\\:", ":").replace("\\\\", "\\"))


def system_image():
    """An installed image of this computer's type. Play Store images give no root, so they are skipped."""
    arm = platform.machine().lower() in ("arm64", "aarch64")
    for abi in ["arm64-v8a"] if arm else ["x86_64", "x86"]:
        for image in sorted(sdk().glob(f"system-images/android-*/*/{abi}"), reverse=True):
            if "playstore" not in image.parent.name:
                return image
    sys.exit("No system image without Play Store is installed (Android Studio, SDK Manager, a Google APIs image)")


def run(args):
    image = system_image()
    width, height = args.size.split("x")
    with tempfile.TemporaryDirectory(prefix="quiz_avd_", ignore_cleanup_errors=True) as temp:
        home = pathlib.Path(temp)
        avd = home / "quiz.avd"
        avd.mkdir()
        target = image.parent.parent.name
        (home / "quiz.ini").write_text(f"avd.ini.encoding=UTF-8\npath={avd}\ntarget={target}\n", encoding="utf-8")
        config = {
            "AvdId": "quiz", "PlayStore.enabled": "false", "avd.ini.encoding": "UTF-8",
            "abi.type": image.name, "hw.cpu.arch": {"arm64-v8a": "arm64"}.get(image.name, image.name),
            "hw.cpu.ncore": 4, "hw.ramSize": 2048, "disk.dataPartition.size": "4G",
            "hw.gpu.enabled": "yes", "hw.gpu.mode": "swiftshader_indirect", "hw.keyboard": "yes",
            "hw.lcd.width": width, "hw.lcd.height": height, "hw.lcd.density": args.density,
            "image.sysdir.1": image.relative_to(sdk()).as_posix() + "/", "tag.id": image.parent.name,
        }
        (avd / "config.ini").write_text("".join(f"{k}={v}\n" for k, v in config.items()), encoding="utf-8")
        env = {**os.environ, "ANDROID_AVD_HOME": str(home), "ANDROID_SDK_ROOT": str(sdk())}
        print(f"{image.relative_to(sdk())}, {args.size}, emulator-{args.port}", flush=True)
        return subprocess.run(
            [str(sdk() / "emulator" / f"emulator{EXE}"), "-avd", "quiz", "-port", str(args.port), "-no-window",
             "-no-audio", "-no-boot-anim", "-no-snapshot", "-gpu", "swiftshader_indirect"], env=env,
        ).returncode


def adb(args, *command, check=True):
    done = subprocess.run(
        [str(sdk() / "platform-tools" / f"adb{EXE}"), "-s", f"emulator-{args.port}", *command],
        capture_output=True, text=True, encoding="utf-8", errors="replace", timeout=120,
    )
    if check and done.returncode:
        sys.exit(f"adb {' '.join(command)}: {done.stdout}{done.stderr}")
    return (done.stdout + done.stderr).strip()


def prepare(args):
    if not args.no_install and not APK.exists():
        sys.exit("No debug APK: run ./gradlew :app:assembleDebug first")
    deadline = time.time() + 110
    while adb(args, "shell", "getprop", "sys.boot_completed", check=False) != "1":
        if time.time() > deadline:
            sys.exit("The emulator is not up yet, run this again")
        time.sleep(2)
    if not args.online:
        adb(args, "root")
        time.sleep(2)
        adb(args, "wait-for-device")
        with tempfile.TemporaryDirectory() as temp:
            hosts = pathlib.Path(temp) / "hosts"
            hosts.write_text("127.0.0.1 localhost\n" + "".join(f"127.0.0.1 {h}\n" for h in BLOCKED), newline="\n")
            adb(args, "push", str(hosts), "/data/local/tmp/hosts")
        adb(args, "shell", "chmod 644 /data/local/tmp/hosts; chcon u:object_r:system_file:s0 /data/local/tmp/hosts; "
                           "mount -o bind /data/local/tmp/hosts /system/etc/hosts")
        for host in ("firestore.googleapis.com", "app-measurement.com"):
            if "127.0.0.1" not in adb(args, "shell", f"ping -c1 -W1 {host}", check=False):
                sys.exit(f"{host} is NOT blocked, do not run tests: they would reach real data")
        print("Firebase, analytics and ads are blocked")
    if not args.no_install:
        print(adb(args, "install", "-r", str(APK)).splitlines()[-1])
    adb(args, "logcat", "-b", "crash", "-c")


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("action", choices=["run", "prepare", "stop"])
    parser.add_argument("--port", type=int, default=5554, help="even number; a second emulator takes 5556")
    parser.add_argument("--size", default="1080x2400")
    parser.add_argument("--density", type=int, default=420)
    parser.add_argument("--online", action="store_true", help="leave real servers reachable")
    parser.add_argument("--no-install", action="store_true")
    args = parser.parse_args()
    if args.action == "run":
        sys.exit(run(args))
    if args.action == "prepare":
        prepare(args)
    else:
        print(adb(args, "emu", "kill"))


if __name__ == "__main__":
    main()
