"""banner.py: membuat gambar modul KernelSU: module/banner.webp (1280x640) dan module/webroot/icon.webp (512x512).

Manager KernelSU Next menaruh banner di belakang teks kartu (sisi kiri) dan meredupkannya,
jadi visual utama diletakkan di kanan dengan warna terang & kontras tinggi; sisi kiri dibuat tenang.
Digambar 2x lalu diperkecil supaya halus. Jalankan: python module/banner.py
"""
import random
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

S = 2  # faktor supersampling
HERE = Path(__file__).resolve().parent
BANNER, ICON = HERE / "banner.webp", HERE / "webroot" / "icon.webp"
DEEP, VIOLET, MAGENTA = (17, 12, 46), (109, 40, 217), (192, 38, 211)
BOLT = (253, 224, 71)
FONT_BOLD = "C:/Windows/Fonts/segoeuib.ttf"


def gradient(w: int, h: int) -> Image.Image:
    """Gradasi horizontal: gelap tenang di kiri, ungu-magenta terang di kanan."""
    img = Image.new("RGB", (w, h))
    d = ImageDraw.Draw(img)
    for x in range(w):
        k = x / (w - 1)
        if k < 0.55:
            c0, c1, t = DEEP, VIOLET, (k / 0.55) ** 1.6
        else:
            c0, c1, t = VIOLET, MAGENTA, (k - 0.55) / 0.45
        d.line((x, 0, x, h), fill=tuple(int(c0[i] + (c1[i] - c0[i]) * t) for i in range(3)))
    return img


def blur_layer(size, draw_fn, radius: int) -> Image.Image:
    layer = Image.new("RGBA", size, (0, 0, 0, 0))
    draw_fn(ImageDraw.Draw(layer))
    return layer.filter(ImageFilter.GaussianBlur(radius))


def glow(img: Image.Image, cx: int, cy: int, r: int, color, alpha: int) -> None:
    """Cahaya lembut berbentuk lingkaran."""
    layer = blur_layer(img.size, lambda d: d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=color + (alpha,)), r // 2)
    img.paste(layer, (0, 0), layer)


def traces(img: Image.Image, cx: int, cy: int, half: int) -> None:
    """Jalur sirkuit yang keluar dari pin chip, dengan titik ujung bercahaya."""
    rnd = random.Random(11)
    layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    step, w = 34 * S, 3 * S
    for side in ("l", "r", "t", "b"):
        for i in (-1, 0, 1):
            o = i * half // 2
            x, y = {"l": (cx - half - 40 * S, cy + o), "r": (cx + half + 40 * S, cy + o),
                    "t": (cx + o, cy - half - 40 * S), "b": (cx + o, cy + half + 40 * S)}[side]
            pts = [(x, y)]
            for n in range(rnd.randint(2, 3)):
                lx, ly = pts[-1]
                length = step * rnd.randint(1, 3)
                if (side in "lr") == (n % 2 == 0):
                    lx += -length if side == "l" else length if side == "r" else 0
                    if side in "tb":
                        lx += rnd.choice([-1, 1]) * length
                else:
                    ly += -length if side == "t" else length if side == "b" else rnd.choice([-1, 1]) * length
                pts.append((lx, ly))
            d.line(pts, fill=(233, 213, 255, 150), width=w, joint="curve")
            ex, ey = pts[-1]
            d.ellipse((ex - 7 * S, ey - 7 * S, ex + 7 * S, ey + 7 * S), fill=(250, 232, 255, 230))
    img.paste(layer.filter(ImageFilter.GaussianBlur(S)), (0, 0), layer.filter(ImageFilter.GaussianBlur(S)))
    img.paste(layer, (0, 0), layer)


def chip(img: Image.Image, cx: int, cy: int, size: int) -> None:
    """Chip putih tebal + petir kuning (identitas ikon app)."""
    d = ImageDraw.Draw(img)
    half, w = size // 2, max(8, size // 18)
    d.rounded_rectangle((cx - half, cy - half, cx + half, cy + half), radius=size // 5,
                        fill=(30, 16, 70), outline="white", width=w)
    pin, gap = size // 5, size // 3.2
    for i in (-1, 0, 1):
        o = int(i * gap)
        for (x1, y1, x2, y2) in ((cx + o, cy - half - pin, cx + o, cy - half), (cx + o, cy + half, cx + o, cy + half + pin),
                                 (cx - half - pin, cy + o, cx - half, cy + o), (cx + half, cy + o, cx + half + pin, cy + o)):
            d.line((x1, y1, x2, y2), fill="white", width=w)
    u = size / 40
    bolt = [(22.5, 6), (10, 22.5), (18, 22.5), (15, 34), (28, 17.5), (20, 17.5)]
    pts = [(cx + (x - 20) * u, cy + (y - 20) * u) for x, y in bolt]
    halo = blur_layer(img.size, lambda dd: dd.polygon(pts, fill=BOLT + (255,)), size // 10)
    img.paste(halo, (0, 0), halo)
    d.polygon(pts, fill=BOLT)


def make_banner() -> None:
    w, h = 1280 * S, 640 * S
    img = gradient(w, h)
    cx, cy, size = 960 * S, 320 * S, 230 * S
    glow(img, cx, cy, 330 * S, (232, 121, 249), 110)
    traces(img, cx, cy, size // 2 + size // 5)
    glow(img, cx, cy, 170 * S, (255, 255, 255), 45)
    chip(img, cx, cy, size)
    d = ImageDraw.Draw(img)
    d.text((70 * S, 540 * S), "PARADISE DRIVER ROOT", font=ImageFont.truetype(FONT_BOLD, 30 * S), fill=(167, 139, 250))
    img.resize((1280, 640), Image.LANCZOS).save(BANNER, "WEBP", quality=90, method=6)


def make_icon() -> None:
    n = 512 * S
    img = Image.new("RGBA", (n, n), (0, 0, 0, 0))
    bg = gradient(n, n).convert("RGBA")
    mask = Image.new("L", (n, n), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, n - 1, n - 1), radius=n // 4, fill=255)
    img.paste(bg, (0, 0), mask)
    chip(img, n // 2, n // 2, n // 2)
    ICON.parent.mkdir(exist_ok=True)
    img.resize((512, 512), Image.LANCZOS).save(ICON, "WEBP", quality=92, method=6)


if __name__ == "__main__":
    make_banner()
    make_icon()
    print(f"{BANNER.name} {BANNER.stat().st_size // 1024} KB, {ICON.name} {ICON.stat().st_size // 1024} KB")
