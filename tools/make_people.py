#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
真人大新闻 Boss 的 Q 版像素小人（黄仁勋 / 奥特曼 / 马斯克 / 梁文锋）。
全部用代码一格一格画，不描任何照片：只取公开场合的标志性穿着（如黄仁勋的黑皮夹克）。
32×32 像素画 → 放大 3 倍存成 96×96，放进 art/sprites/。

用法：python3 tools/make_people.py [输出目录，默认 art/sprites]
"""
import os, sys
from PIL import Image

W = H = 32
OUT = sys.argv[1] if len(sys.argv) > 1 else 'art/sprites'

def hexc(h):
    h = h.lstrip('#'); return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255)

def shade(c, k):
    return (int(c[0] * k), int(c[1] * k), int(c[2] * k), 255)

SKIN = hexc('f3cfae')
SKIN_D = hexc('dcae8c')
EYE = hexc('2a2030')
OUTLINE = hexc('1a1420')


class Canvas:
    def __init__(self):
        self.px = [[None] * W for _ in range(H)]

    def set(self, x, y, c):
        if 0 <= x < W and 0 <= y < H:
            self.px[y][x] = c

    def rect(self, x0, y0, x1, y1, c):          # 含两端
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.set(x, y, c)

    def ellipse(self, cx, cy, rx, ry, c, top_only_until=None):
        for y in range(H):
            for x in range(W):
                if ((x + 0.5 - cx) / rx) ** 2 + ((y + 0.5 - cy) / ry) ** 2 <= 1.0:
                    if top_only_until is None or y <= top_only_until:
                        self.set(x, y, c)

    def outline(self):
        solid = [[p is not None for p in row] for row in self.px]
        for y in range(H):
            for x in range(W):
                if solid[y][x]:
                    continue
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    nx, ny = x + dx, y + dy
                    if 0 <= nx < W and 0 <= ny < H and solid[ny][nx]:
                        self.px[y][x] = OUTLINE
                        break

    def save(self, path):
        im = Image.new('RGBA', (W, H), (0, 0, 0, 0))
        for y in range(H):
            for x in range(W):
                if self.px[y][x]:
                    im.putpixel((x, y), self.px[y][x])
        im = im.resize((W * 3, H * 3), Image.NEAREST)
        im.save(path)


def body(cv, jacket, inner, pants, shoes, open_front=True, collar=None):
    """身体：比例是 Q 版（头大身小），站姿正面"""
    jd = shade(jacket, 0.72)
    # 脖子
    cv.rect(14, 17, 17, 18, SKIN_D)
    # 躯干
    cv.rect(10, 19, 21, 26, jacket)
    cv.rect(9, 20, 9, 25, jacket); cv.rect(22, 20, 22, 25, jacket)
    # 手臂（暗一点）+ 手
    cv.rect(7, 20, 8, 25, jd); cv.rect(23, 20, 24, 25, jd)
    cv.rect(7, 26, 8, 27, SKIN); cv.rect(23, 26, 24, 27, SKIN)
    if open_front:
        cv.rect(14, 19, 17, 26, inner)
        cv.rect(13, 19, 13, 26, jd); cv.rect(18, 19, 18, 26, jd)   # 衣襟
    if collar:
        cv.set(13, 19, collar); cv.set(18, 19, collar); cv.set(14, 19, collar); cv.set(17, 19, collar)
    # 腰带 + 裤子 + 鞋
    cv.rect(10, 27, 21, 27, shade(pants, 0.7))
    cv.rect(11, 28, 14, 30, pants); cv.rect(17, 28, 20, 30, pants)
    cv.rect(10, 31, 14, 31, shoes); cv.rect(17, 31, 21, 31, shoes)


def head(cv):
    cv.ellipse(16, 10, 7.6, 7.8, SKIN)
    # 耳朵
    cv.rect(8, 10, 8, 12, SKIN_D); cv.rect(23, 10, 23, 12, SKIN_D)


def eyes(cv, y=11, glasses=None, brow=None):
    for x in (12, 19):
        cv.rect(x, y, x + 1, y + 1, EYE)
        cv.set(x, y, hexc('ffffff'))
    if brow:
        cv.rect(11, y - 2, 13, y - 2, brow); cv.rect(18, y - 2, 20, y - 2, brow)
    if glasses:
        for x0 in (10, 17):
            cv.rect(x0, y - 1, x0 + 4, y - 1, glasses)
            cv.rect(x0, y + 2, x0 + 4, y + 2, glasses)
            cv.rect(x0, y - 1, x0, y + 2, glasses)
            cv.rect(x0 + 4, y - 1, x0 + 4, y + 2, glasses)
        cv.rect(15, y, 16, y, glasses)


def mouth(cv, kind):
    m = hexc('b0504a')
    if kind == 'smile':
        cv.set(14, 15, m); cv.set(15, 16, m); cv.set(16, 16, m); cv.set(17, 15, m)
    elif kind == 'grin':
        cv.rect(14, 15, 17, 15, m); cv.rect(15, 16, 16, 16, hexc('ffffff'))
        cv.set(13, 14, m); cv.set(18, 14, m)
    else:  # calm
        cv.rect(15, 15, 16, 15, m)
    # 腮红
    cv.set(11, 14, hexc('f0a8a0')); cv.set(20, 14, hexc('f0a8a0'))


# ---------------- 黄仁勋：黑皮夹克 + 黑 T 恤，灰黑背头 ----------------
def jensen():
    cv = Canvas()
    hair = hexc('5a5a62'); hair_hi = hexc('9a9aa4')
    body(cv, hexc('22222a'), hexc('101014'), hexc('2c2c34'), hexc('141418'))
    # 皮夹克高光（"会反光"是重点）
    for (x, y) in ((11, 20), (11, 21), (20, 20), (20, 21), (10, 23), (21, 23), (7, 21), (24, 21)):
        cv.set(x, y, hexc('6a6a7a'))
    cv.set(12, 19, hexc('3a3a46')); cv.set(19, 19, hexc('3a3a46'))   # 翻领
    head(cv)
    # 往后梳的短发：额头露出
    cv.ellipse(16, 8, 8.2, 6.2, hair, top_only_until=6)
    cv.rect(8, 6, 9, 10, hair); cv.rect(22, 6, 23, 10, hair)
    for x in range(10, 22, 3):
        cv.set(x, 3, hair_hi); cv.set(x + 1, 4, hair_hi)
    eyes(cv, brow=hexc('3a3a40'))
    mouth(cv, 'smile')
    return cv


# ---------------- 奥特曼：深色毛衣 + 牛仔裤，棕色短发 ----------------
def altman():
    cv = Canvas()
    hair = hexc('5a3e2a'); hair_hi = hexc('7a5a3e')
    body(cv, hexc('4a5a6a'), hexc('4a5a6a'), hexc('3a5a8a'), hexc('e8e8ea'), open_front=False,
         collar=hexc('3a4858'))
    head(cv)
    # 短发，刘海往一边
    cv.ellipse(16, 8, 8.2, 6.4, hair, top_only_until=7)
    cv.rect(8, 6, 9, 11, hair); cv.rect(22, 6, 23, 10, hair)
    cv.rect(10, 8, 13, 8, hair); cv.rect(10, 9, 11, 9, hair)
    cv.set(12, 3, hair_hi); cv.set(13, 3, hair_hi); cv.set(17, 4, hair_hi)
    eyes(cv, brow=hexc('4a3020'))
    mouth(cv, 'calm')
    return cv


# ---------------- 马斯克：黑西装 + 黑 T 恤，深棕短发，大笑 ----------------
def musk():
    cv = Canvas()
    hair = hexc('3a2a22'); hair_hi = hexc('5a4436')
    body(cv, hexc('2a2a34'), hexc('151518'), hexc('2a2a34'), hexc('141418'))
    cv.set(12, 19, hexc('444452')); cv.set(19, 19, hexc('444452'))
    head(cv)
    # 短发，前面往上竖一点
    cv.ellipse(16, 8, 8.0, 6.0, hair, top_only_until=6)
    cv.rect(8, 6, 9, 10, hair); cv.rect(22, 6, 23, 10, hair)
    cv.rect(11, 2, 19, 3, hair); cv.rect(17, 1, 20, 2, hair); cv.set(18, 2, hair_hi); cv.set(13, 3, hair_hi)
    eyes(cv, brow=hexc('2a1e18'))
    mouth(cv, 'grin')
    return cv


# ---------------- 梁文锋：眼镜，黑色短发，白衬衫 + 灰外套 ----------------
def liang():
    cv = Canvas()
    hair = hexc('1e1a22'); hair_hi = hexc('3a3644')
    body(cv, hexc('6a6e78'), hexc('f2f2f4'), hexc('3a3e4a'), hexc('1e1e24'))
    head(cv)
    # 整齐的短发，平刘海
    cv.ellipse(16, 8.6, 8.2, 6.6, hair, top_only_until=7)
    cv.rect(8, 6, 9, 11, hair); cv.rect(22, 6, 23, 11, hair)
    cv.rect(10, 8, 21, 8, hair)
    cv.set(12, 3, hair_hi); cv.set(16, 2, hair_hi); cv.set(19, 4, hair_hi)
    eyes(cv, glasses=hexc('2a2a30'))
    mouth(cv, 'calm')
    return cv


if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True)
    for name, fn in (('jensen', jensen), ('altman', altman), ('musk', musk), ('liang', liang)):
        cv = fn()
        cv.outline()
        cv.save(os.path.join(OUT, name + '.png'))
        print('写出', os.path.join(OUT, name + '.png'))
