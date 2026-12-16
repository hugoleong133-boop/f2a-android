#!/usr/bin/env python3
"""从母图生成 Android 圆角图标全套。

产出:
  mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher.png        圆角方形 (48/72/96/144/192)
  mipmap-{...}/ic_launcher_round.png                            圆形
  mipmap-{...}/ic_launcher_foreground.png   adaptive 前景 108dp (108/162/216/324/432)
"""
import sys
from pathlib import Path
from PIL import Image, ImageDraw

SRC = Path(sys.argv[1])
RES = Path(sys.argv[2])

DENS = [("mdpi", 48, 108), ("hdpi", 72, 162), ("xhdpi", 96, 216), ("xxhdpi", 144, 324), ("xxxhdpi", 192, 432)]


def rounded(im: Image.Image, size: int, radius_ratio: float = 0.22) -> Image.Image:
    """圆角方形：alpha 遮罩圆角矩形。"""
    sq = im.resize((size, size), Image.LANCZOS).convert("RGBA")
    mask = Image.new("L", (size, size), 0)
    d = ImageDraw.Draw(mask)
    r = int(size * radius_ratio)
    d.rounded_rectangle([0, 0, size - 1, size - 1], radius=r, fill=255)
    out = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    out.paste(sq, (0, 0), mask)
    return out


def circle(im: Image.Image, size: int) -> Image.Image:
    sq = im.resize((size, size), Image.LANCZOS).convert("RGBA")
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).ellipse([0, 0, size - 1, size - 1], fill=255)
    out = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    out.paste(sq, (0, 0), mask)
    return out


def foreground(im: Image.Image, size: int) -> Image.Image:
    """adaptive 前景 108dp：黑底 + 中间 ~72/108 的图，四周留安全区。"""
    canvas = Image.new("RGBA", (size, size), (0, 0, 0, 255))
    inner = int(size * 72 / 108)
    img = im.resize((inner, inner), Image.LANCZOS).convert("RGBA")
    off = (size - inner) // 2
    canvas.paste(img, (off, off))
    return canvas.convert("RGB")


def main():
    im = Image.open(SRC).convert("RGB")
    w, h = im.size
    if w != h:
        s = min(w, h)
        im = im.crop(((w - s) // 2, (h - s) // 2, (w + s) // 2, (h + s) // 2))

    for name, legacy, fg in DENS:
        d = RES / f"mipmap-{name}"
        d.mkdir(parents=True, exist_ok=True)
        rounded(im, legacy).save(d / "ic_launcher.png", "PNG", optimize=True)
        circle(im, legacy).save(d / "ic_launcher_round.png", "PNG", optimize=True)
        foreground(im, fg).save(d / "ic_launcher_foreground.png", "PNG", optimize=True)
        print(name, legacy, fg)
    print("android icons done")


if __name__ == "__main__":
    main()
