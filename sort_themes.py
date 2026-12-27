#!/usr/bin/env python3
"""
Build-time auto-sorter for Cloud Launcher APK.
Drop ALL downloaded theme files (.mp4, .webm, .gif, .webp, .png, .jpg, .jpeg)
into the single folder:
    themes_inbox/

Then run manually from the repository root before the Gradle build:
    python3 sort_themes.py

Every file is automatically sorted into the exact APK paths:
    Main BG   -> ZalithLauncher/src/main/res/raw/cloud_wall_{1..8}.mp4  (MP4 only, copied losslessly)
    Card slot -> ZalithLauncher/src/main/assets/themes/t{1..8}/{slot}.{ext}

Slots: sidebar | welcome | version | account | picture
"""

import os
import shutil
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent
INBOX = ROOT / "themes_inbox"
RES_RAW = ROOT / "ZalithLauncher" / "src" / "main" / "res" / "raw"
ASSETS_THEMES = ROOT / "ZalithLauncher" / "src" / "main" / "assets" / "themes"

MEDIA_EXTS = {".mp4", ".webm", ".gif", ".webp", ".png", ".jpg", ".jpeg"}
CARD_SLOTS = ["sidebar", "welcome", "version", "account", "picture"]
# Keep the on-disk asset slots stable so existing user media is not reassigned.
PHYSICAL_THEME_NUMBER = {1: 1, 2: 3, 3: 2, 4: 4, 5: 5, 6: 6, 7: 7, 8: 8}

# Theme 1..8 keywords matching ThemeManager.NAMES
THEME_KEYWORDS = [
    (1, "Sung Jin-Woo", ["jinwoo", "jin-woo", "jin_woo", "solo", "beru", "monarch", "shadow-king"]),
    (2, "Gojo Satoru", ["gojo", "satoru", "hollow", "infinity", "jjk"]),
    (3, "Ryomen Sukuna", ["sukuna", "ryomen", "jogo", "curses", "malevolent"]),
    (4, "Killua Zoldyck", ["killua", "zoldyck", "godspeed", "hxh", "hunter-x"]),
    (5, "Raiden Shogun", ["raiden", "shogun", "magatsu", "eternity", "engulfing", "genshin"]),
    (6, "Makima", ["makima", "chainsaw", "control-devil"]),
    (7, "2B", ["2b", "nier", "yorha", "blindfold", "kitsune"]),
    (8, "Boa Hancock", ["boa", "hancock", "one-piece", "onepiece", "stampede"]),
]


def detect_theme(lower_name: str):
    for num, display, kws in THEME_KEYWORDS:
        if any(kw in lower_name for kw in kws):
            return num, display
    return None, None


def detect_slot(lower_name: str):
    if any(k in lower_name for k in ["sidebar", "_side", "-side"]):
        return "sidebar"
    if any(k in lower_name for k in ["welcome", "java"]):
        return "welcome"
    if any(k in lower_name for k in ["version", "_ver", "-ver", "play"]):
        return "version"
    if any(k in lower_name for k in ["account", "_acc", "-acc"]):
        return "account"
    if any(k in lower_name for k in ["picture", "_pic", "-pic"]):
        return "picture"
    if any(k in lower_name for k in ["main", "_bg", "-bg", "wall"]):
        return "main"
    return None


def slot_exists(theme_num: int, slot: str) -> bool:
    physical = PHYSICAL_THEME_NUMBER.get(theme_num, theme_num)
    if slot == "main":
        return any((RES_RAW / f"cloud_wall_{physical}{ext}").is_file() for ext in MEDIA_EXTS)
    tdir = ASSETS_THEMES / f"t{physical}"
    if not tdir.is_dir():
        return False
    for ext in MEDIA_EXTS:
        if (tdir / f"{slot}{ext}").is_file():
            return True
    return False


def next_empty_slot(theme_num: int, ext: str, used: set):
    if ext == ".mp4" and (theme_num, "main") not in used and not slot_exists(theme_num, "main"):
        return "main"
    for s in CARD_SLOTS:
        if (theme_num, s) not in used and not slot_exists(theme_num, s):
            return s
    return None


def has_ffmpeg() -> bool:
    return shutil.which("ffmpeg") is not None


def place_main(src: Path, dest_dir: Path, theme_num: int) -> Path:
    """Copy an MP4 byte for byte; --compress never touches main wallpapers."""
    dest_dir.mkdir(parents=True, exist_ok=True)
    base = f"cloud_wall_{PHYSICAL_THEME_NUMBER.get(theme_num, theme_num)}"
    dest = dest_dir / f"{base}.mp4"
    shutil.copy2(src, dest)
    # Remove stale variants so Android resource names do not become ambiguous.
    for old_ext in MEDIA_EXTS - {".mp4"}:
        (dest_dir / f"{base}{old_ext}").unlink(missing_ok=True)
    return dest


def place_card(src: Path, dest_dir: Path, slot: str, compress: bool) -> Path:
    dest_dir.mkdir(parents=True, exist_ok=True)
    # Remove any older extension for the same slot
    for old_ext in MEDIA_EXTS:
        old = dest_dir / f"{slot}{old_ext}"
        if old.is_file():
            old.unlink()

    ext = src.suffix.lower()
    if compress and has_ffmpeg() and ext in {".mp4", ".webm", ".gif"}:
        out_webp = dest_dir / f"{slot}.webp"
        cmd = [
            "ffmpeg", "-y", "-t", "4", "-i", str(src),
            "-vf", "scale='min(540,iw)':-2,fps=15",
            "-loop", "0", "-q:v", "60", str(out_webp)
        ]
        if subprocess.run(cmd, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL).returncode == 0:
            return out_webp

    dest = dest_dir / f"{slot}{ext}"
    shutil.copy2(src, dest)
    return dest


def main():
    dry_run = "--dry-run" in sys.argv
    compress = "--compress" in sys.argv

    if not INBOX.is_dir():
        print("themes_inbox/ not found — nothing to sort.")
        return

    files = sorted(
        f for f in INBOX.iterdir()
        if f.is_file() and f.suffix.lower() in MEDIA_EXTS
    )
    if not files:
        print("themes_inbox/ is empty — nothing to sort.")
        return

    used = set()
    sorted_count = 0
    skipped = []

    for f in files:
        lower = f.name.lower()
        t_num, t_name = detect_theme(lower)
        if t_num is None:
            skipped.append(f.name)
            continue

        slot = detect_slot(lower)
        if slot is None:
            slot = next_empty_slot(t_num, f.suffix.lower(), used)
        if slot is None or (t_num, slot) in used:
            skipped.append(f"{f.name} (no free slot or duplicate slot)")
            continue
        if slot == "main" and f.suffix.lower() != ".mp4":
            skipped.append(f"{f.name} (main wallpaper must be MP4)")
            continue
        used.add((t_num, slot))

        if slot == "main":
            physical = PHYSICAL_THEME_NUMBER.get(t_num, t_num)
            dest = RES_RAW / f"cloud_wall_{physical}.mp4"
            print(f"[T{t_num} {t_name}] {f.name}  ->  {dest.relative_to(ROOT)}")
            if not dry_run:
                place_main(f, RES_RAW, t_num)
        else:
            physical = PHYSICAL_THEME_NUMBER.get(t_num, t_num)
            tdir = ASSETS_THEMES / f"t{physical}"
            dest_label = tdir / f"{slot}{'.webp' if (compress and f.suffix.lower() in {'.mp4', '.webm', '.gif'}) else f.suffix.lower()}"
            print(f"[T{t_num} {t_name}] {f.name}  ->  {dest_label.relative_to(ROOT)}")
            if not dry_run:
                place_card(f, tdir, slot, compress)
        sorted_count += 1

    print(f"\nDone: {sorted_count} file(s) sorted into APK resources.")
    if skipped:
        print("Skipped:", ", ".join(skipped))


if __name__ == "__main__":
    main()
