#!/usr/bin/env python3
"""Remove bundled character theme media so all 8 packages are download-on-demand."""
from pathlib import Path
import shutil
ROOT = Path(__file__).resolve().parents[1]
main = ROOT / 'ZalithLauncher' / 'src' / 'main'
raw = main / 'res' / 'raw'
for i in range(1, 9):
    f = raw / f'cloud_wall_{i}.mp4'
    if f.exists():
        f.unlink()
assets = main / 'assets' / 'themes'
for i in range(1, 9):
    d = assets / f't{i}'
    if d.exists():
        shutil.rmtree(d)
print('Removed old bundled theme artwork/wallpapers (1..8).')
print('Kept assets/themes/catalog.json and README_PACKAGES.md.')
