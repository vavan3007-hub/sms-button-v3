"""Собирает чистый архив проекта (без build/, .gradle/, APK и мусора).

Запуск:
    python tools/package_zip.py
"""
from __future__ import annotations

import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT.parent / "sms-button-v3.zip"

EXCLUDE_DIRS = {"build", ".gradle", ".git", "__pycache__", ".idea", "captures"}
EXCLUDE_FILES = {"app-debug.apk", "sms-button-debug-apk.zip", "local.properties"}


def main() -> None:
    if OUT.exists():
        OUT.unlink()

    with zipfile.ZipFile(OUT, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as archive:
        for path in sorted(ROOT.rglob("*")):
            if not path.is_file():
                continue
            relative = path.relative_to(ROOT)
            if any(part in EXCLUDE_DIRS for part in relative.parts):
                continue
            if relative.name in EXCLUDE_FILES or relative.suffix == ".pyc":
                continue
            archive.write(path, relative.as_posix())

    print(f"{OUT}: {OUT.stat().st_size} bytes")


if __name__ == "__main__":
    main()
