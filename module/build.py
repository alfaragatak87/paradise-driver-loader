"""build.py: rakit zip modul KernelSU/Magisk "Paradise Driver Root" yang sinkron dengan APK.

Sumber tunggal: versi dari app/build.gradle.kts, pdr.sh dari app/src/main/assets, APK dari hasil assembleDebug.
Jalankan dari root proyek setelah `./gradlew assembleDebug`:  python module/build.py
Hasil: releases/ksu/paradise-driver-root-v<versi>.zip dan module/update.json (untuk notifikasi pembaruan di manager).
"""
import json
import re
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MOD = ROOT / "module"
APK = ROOT / "app/build/outputs/apk/release/app-release.apk"
PDR = ROOT / "app/src/main/assets/pdr.sh"
REPO = "alfaragatak87/paradise-driver-loader"
FILES = ["customize.sh", "service.sh", "action.sh", "common.sh", "skip_mount", "banner.webp", "webroot/index.html", "webroot/style.css", "webroot/core.js", "webroot/app.js", "webroot/icon.webp",
         "META-INF/com/google/android/update-binary", "META-INF/com/google/android/updater-script"]


def app_version() -> tuple[str, str]:
    """Output: (versionName, versionCode) dari app/build.gradle.kts."""
    gradle = (ROOT / "app/build.gradle.kts").read_text(encoding="utf-8")
    name = re.search(r'versionName = "([^"]+)"', gradle).group(1)
    code = re.search(r"versionCode = (\d+)", gradle).group(1)
    return name, code


def lf(path: Path) -> bytes:
    """Skrip shell wajib LF (CRLF membuat sh di Android gagal)."""
    return path.read_bytes().replace(b"\r\n", b"\n")


def main() -> None:
    if not APK.exists():
        sys.exit("APK belum ada: jalankan ./gradlew assembleDebug dulu")
    name, code = app_version()
    prop = (MOD / "module.prop.in").read_text(encoding="utf-8").replace("@VERSION@", name).replace("@CODE@", code)
    out = ROOT / f"releases/ksu/paradise-driver-root-v{name}.zip"
    out.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
        z.writestr("module.prop", prop.replace("\r\n", "\n"))
        for f in FILES:
            z.writestr(f, lf(MOD / f))
        z.writestr("pdr.sh", lf(PDR))
        z.writestr("apk.code", code + "\n")
        z.write(APK, "paradise.apk")
    write_update_json(name, code)
    print(f"{out.relative_to(ROOT)}  (v{name}, versionCode {code}, {out.stat().st_size // 1024} KB)")


def write_update_json(name: str, code: str) -> None:
    """module/update.json: dibaca manager KernelSU/Magisk (updateJson) untuk memberi tahu & memasang versi baru."""
    data = {
        "version": f"v{name}",
        "versionCode": int(code),
        "zipUrl": f"https://github.com/{REPO}/releases/download/v{name}/paradise-driver-root-v{name}.zip",
        "changelog": f"https://raw.githubusercontent.com/{REPO}/main/CHANGELOG.md",
    }
    (MOD / "update.json").write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
