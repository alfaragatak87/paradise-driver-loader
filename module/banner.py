"""banner.py: membuat module/banner.webp (1280x640) untuk kartu modul di manager KernelSU Next.

Desain: gradasi ungu identitas app, pola jalur sirkuit tipis, ikon chip + petir di kanan, judul di kiri.
Digambar 2x lalu diperkecil supaya halus. Jalankan: python module/banner.py
"""
import math
import random
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

W, H, S = 1280, 640, 2  # ukuran akhir dan faktor supersampling
OUT = Path(__file__).resolve().parent / "banner.webp"
TOP, BOTTOM = (58, 37, 128), (14, 9, 36)
BOLT = (250, 204, 21)
FONT_BOLD = "C:/Windows/Fonts/segoeuib.ttf"
FONT_REG = "C:/Windows/Fonts/segoeui.ttf"


def gradient() -> Image.Image:
    """Latar gradasi diagonal ungu tua."""
    img = Image.new("RGB", (W * S, H * S))
    px = img.load()
    for y in range(H * S):
        for x in range(0, W * S, 4):
            k = min(1.0, (x * 0.35 + y) / (W * S * 0.35 + H * S))
            c = tuple(int(TOP[i] + (BOTTOM[i] - TOP[i]) * k) for i in range(3))
            for dx in range(4):
                if x + dx < W * S:
                    px[x + dx, y] = c
    return img


def glow(img: Image.Image, cx: int, cy: int, r: int, color, alpha: int) -> None:
    """Cahaya lembut di belakang ikon."""
    layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
    ImageDraw.Draw(layer).ellipse((cx - r, cy - r, cx + r, cy + r), fill=color + (alpha,))
    img.paste(layer.filter(ImageFilter.GaussianBlur(r // 2)), (0, 0), layer.filter(ImageFilter.GaussianBlur(r // 2)))


def circuits(img: Image.Image) -> None:
    """Pola jalur sirkuit tipis (garis siku + titik) dengan transparansi rendah."""
    rnd = random.Random(7)
    layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    step = 40 * S
    for _ in range(46):
        x = rnd.randrange(0, W * S, step)
        y = rnd.randrange(0, H * S, step)
        pts = [(x, y)]
        for _ in range(rnd.randint(2, 4)):
            lx, ly = pts[-1]
            if rnd.random() < 0.5:
                pts.append((lx + rnd.choice([-1, 1]) * step * rnd.randint(1, 4), ly))
            else:
                pts.append((lx, ly + rnd.choice([-1, 1]) * step * rnd.randint(1, 3)))
        d.line(pts, fill=(170, 150, 255, 38), width=2 * S, joint="curve")
        ex, ey = pts[-1]
        d.ellipse((ex - 5 * S, ey - 5 * S, ex + 5 * S, ey + 5 * S), outline=(190, 170, 255, 70), width=2 * S)
    img.paste(layer, (0, 0), layer)


def chip(img: Image.Image, cx: int, cy: int, size: int) -> None:
    """Ikon chip putih dengan pin dan petir kuning (sama dengan ikon app)."""
    d = ImageDraw.Draw(img)
    half, w = size // 2, max(6, size // 22)
    d.rounded_rectangle((cx - half, cy - half, cx + half, cy + half), radius=size // 5, outline="white", width=w)
    pin, gap = size // 6, size // 3.2
    for i in (-1, 0, 1):
        o = int(i * gap)
        d.line((cx + o, cy - half - pin, cx + o, cy - half - w), fill="white", width=w)
        d.line((cx + o, cy + half + w, cx + o, cy + half + pin), fill="white", width=w)
        d.line((cx - half - pin, cy + o, cx - half - w, cy + o), fill="white", width=w)
        d.line((cx + half + w, cy + o, cx + half + pin, cy + o), fill="white", width=w)
    u = size / 40  # petir dalam satuan ikon 40x40 (pusat 20,20)
    bolt = [(22.5, 6), (10, 22.5), (18, 22.5), (15, 34), (28, 17.5), (20, 17.5)]
    d.polygon([(cx + (x - 20) * u, cy + (y - 20) * u) for x, y in bolt], fill=BOLT)


def texts(img: Image.Image) -> None:
    """Judul, subjudul, dan label platform di sisi kiri."""
    d = ImageDraw.Draw(img)
    x = 84 * S
    d.text((x, 196 * S), "PARADISE", font=ImageFont.truetype(FONT_BOLD, 34 * S), fill=(196, 181, 253))
    d.text((x, 236 * S), "Driver Root", font=ImageFont.truetype(FONT_BOLD, 96 * S), fill="white")
    d.text((x, 362 * S), "Kernel driver & script loader for rooted Android",
           font=ImageFont.truetype(FONT_REG, 30 * S), fill=(214, 208, 240))
    tag = ImageFont.truetype(FONT_BOLD, 24 * S)
    tx = x
    for label in ("KernelSU", "Magisk", "APatch"):
        tw = d.textlength(label, font=tag)
        d.rounded_rectangle((tx, 428 * S, tx + tw + 36 * S, 472 * S), radius=22 * S,
                            fill=(52, 34, 112), outline=(167, 139, 250), width=2 * S)
        d.text((tx + 18 * S, 432 * S), label, font=tag, fill=(233, 228, 255))
        tx += tw + 52 * S


def main() -> None:
    img = gradient()
    circuits(img)
    cx, cy = 1010 * S, 320 * S
    glow(img, cx, cy, 320 * S, (139, 92, 246), 160)
    glow(img, cx, cy, 130 * S, BOLT, 55)
    chip(img, cx, cy, 250 * S)
    texts(img)
    img = img.resize((W, H), Image.LANCZOS)
    img.save(OUT, "WEBP", quality=88, method=6)
    print(f"{OUT.name}: {W}x{H}, {OUT.stat().st_size // 1024} KB")


if __name__ == "__main__":
    main()
