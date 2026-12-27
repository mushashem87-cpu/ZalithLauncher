#!/usr/bin/env python3
"""Build one theme ZIP for Cloud Launcher.

usage: python make_theme_package.py <theme-id> <folder> [output-folder]
The folder holds six files named main, sidebar, welcome, version, account, picture
(any supported extension, e.g. main.mp4, sidebar.jpg).
ids: jinwoo gojo sukuna killua raiden makima 2b boa
"""
import hashlib, json, os, sys, zipfile

IDS = ["jinwoo", "gojo", "sukuna", "killua", "raiden", "makima", "2b", "boa"]
SLOTS = ["main", "sidebar", "welcome", "version", "account", "picture"]
IMAGES = [".webp", ".png", ".jpg", ".jpeg", ".gif", ".mp4", ".webm"]
MAIN = [".mp4", ".webm", ".webp", ".png", ".jpg"]


def main():
    if len(sys.argv) < 3 or sys.argv[1] not in IDS:
        sys.exit(__doc__)
    theme, folder = sys.argv[1], sys.argv[2]
    out_dir = sys.argv[3] if len(sys.argv) > 3 else "."
    files = {}
    for name in os.listdir(folder):
        slot, ext = os.path.splitext(name)
        allowed = MAIN if slot.lower() == "main" else IMAGES
        if slot.lower() in SLOTS and ext.lower() in allowed:
            if slot.lower() in files:
                sys.exit("Two files for slot " + slot.lower())
            files[slot.lower()] = name
    missing = [s for s in SLOTS if s not in files]
    if missing:
        sys.exit("Missing: " + ", ".join(missing))
    total = 0
    for slot, name in files.items():
        size = os.path.getsize(os.path.join(folder, name))
        if size < 512:
            sys.exit(name + " is too small or empty")
        total += size
    if total > 180 * 1024 * 1024:
        sys.exit("Package is over 180 MB")
    os.makedirs(out_dir, exist_ok=True)
    out = os.path.join(out_dir, theme + ".zip")
    with zipfile.ZipFile(out, "w", zipfile.ZIP_STORED) as z:
        z.writestr("theme.json", json.dumps({"id": theme, "files": files}, indent=2))
        for name in files.values():
            z.write(os.path.join(folder, name), name)
    with open(out, "rb") as f:
        digest = hashlib.sha256(f.read()).hexdigest()
    print("OK:", out, "\nsha256 (optional, for catalog.json):", digest)


if __name__ == "__main__":
    main()
