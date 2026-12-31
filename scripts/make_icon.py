#!/usr/bin/env python3
"""生成动账应用图标前景图（三环居中版）。
所有圆环以画布正中心为圆心；输出各密度 drawable-{m..xxxh}dpi/ic_launcher_foreground.png。
用法: python3 make_icon.py
"""
from PIL import Image, ImageDraw
import os

RES = os.path.join(os.path.dirname(__file__), '..', 'app', 'src', 'main', 'res')

# 基准：108dp 自适应图标，xxxhdpi = 432px；4x 超采样抗锯齿
BASE = 432
SS = 4  # supersample
S = BASE * SS

ORANGE_TOP = (252, 130, 66)
ORANGE_BOT = (248, 55, 33)
DARK = (26, 36, 44)

# 环半径（基准 432 坐标，圆心 = 画布中心）
# 蒙版可见窗口半径约 144（66.6% 窗口），绿环外缘缩到 ~129，
# 让橙色外环在上下左右各可见约 15px
SCALE = 0.88
R_CORE = int(52 * SCALE)      # 深色圆心 → 45
R_BLUE = int(90 * SCALE)      # 蓝环外缘 → 79
R_DARK2 = int(100 * SCALE)    # 蓝/绿之间描边外缘 → 88
R_GREEN = int(138 * SCALE)    # 绿环外缘 → 121
R_DARK3 = int(146 * SCALE)    # 绿环外描边外缘 → 128
R_OUT_MID = 210               # 最外黑描边中线（蒙版外，仅装饰）
R_OUT_W = 12                  # 最外黑描边宽度


def lerp(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def make(size):
    im = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    c = S / 2

    # 橙色渐变圆角方形底（全画布出血，蒙版外不可见）
    grad = Image.new('RGBA', (1, S))
    for y in range(S):
        grad.putpixel((0, y), lerp(ORANGE_TOP, ORANGE_BOT, y / (S - 1)) + (255,))
    grad = grad.resize((S, S))
    mask_sq = Image.new('L', (S, S), 0)
    ImageDraw.Draw(mask_sq).rounded_rectangle(
        [int(-S * 0.06), int(-S * 0.06), int(S * 1.06), int(S * 1.06)],
        radius=int(S * 0.26), fill=255)
    im.paste(grad, (0, 0), mask_sq)

    def disc(r, color):
        d.ellipse([c - r, c - r, c + r, c + r], fill=color)

    # 由外向内叠圆：描边 → 绿 → 描边 → 蓝 → 圆心
    disc(R_DARK3 * SS, DARK)
    disc(R_GREEN * SS, (155, 231, 76, 255))
    disc(R_DARK2 * SS, DARK)
    disc(R_BLUE * SS, (61, 224, 244, 255))
    disc(R_CORE * SS, DARK)

    # 最外圈黑描边（圆环，非实心）
    r_out = R_OUT_MID * SS
    d.ellipse([c - r_out - R_OUT_W * SS / 2, c - r_out - R_OUT_W * SS / 2,
               c + r_out + R_OUT_W * SS / 2, c + r_out + R_OUT_W * SS / 2],
              outline=DARK, width=int(R_OUT_W * SS))

    return im.resize((size, size), Image.LANCZOS)


SIZES = {
    'mdpi': 108, 'hdpi': 162, 'xhdpi': 216, 'xxhdpi': 324, 'xxxhdpi': 432,
}

if __name__ == '__main__':
    for dpi, size in SIZES.items():
        folder = os.path.join(RES, f'drawable-{dpi}')
        os.makedirs(folder, exist_ok=True)
        out = os.path.join(folder, 'ic_launcher_foreground.png')
        make(size).save(out)
        print('written', out, size)
