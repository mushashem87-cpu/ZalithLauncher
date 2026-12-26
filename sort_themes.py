#!/usr/bin/env python3
"""
Build-time auto-sorter for Cloud Launcher APK.
Drop ALL downloaded theme files (.mp4, .webm, .gif, .webp, .png, .jpg, .jpeg)
into the single folder:
    themes_inbox/

Then run (automatically in GitHub Actions before Gradle build):
    python3 sort_themes.py

Every file is automatically sorted into the exact APK paths:
    Main BG   -> ZalithLauncher/src/main/res/raw/cloud_wall_{1..8}.mp4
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

# Theme 1..8 keywords matching ThemeManager.NAMES
THEME_KEYWORDS = [
    (1, "Sung Jin-Woo", ["jinwoo", "jin-woo", "jin_woo", "solo", "beru", "monarch", "shadow-king"]),
    (2, "Ryomen Sukuna", ["sukuna", "ryomen", "jogo", "curses", "malevolent"]),
    (3, "Gojo Satoru", ["gojo", "satoru", "hollow", "infinity", "jjk"]),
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
    if slot == "main":
        return (RES_RAW / f"cloud_wall_{theme_num}.mp4").is_file()
    tdir = ASSETS_THEMES / f"t{theme_num}"
    if not tdir.is_dir():
        return False
    for ext in MEDIA_EXTS:
        if (tdir / f"{slot}{ext}").is_file():
            return True
    return False


def next_empty_slot(theme_num: int, ext: str, used: set) -> str:
    if ext in {".mp4", ".webm"} and (theme_num, "main") not in used and not slot_exists(theme_num, "main"):
        return "main"
    for s in CARD_SLOTS:
        if (theme_num, s) not in used and not slot_exists(theme_num, s):
            return s
    return "main" if ext in {".mp4", ".webm"} else "picture"


def has_ffmpeg() -> bool:
    return shutil.which("ffmpeg") is not None


def place_main(src: Path, dest: Path, compress: bool):
    dest.parent.mkdir(parents=True, exist_ok=True)
    if compress and has_ffmpeg() and src.suffix.lower() in {".mp4", ".webm", ".gif"}:
        cmd = [
            "ffmpeg", "-y", "-i", str(src),
            "-vf", "scale='min(1280,iw)':-2,fps=24",
            "-c:v", "libx264", "-crf", "28", "-preset", "fast",
            "-an", "-movflags", "+faststart", str(dest)
        ]
        if subprocess.run(cmd, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL).returncode == 0:
            return
    shutil.copy2(src, dest)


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
        used.add((t_num, slot))

        if slot == "main":
            dest = RES_RAW / f"cloud_wall_{t_num}.mp4"
            print(f"[T{t_num} {t_name}] {f.name}  ->  {dest.relative_to(ROOT)}")
            if not dry_run:
                place_main(f, dest, compress)
        else:
            tdir = ASSETS_THEMES / f"t{t_num}"
            dest_label = tdir / f"{slot}{'.webp' if (compress and f.suffix.lower() in {'.mp4', '.webm', '.gif'}) else f.suffix.lower()}"
            print(f"[T{t_num} {t_name}] {f.name}  ->  {dest_label.relative_to(ROOT)}")
            if not dry_run:
                place_card(f, tdir, slot, compress)
        sorted_count += 1

    print(f"\nDone: {sorted_count} file(s) sorted into APK resources.")
    if skipped:
        print("Skipped (no matching character keyword):", ", ".join(skipped))


if __name__ == "__main__":
    main()
