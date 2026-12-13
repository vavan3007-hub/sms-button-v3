"""Рендер макета интерфейса в docs/preview.png (без Android SDK).

Запуск:
    python tools/make_preview.py
"""
from __future__ import annotations

from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "docs" / "preview.png"

S = 2  # суперсэмплинг
W, H = 1320, 1000
SW, SH = 340, 720

BRAND = (15, 123, 79)
BRAND_SOFT = (227, 245, 236)
INK = (20, 25, 21)
MUTED = (107, 114, 128)
LINE = (227, 231, 235)
BG = (241, 244, 240)
FIELD_BORDER = (200, 207, 201)
MSG_BG = (238, 242, 246)
WHITE = (255, 255, 255)

FONT_DIR = Path("C:/Windows/Fonts")
REG = str(FONT_DIR / "segoeui.ttf")
BOLD = str(FONT_DIR / "segoeuib.ttf")
LIGHT = str(FONT_DIR / "segoeuil.ttf")

_font_cache: dict[tuple[str, int], ImageFont.FreeTypeFont] = {}


def font(path: str, size: float) -> ImageFont.FreeTypeFont:
    key = (path, int(size * 10))
    if key not in _font_cache:
        _font_cache[key] = ImageFont.truetype(path, int(round(size * S)))
    return _font_cache[key]


class Canvas:
    def __init__(self, image: Image.Image) -> None:
        self.image = image
        self.draw = ImageDraw.Draw(image)

    def rect(self, x, y, w, h, fill, radius=0, outline=None, width=1) -> None:
        box = [x * S, y * S, (x + w) * S - 1, (y + h) * S - 1]
        if radius:
            self.draw.rounded_rectangle(box, radius=radius * S, fill=fill, outline=outline, width=int(width * S))
        else:
            self.draw.rectangle(box, fill=fill, outline=outline, width=int(width * S))

    def text(self, x, y, value, f, fill, anchor="la") -> None:
        self.draw.text((x * S, y * S), value, font=f, fill=fill, anchor=anchor)

    def width(self, value, f) -> float:
        return self.draw.textlength(value, font=f) / S

    def wrap(self, value, f, max_w) -> list[str]:
        lines: list[str] = []
        current = ""
        for word in value.split():
            candidate = f"{current} {word}".strip()
            if self.width(candidate, f) <= max_w or not current:
                current = candidate
            else:
                lines.append(current)
                current = word
        if current:
            lines.append(current)
        return lines

    def paragraph(self, x, y, value, f, fill, max_w, line_h, max_lines=None) -> float:
        lines = self.wrap(value, f, max_w)
        if max_lines and len(lines) > max_lines:
            lines = lines[:max_lines]
        for line in lines:
            self.text(x, y, line, f, fill)
            y += line_h
        return y

    def dim(self, alpha: int = 150) -> None:
        overlay = Image.new("RGBA", self.image.size, (6, 12, 9, alpha))
        self.image.alpha_composite(overlay)


def bubble(c: Canvas, cx, cy, size, color) -> None:
    w = size
    h = size * 0.72
    x = cx - w / 2
    y = cy - h / 2 - size * 0.06
    c.rect(x, y, w, h, color, radius=size * 0.2)
    c.draw.polygon(
        [
            ((x + w * 0.22) * S, (y + h - 1) * S),
            ((x + w * 0.22) * S, (y + h + size * 0.26) * S),
            ((x + w * 0.46) * S, (y + h - 1) * S),
        ],
        fill=color,
    )


def status_bar(c: Canvas, dark: bool) -> None:
    color = (17, 17, 17) if dark else (255, 255, 255)
    c.text(16, 6, "9:41", font(BOLD, 10), color)
    for i in range(2):
        c.rect(278 + i * 14, 9, 12, 6, color, radius=1)
    c.rect(306, 8, 14, 8, None, radius=2, outline=color, width=1)
    c.rect(307.5, 9.5, 9, 5, color, radius=1)
    c.rect(321, 10.5, 2, 3, color, radius=1)


def gradient(w: int, h: int) -> Image.Image:
    top, mid, bottom = (15, 61, 36), (16, 109, 70), (10, 46, 30)
    img = Image.new("RGB", (1, h))
    px = img.load()
    for i in range(h):
        t = i / (h - 1)
        if t < 0.55:
            k, a, b = t / 0.55, top, mid
        else:
            k, a, b = (t - 0.55) / 0.45, mid, bottom
        px[0, i] = tuple(int(a[j] + (b[j] - a[j]) * k) for j in range(3))
    return img.resize((w, h))


def settings_screen(c: Canvas) -> None:
    c.rect(0, 0, SW, SH, BG)
    status_bar(c, dark=True)
    top = 26

    c.rect(16, top + 14, 44, 44, BRAND, radius=13)
    bubble(c, 38, top + 36, 22, WHITE)
    c.text(72, top + 13, "SMS-кнопка", font(BOLD, 19), INK)
    c.text(72, top + 39, "До трёх кнопок с подтверждением", font(REG, 8.5), MUTED)

    # Кнопки
    cy = top + 68
    c.rect(16, cy, 308, 314, WHITE, radius=18, outline=LINE, width=1)
    c.text(28, cy + 12, "Кнопки", font(BOLD, 13), INK)
    c.text(28, cy + 31, "До трёх кнопок: у каждой свой номер и текст", font(REG, 7.5), MUTED)

    for i in range(3):
        x = 28 + i * 94
        if i == 0:
            c.rect(x, cy + 46, 88, 26, BRAND, radius=9)
            c.text(x + 44, cy + 53, "1", font(BOLD, 10), WHITE, anchor="ma")
        else:
            c.rect(x, cy + 46, 88, 26, None, radius=9, outline=FIELD_BORDER, width=1)
            c.text(x + 44, cy + 53, str(i + 1), font(BOLD, 10), INK, anchor="ma")

    c.text(28, cy + 82, "Кнопка 1", font(BOLD, 10.5), INK)

    c.rect(28, cy + 98, 284, 36, WHITE, radius=10, outline=FIELD_BORDER, width=1)
    c.text(36, cy + 103, "Номер телефона", font(REG, 7), MUTED)
    c.text(36, cy + 113, "+7 999 123-45-67", font(REG, 10.5), INK)

    c.rect(28, cy + 140, 284, 50, WHITE, radius=10, outline=FIELD_BORDER, width=1)
    c.text(36, cy + 145, "Текст сообщения", font(REG, 7), MUTED)
    c.paragraph(
        36, cy + 155,
        "Здравствуйте! Ваш заказ №1234 готов к выдаче.",
        font(REG, 9), INK, 268, 10.5, max_lines=2,
    )
    c.text(312, cy + 194, "Символов: 42 · SMS: 1", font(REG, 7.5), MUTED, anchor="ra")

    c.rect(28, cy + 208, 284, 38, BRAND, radius=11)
    c.text(170, cy + 217, "Сохранить", font(BOLD, 10.5), WHITE, anchor="ma")
    c.rect(28, cy + 254, 284, 38, None, radius=11, outline=(185, 201, 192), width=1)
    c.text(170, cy + 263, "Проверить отправку", font(BOLD, 10.5), BRAND, anchor="ma")

    # Разрешение
    cy = top + 392
    c.rect(16, cy, 308, 118, WHITE, radius=18, outline=LINE, width=1)
    c.text(28, cy + 12, "Разрешение на SMS", font(BOLD, 13), INK)
    c.paragraph(
        28, cy + 32,
        "Не выдано — отправка пойдёт через приложение «Сообщения».",
        font(REG, 8.5), INK, 284, 11, max_lines=2,
    )
    c.paragraph(
        28, cy + 54,
        "На Android 13+ SMS для приложений не из Play заблокированы. Включить можно через ⋮ → «Разрешить ограниченные настройки».",
        font(REG, 7.5), MUTED, 284, 9.5, max_lines=3,
    )
    c.text(28, cy + 98, "Настройки приложения", font(BOLD, 8.5), BRAND)

    # Поведение
    cy = top + 520
    c.rect(16, cy, 308, 100, WHITE, radius=18, outline=LINE, width=1)
    c.text(28, cy + 12, "Поведение", font(BOLD, 13), INK)
    c.text(28, cy + 36, "Спрашивать подтверждение", font(REG, 10), INK)
    c.rect(272, cy + 33, 34, 18, BRAND, radius=9)
    c.draw.ellipse(
        [(272 + 20) * S, (cy + 35) * S, (272 + 32) * S, (cy + 47) * S],
        fill=WHITE,
    )
    c.paragraph(
        28, cy + 58,
        "Выключите, чтобы виджет сразу открывал «Сообщения» с готовым текстом.",
        font(REG, 7.5), MUTED, 284, 9.5, max_lines=2,
    )

    c.rect(110, 706, 120, 4, (203, 209, 204), radius=2)


ICON_COLORS = [
    (91, 124, 156), (176, 124, 96), (122, 140, 110), (140, 120, 160),
    (78, 140, 134), (124, 135, 148), (176, 138, 78), (168, 112, 122),
    (96, 128, 108), (150, 130, 150), (110, 140, 170), (180, 150, 110),
]


def app_tile(c: Canvas, x: float, y: float, size: float, color, variant: int) -> None:
    c.rect(x, y, size, size, color, radius=size * 0.29)
    light = tuple(min(255, int(ch * 0.7 + 85)) for ch in color)
    cx, cy = x + size * 0.5, y + size * 0.5
    if variant % 3 == 0:
        c.draw.ellipse(
            [(cx - size * 0.17) * S, (cy - size * 0.17) * S,
             (cx + size * 0.17) * S, (cy + size * 0.17) * S],
            fill=light,
        )
    elif variant % 3 == 1:
        c.rect(cx - size * 0.18, cy - size * 0.18, size * 0.36, size * 0.36, light, radius=size * 0.1)
    else:
        for i in range(3):
            c.rect(cx - size * 0.2, cy - size * 0.14 + i * size * 0.12, size * 0.4, size * 0.06, light, radius=2)


def sms_tile(c: Canvas, x: float, y: float, label: str, size: float = 56) -> None:
    c.rect(x, y, size, size, BRAND, radius=size * 0.30)
    bubble(c, x + size * 0.5, y + size * 0.38, size * 0.44, WHITE)
    c.text(x + size * 0.5, y + size * 0.62, label, font(BOLD, 6.5), WHITE, anchor="ma")


def home_screen(c: Canvas) -> None:
    c.image.paste(gradient(SW * S, SH * S), (0, 0))
    status_bar(c, dark=False)
    c.text(170, 54, "9:41", font(LIGHT, 52), WHITE, anchor="ma")
    c.text(170, 112, "четверг, 11 декабря", font(REG, 9.5), WHITE, anchor="ma")

    cols = 4
    step = 68
    left = (SW - (cols - 1) * step - 56) / 2
    top = 186
    ours = {2: "SMS 1", 5: "SMS 2", 8: "SMS 3"}
    for row in range(3):
        for col in range(cols):
            index = row * cols + col
            x = left + col * step
            y = top + row * 74
            if index in ours:
                sms_tile(c, x, y, ours[index])
            else:
                app_tile(c, x, y, 56, ICON_COLORS[index % len(ICON_COLORS)], index)

    for col in range(4):
        app_tile(
            c,
            left + col * step,
            612,
            56,
            ICON_COLORS[(col + 5) % len(ICON_COLORS)],
            col + 7,
        )

    c.rect(110, 706, 120, 4, (235, 242, 237), radius=2)


def confirm_screen(c: Canvas) -> None:
    home_screen(c)
    c.dim(150)

    dx, dy, dw, dh = 20, 208, 300, 300
    c.rect(dx, dy, dw, dh, WHITE, radius=22)
    inner = dx + 16

    bubble(c, inner + 9, dy + 22, 15, BRAND)
    c.text(inner + 22, dy + 13, "Отправить SMS?", font(BOLD, 16), INK)
    c.text(inner + 22, dy + 34, "Проверьте номер и текст", font(REG, 8.5), MUTED)
    c.rect(inner, dy + 50, dw - 32, 1, LINE)

    c.text(inner, dy + 58, "НОМЕР", font(BOLD, 7), MUTED)
    c.text(inner, dy + 68, "+7 999 123-45-67", font(BOLD, 13), INK)

    c.text(inner, dy + 94, "ТЕКСТ", font(BOLD, 7), MUTED)
    c.rect(inner, dy + 106, dw - 32, 54, MSG_BG, radius=11)
    c.paragraph(
        inner + 9, dy + 113,
        "Здравствуйте! Ваш заказ №1234 готов к выдаче.",
        font(REG, 9), INK, dw - 50, 11, max_lines=3,
    )
    c.text(inner, dy + 168, "1 SMS · 42 симв.", font(REG, 7.5), MUTED)
    c.paragraph(
        inner, dy + 180,
        "Разрешение на SMS не выдано, поэтому откроется приложение «Сообщения» с готовым номером и текстом.",
        font(REG, 7.5), MUTED, dw - 32, 9.5, max_lines=3,
    )

    send_w = 140
    send_x = dx + dw - 16 - send_w
    c.rect(send_x, dy + 250, send_w, 32, BRAND, radius=10)
    c.text(send_x + send_w / 2, dy + 258, "Открыть «Сообщения»", font(BOLD, 8.5), WHITE, anchor="ma")
    c.text(send_x - 12, dy + 258, "Отмена", font(BOLD, 9), BRAND, anchor="ra")


def render(draw_fn) -> Image.Image:
    img = Image.new("RGBA", (SW * S, SH * S), (0, 0, 0, 0))
    draw_fn(Canvas(img))
    mask = Image.new("L", img.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle(
        [0, 0, img.size[0] - 1, img.size[1] - 1], radius=36 * S, fill=255
    )
    img.putalpha(mask)
    return img


def phone(c: Canvas, x: float, y: float) -> tuple[float, float]:
    c.rect(x, y, 360, 740, (13, 18, 16), radius=44)
    c.rect(x + 10, y + 10, SW, SH, WHITE, radius=36)
    return x + 10, y + 10


def main() -> None:
    image = Image.new("RGBA", (W * S, H * S), BG + (255,))
    c = Canvas(image)

    c.text(55, 44, "SMS-кнопка", font(BOLD, 30), INK)
    c.text(55, 82, "Макет: три кнопки, виджеты-иконки и отправка через «Сообщения»",
           font(REG, 12.5), MUTED)

    for x, render_fn in (
        (55, settings_screen),
        (480, home_screen),
        (905, confirm_screen),
    ):
        px, py = phone(c, x, 125)
        screen = render(render_fn)
        image.paste(screen, (int(px * S), int(py * S)), screen)

    c.text(235, 885, "Настройки: три кнопки, номер и текст", font(REG, 10.5), MUTED, anchor="ma")
    c.text(660, 885, "Три виджета-иконки в общей сетке", font(REG, 10.5), MUTED, anchor="ma")
    c.text(1085, 885, "Подтверждение и переход в «Сообщения»", font(REG, 10.5), MUTED, anchor="ma")

    c.text(55, 930, "Если разрешение на SMS недоступно, сообщение откроется в «Сообщениях» — останется нажать «Отправить».",
           font(REG, 11), MUTED)

    OUT.parent.mkdir(parents=True, exist_ok=True)
    image.convert("RGB").resize((W, H), Image.LANCZOS).save(OUT)
    print(f"Сохранено: {OUT}")


if __name__ == "__main__":
    main()
