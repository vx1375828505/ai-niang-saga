#!/usr/bin/env python3
"""真人 Boss 立绘抠图：art/hd/src/boss/*.webp（白底插画）→ art/hd/boss_<名字>.png（透明底）
做法：跟画面边缘连通的「浅色、低饱和」像素当背景（插画有黑色描边，白衬衫不会被当成背景），
再把边缘羽化 1px，裁掉空白，缩到高 900。
用法：python3 tools/cutout.py [名字...]
      通用：python3 tools/cutout.py --file 图片 --out art/hd/xxx.png [--crop x0,y0,x1,y1] [--nopocket]"""
import os, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
SRC = os.path.join(ROOT, 'art/hd/src/boss'); OUT = os.path.join(ROOT, 'art/hd')

# 白衣服的人（阿莫迪的白西装）不做「围起来的白底」这一步，不然衣服会被挖洞
NO_POCKET = {'amodei'}

def cut(name, H=900, im=None, outp=None, nopocket=False):
    if im is None: im = Image.open(os.path.join(SRC, name + '.webp')).convert('RGB')
    a = np.asarray(im).astype(int)
    lo, hi = a.min(2), a.max(2)
    bg = (lo > 172) & (hi - lo < 24)                       # 浅色、低饱和 = 可能是背景（含脚下的灰影子，这样两腿之间的白底也连得到边缘）
    m = Image.fromarray((bg * 255).astype('uint8'))
    w, h = m.size; d = ImageDraw.Draw(m)
    for x in range(0, w, 4):
        for y in (0, h - 1):
            if m.getpixel((x, y)) == 255: ImageDraw.floodfill(m, (x, y), 128)
    for y in range(0, h, 4):
        for x in (0, w - 1):
            if m.getpixel((x, y)) == 255: ImageDraw.floodfill(m, (x, y), 128)
    # 被人物围起来的白底（两腿之间、胳膊和身体之间）：颜色跟外面背景几乎一样、又很平（没有衣服的阴影和条纹），也算背景
    mm = np.asarray(m); ref = a[mm == 128].mean(0)
    for y in range(0, h, 8):
        for x in range(0, w, 8):
            if nopocket or name in NO_POCKET or m.getpixel((x, y)) != 255: continue
            ImageDraw.floodfill(m, (x, y), 60); mm = np.asarray(m); sel = mm == 60
            px = a[sel]; flat = px.std(0).max() < 14; same = np.abs(px.mean(0) - ref).max() < 10
            ImageDraw.floodfill(m, (x, y), 128 if (flat and same and sel.sum() > 1500) else 10)
    alpha = Image.fromarray(np.where(np.asarray(m) == 128, 0, 255).astype('uint8'))
    alpha = alpha.filter(ImageFilter.MinFilter(3)).filter(ImageFilter.GaussianBlur(1))
    out = im.convert('RGBA'); out.putalpha(alpha)
    out = out.crop(alpha.point(lambda v: 255 if v > 40 else 0).getbbox())
    k = H / out.height; out = out.resize((round(out.width * k), H), Image.LANCZOS)
    p = outp or os.path.join(OUT, 'boss_' + name + '.png'); out.save(p, optimize=True)
    print(p, out.size, os.path.getsize(p) // 1024, 'KB')

A = sys.argv[1:]
if '--file' in A:
    im = Image.open(A[A.index('--file') + 1]).convert('RGB')
    if '--crop' in A: im = im.crop(tuple(int(v) for v in A[A.index('--crop') + 1].split(',')))
    cut('file', im=im, outp=A[A.index('--out') + 1], nopocket='--nopocket' in A)
else:
    for n in (A or sorted(f[:-5] for f in os.listdir(SRC) if f.endswith('.webp'))):
        cut(n)
