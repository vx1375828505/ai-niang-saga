#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
chibi2pixel.py —— Q版 → 像素 的降采样流水线

为什么需要它：
  高清立绘信息太多，直接降采样会糊成一团；
  Q 版（デフォルメ）是社区已经替我们做好的"降维答案"，只留承重特征；
  所以正确流水线是  高清 →（社区已做）Q版 →（本工具）量化降采样 → 像素。

用法：
  python3 tools/chibi2pixel.py <输入图> [--size 96] [--colors 12] [--outline] [--bg white]
输出到 art/pixel-exports/ 下的 sprites、previews 和 palettes：
  <name>_px<size>.png        目标尺寸像素图（最近邻，可直接进图集）
  <name>_preview.png         4 倍放大预览（肉眼看像素对不对）
  <name>_palette.txt         量化后的调色板（HEX，一行一个）

关键参数：
  --size    目标逻辑尺寸，默认 96（战斗立绘档；48=头像，16=图标）
  --colors  调色板色数，默认 12。像素画惯例 8-16 色，超过 16 就不像像素画了
  --outline 加 1px 深色描边（我们的统一描边色 #241a2a）
  --bg      要抠掉的背景色，默认 white；传 none 则不抠
"""
import argparse, os, sys
from PIL import Image, ImageFilter

INK = (36, 26, 42)   # #241a2a 统一描边色

def _premultiply(im):
    a = im.split()[3]
    r, g, b = im.split()[:3]
    import PIL.ImageChops as C
    return Image.merge('RGBA', (C.multiply(r,a), C.multiply(g,a), C.multiply(b,a), a))

def _unpremultiply(im):
    r, g, b, a = im.split()
    inv = a.point(lambda v: 255 if v == 0 else 255*255//v)
    import PIL.ImageChops as C
    return Image.merge('RGBA', (C.multiply(r,inv), C.multiply(g,inv), C.multiply(b,inv), a))

def crop_content(im, bg):
    """去背景 + 只保留最大连通块（设定图上的台词横幅/标签是分散小块，会被丢掉）"""
    from collections import deque
    # 注意顺序：bg=none 必须在转 RGB 之前返回，否则 alpha 在这一步就被抹成 255
    if bg == 'none':
        return im.convert('RGBA')
    im = im.convert('RGB'); w, h = im.size; px = im.load()
    target = {'white': (255,255,255), 'black': (0,0,0)}.get(bg)
    if target is None:
        target = tuple(int(bg.lstrip('#')[i:i+2], 16) for i in (0,2,4))
    TOL = 100
    def isbg(x, y):
        r, g, b = px[x, y]
        return abs(r-target[0]) + abs(g-target[1]) + abs(b-target[2]) < TOL
    seen = bytearray(w*h)                      # 1 = 背景
    dq = deque()
    for x in range(w):
        for y in (0, h-1):
            if isbg(x,y) and not seen[y*w+x]: seen[y*w+x]=1; dq.append((x,y))
    for y in range(h):
        for x in (0, w-1):
            if isbg(x,y) and not seen[y*w+x]: seen[y*w+x]=1; dq.append((x,y))
    while dq:
        x, y = dq.popleft()
        for nx, ny in ((x+1,y),(x-1,y),(x,y+1),(x,y-1)):
            if 0<=nx<w and 0<=ny<h and not seen[ny*w+nx] and isbg(nx,ny):
                seen[ny*w+nx]=1; dq.append((nx,ny))
    # 连通块标记，顺带记录每块的 bbox 和面积
    ids = [0]*(w*h); nlab = 0; info = {}
    for sy in range(h):
        for sx in range(w):
            if seen[sy*w+sx] or ids[sy*w+sx]: continue
            nlab += 1; q = deque([(sx,sy)]); ids[sy*w+sx] = nlab
            cnt = 0; x0=x1=sx; y0=y1=sy
            while q:
                x, y = q.popleft(); cnt += 1
                if x<x0: x0=x
                if x>x1: x1=x
                if y<y0: y0=y
                if y>y1: y1=y
                for nx, ny in ((x+1,y),(x-1,y),(x,y+1),(x,y-1)):
                    if 0<=nx<w and 0<=ny<h and not seen[ny*w+nx] and not ids[ny*w+nx]:
                        ids[ny*w+nx]=nlab; q.append((nx,ny))
            info[nlab] = (cnt, x0, y0, x1, y1)
    if not info:
        return Image.new('RGBA',(1,1),(0,0,0,0))
    best = max(info, key=lambda k: info[k][0])
    _, x0, y0, x1, y1 = info[best]
    out = Image.new('RGBA', (x1-x0+1, y1-y0+1), (0,0,0,0))
    op = out.load()
    for y in range(y0, y1+1):
        for x in range(x0, x1+1):
            if ids[y*w+x] == best:
                op[x-x0, y-y0] = px[x,y] + (255,)
    return out

def quantize(im, colors):
    """保留 alpha 的量化：RGB 量化后把透明 mask 贴回去"""
    alpha = im.split()[3]
    q = im.convert('RGB').quantize(colors=colors, method=Image.MEDIANCUT, dither=Image.Dither.NONE)
    out = q.convert('RGBA'); out.putalpha(alpha)
    pal = q.getpalette()[:colors*3]
    return out, [tuple(pal[i*3:i*3+3]) for i in range(colors)]

def add_outline(q, size):
    """在透明/背景边界外加 1px 描边"""
    rgb = q.convert('RGBA')
    w,h = rgb.size
    out = Image.new('RGBA', (w,h), (0,0,0,0))
    src = rgb.load(); dst = out.load()
    def is_content(x,y):
        if not (0<=x<w and 0<=y<h): return False
        return src[x,y][3] > 40
    for y in range(h):
        for x in range(w):
            if is_content(x,y):
                dst[x,y] = src[x,y]
            elif (is_content(x-1,y) or is_content(x+1,y) or is_content(x,y-1) or is_content(x,y+1)):
                dst[x,y] = INK + (255,)
    # 内侧暗边：把贴着轮廓的那一圈内容像素压暗，浅色角色（白发/白衣）才不会糊在背景里
    edge = []
    for y in range(h):
        for x in range(w):
            if is_content(x,y) and not (is_content(x-1,y) and is_content(x+1,y) and is_content(x,y-1) and is_content(x,y+1)):
                edge.append((x,y))
    for (x,y) in edge:
        r,g,b,a = dst[x,y]
        if a < 40: continue
        dst[x,y] = (int(r*0.62), int(g*0.62), int(b*0.64), a)
    return out

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('src')
    ap.add_argument('--size', type=int, default=96)
    ap.add_argument('--colors', type=int, default=12)
    ap.add_argument('--outline', action='store_true')
    ap.add_argument('--bg', default='white')
    a = ap.parse_args()

    im = Image.open(a.src)
    im = crop_content(im, a.bg)
    # 先按最长边等比缩到目标，再补成方形
    w,h = im.size
    s = a.size / max(w,h)
    im = _premultiply(im)
    im = im.resize((max(1,round(w*s)), max(1,round(h*s))), Image.LANCZOS)
    im = _unpremultiply(im)
    sq = Image.new('RGBA', (a.size,a.size), (0,0,0,0))
    sq.paste(im, ((a.size-im.width)//2, (a.size-im.height)//2), im)

    # 统一占比：内容 bbox 再紧裁一次，然后按最长边铺满，保证 7 张角色一样大
    bb = sq.getbbox()
    if bb: sq = sq.crop(bb)
    w2,h2 = sq.size
    s2 = (a.size-2) / max(w2,h2)
    sq = sq.resize((max(1,round(w2*s2)), max(1,round(h2*s2))), Image.LANCZOS)
    framed = Image.new('RGBA',(a.size,a.size),(0,0,0,0))
    framed.paste(sq, ((a.size-sq.width)//2,(a.size-sq.height)//2), sq)
    sq = framed
    q, palette = quantize(sq, a.colors)
    out = add_outline(q, a.size) if a.outline else q.convert('RGBA')

    base = os.path.splitext(os.path.basename(a.src))[0]
    root = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'art', 'pixel-exports')
    for folder in ('sprites', 'previews', 'palettes'):
        os.makedirs(os.path.join(root, folder), exist_ok=True)
    p1 = os.path.join(root, 'sprites', f'{base}_px{a.size}.png')
    preview = os.path.join(root, 'previews', f'{base}_preview.png')
    palette_file = os.path.join(root, 'palettes', f'{base}_palette.txt')
    out.save(p1)
    prev = out.resize((a.size*4, a.size*4), Image.NEAREST)
    prev.save(preview)
    with open(palette_file,'w') as f:
        f.write('\n'.join('#%02x%02x%02x' % c for c in palette))
    print('输入 %dx%d → 像素 %dx%d，%d 色%s' % (w,h,a.size,a.size,a.colors,'＋描边' if a.outline else ''))
    print('输出:', p1, '/', preview, '/', palette_file)

main()
