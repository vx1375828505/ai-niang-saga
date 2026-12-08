#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
pet2pixel.py —— 桌宠精灵图 → 像素动画资产（同规格降级）

为什么需要它：
  上游是 640×360 透明帧、8×15 排布、120 帧、12fps 的桌宠动作包，
  单个动作几 MB，直接进游戏既撑爆包体又不是像素风。
  降级成 96px／16 色之后，一个动作通常只有几十 KB，而且风格统一。

三条必须锁死的规则（否则动画会抖、会跳色）：
  1. 所有帧共用**同一个裁切框**（取全部帧并集的 bbox，保证没有一帧被切掉）
  2. 所有帧共用**同一套调色板**（逐帧量化会导致颜色逐帧跳变）
  3. 记录**脚底锚点**（裁切框底边中点），换动作时角色不会上下窜

用法：
  python3 tools/pet2pixel.py <spritesheet.webp> --out art/anim/claude/idle.png \
      [--height 96] [--colors 16] [--cols 12] [--every 1] [--fps 12]

输出：
  <out>.png        调色板图集（PNG-8），可直接给引擎切片
  <out>.json       元信息：帧宽高、帧数、fps、锚点、图集列数
"""
import argparse, io, json, os, sys
from PIL import Image

def frames_of(sheet, fw, fh, cols, rows, count):
    for i in range(count):
        c, r = i % cols, i // cols
        if r >= rows: break
        yield i, sheet.crop((c*fw, r*fh, (c+1)*fw, (r+1)*fh))

def union_bbox(frames):
    """所有帧的并集 bbox —— 保证任何一帧都不会被裁掉"""
    x0 = y0 = 10**9; x1 = y1 = -1
    for f in frames:
        bb = f.getbbox()
        if not bb: continue
        x0 = min(x0, bb[0]); y0 = min(y0, bb[1])
        x1 = max(x1, bb[2]); y1 = max(y1, bb[3])
    return (x0, y0, x1, y1) if x1 >= 0 else (0, 0, 1, 1)

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('src')
    ap.add_argument('--out', required=True)
    ap.add_argument('--height', type=int, default=96, help='目标帧高（像素）')
    ap.add_argument('--colors', type=int, default=16)
    ap.add_argument('--cols', type=int, default=0, help='图集列数，默认自动取整')
    ap.add_argument('--every', type=int, default=1, help='每 N 帧取 1 帧（减体积）')
    ap.add_argument('--fps', type=float, default=12.0)
    ap.add_argument('--fw', type=int, default=640)
    ap.add_argument('--fh', type=int, default=360)
    ap.add_argument('--grid', type=int, nargs=2, default=[8, 15])
    ap.add_argument('--count', type=int, default=120)
    a = ap.parse_args()

    sheet = Image.open(a.src).convert('RGBA')
    cols, rows = a.grid
    idx = list(range(0, a.count, a.every))
    frames = [(i, f) for i, f in frames_of(sheet, a.fw, a.fh, cols, rows, a.count) if i in set(idx)]
    if not frames:
        sys.exit('没切出帧，检查 --grid/--count')

    box = union_bbox(f for _, f in frames)
    cw, ch = box[2]-box[0], box[3]-box[1]
    scale = a.height / ch
    fw2, fh2 = max(1, round(cw*scale)), a.height

    # 统一缩放
    small = []
    for _, f in frames:
        c = f.crop(box)
        if c.width < 1 or c.height < 1: c = Image.new('RGBA',(1,1),(0,0,0,0))
        small.append(c.resize((fw2, fh2), Image.LANCZOS))

    # 共用调色板：全部帧拼起来量化一次，保证逐帧颜色一致
    # 末位留一个"透明索引"，这样能存成 PNG-8＋alpha，体积只有 RGBA 的四分之一
    ncol = max(2, a.colors - 1)
    strip = Image.new('RGBA', (fw2, fh2*len(small)))
    for i, im in enumerate(small):
        strip.paste(im, (0, i*fh2))
    pal_img = strip.convert('RGB').quantize(colors=ncol, method=Image.MEDIANCUT,
                                            dither=Image.Dither.NONE)
    palette = pal_img.getpalette()[:ncol*3] + [0, 0, 0]      # 索引 ncol = 透明
    TRANS = ncol

    atlas_cols = a.cols or max(1, min(12, len(small)))
    atlas_rows = (len(small) + atlas_cols - 1) // atlas_cols
    atlas = Image.new('P', (atlas_cols*fw2, atlas_rows*fh2), TRANS)
    atlas.putpalette(palette + [0, 0, 0]*(256 - len(palette)//3))
    for i, im in enumerate(small):
        q = im.convert('RGB').quantize(palette=pal_img, dither=Image.Dither.NONE)
        alpha = im.split()[3].load()
        qp = q.load()
        for y in range(fh2):
            for x in range(fw2):
                if alpha[x, y] < 24: qp[x, y] = TRANS
        atlas.paste(q, ((i % atlas_cols)*fw2, (i // atlas_cols)*fh2))
    atlas.info['transparency'] = bytes([255]*TRANS + [0])

    os.makedirs(os.path.dirname(a.out) or '.', exist_ok=True)
    atlas.save(a.out, optimize=True)
    meta = {
        'source': os.path.basename(a.src),
        'frameWidth': fw2, 'frameHeight': fh2,
        'frames': len(small),
        'fps': round(a.fps / a.every, 3),
        'cols': atlas_cols, 'rows': atlas_rows,
        'anchor': 'bottom-center',
        'cropBox': box,
        'scale': round(scale, 6),
        'paletteColors': ncol,
        'transparentIndex': TRANS,
        'hasAlpha': True,
        'atlas': os.path.basename(a.out),
    }
    io.open(os.path.splitext(a.out)[0] + '.json', 'w', encoding='utf-8').write(
        json.dumps(meta, ensure_ascii=False, indent=2))

    kb = os.path.getsize(a.out)/1024
    print('%s: %d 帧 → 图集 %dx%d (%d 列×%d 行)，帧 %dx%d，%d 色，%.1f KB，fps %.2f' % (
        os.path.basename(a.out), len(small), atlas.width, atlas.height,
        atlas_cols, atlas_rows, fw2, fh2, a.colors, kb, meta['fps']))

main()
