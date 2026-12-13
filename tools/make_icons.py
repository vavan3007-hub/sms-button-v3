"""Генерация PNG-иконок приложения из простой векторной геометрии.

Запуск (из корня проекта):
    python tools/make_icons.py
"""
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app" / "src" / "main" / "res"
BRAND = (15, 123, 79, 255)
WHITE = (255, 255, 255, 255)
SCALE = 4
DENSITIES = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}


def draw_icon(size: int, round_icon: bool) -> Image.Image:
    side = size * SCALE
    image = Image.new("RGBA", (side, side), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)

    if round_icon:
        draw.ellipse((0, 0, side - 1, side - 1), fill=BRAND)
    else:
        draw.rounded_rectangle((0, 0, side - 1, side - 1), radius=int(side * 0.22), fill=BRAND)

    left, right = int(side * 0.20), int(side * 0.80)
    top, bottom = int(side * 0.24), int(side * 0.63)
    draw.rounded_rectangle(
        (left, top, right, bottom), radius=int(side * 0.10), fill=WHITE
    )
    tail = [
        (int(side * 0.29), bottom - int(side * 0.01)),
        (int(side * 0.29), int(side * 0.78)),
        (int(side * 0.43), bottom - int(side * 0.01)),
    ]
    draw.polygon(tail, fill=WHITE)

    dot_y = (top + bottom) // 2
    dot_r = int(side * 0.034)
    for fx in (0.375, 0.50, 0.625):
        cx = int(side * fx)
        draw.ellipse((cx - dot_r, dot_y - dot_r, cx + dot_r, dot_y + dot_r), fill=BRAND)

    return image.resize((size, size), Image.LANCZOS)


def main() -> None:
    for density, size in DENSITIES.items():
        folder = RES / f"mipmap-{density}"
        folder.mkdir(parents=True, exist_ok=True)
        draw_icon(size, round_icon=False).save(folder / "ic_launcher.png")
        draw_icon(size, round_icon=True).save(folder / "ic_launcher_round.png")
        print(f"{density}: {size}x{size}")


if __name__ == "__main__":
    main()
