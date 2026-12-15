#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
check_font.py — 像素游戏字体可行性检查

用途：把项目里所有会显示给玩家看的文本抽出来，取字符并集，
对照像素字体的 cmap，回答三个问题：
  1) 有没有字不在字体里（缺字 = 游戏里出豆腐块）
  2) 需要多少个不同字形（决定位图图集尺寸）
  3) 子集化之后字体多大（决定能不能打进 APK）

用法：
  python3 tools/check_font.py [字体路径] [扫描目录...]
默认：fusion-pixel.ttf ＋ content/ docs/ *.js *.html

退出码：0 全部覆盖；1 有缺字（CI 直接红）
"""
import os, re, sys, io

from fontTools.ttLib import TTFont
from fontTools.subset import Subsetter, Options

DEFAULT_FONT = 'fusion-pixel.ttf'
# 只扫「会上屏」的内容。docs/ 是内部文档，不进包，扫它只会造成假报警。
# 需要连文档一起看时用 --all（比如评估将来要不要把这些词做进游戏）
DEFAULT_SCAN = ['content', 'web/js/game.js', 'index.html']
if '--all' in sys.argv:
    sys.argv.remove('--all'); DEFAULT_SCAN = ['content', 'docs', 'web/js/game.js', 'index.html']

# 只抽"会给玩家看的文字"，不抽代码标识符
CJK      = re.compile(r'[㐀-䶿一-鿿豈-﫿]')
FULLWIDTH= re.compile(r'[　-〿぀-ヿ가-힯]')
VISIBLE_STR = re.compile(r'[\'"`]([^\'"`\n]{0,200})[\'"`]')
MD_TEXT     = re.compile(r'^\s*(?:[-*>#|\s]*)(.+)$')

ASCII_KEEP = set(' !"#$%&\'()*+,-./0123456789:;<=>?@ABCDEFGHIJKLMNOPQRSTUVWXYZ'
                 r'[\]^_`abcdefghijklmnopqrstuvwxyz{|}~≈€¥→←↑↓·—…“”‘’')

def harvest(paths):
    chars, sources = set(), {}
    for p in paths:
        if os.path.isdir(p):
            files = [os.path.join(r, f) for r, _, fs in os.walk(p)
                     for f in fs if f.endswith(('.md', '.json', '.js', '.html'))]
        else:
            files = [p]
        for f in files:
            try:
                txt = io.open(f, encoding='utf-8').read()
            except Exception:
                continue
            hits = set()
            if f.endswith(('.md', '.json')):
                for line in txt.split('\n'):
                    for ch in line:
                        if CJK.match(ch) or FULLWIDTH.match(ch) or ch in '※¥€':
                            hits.add(ch)
                    for m in re.finditer(r'"([^"]{1,200})"', line):
                        hits |= set(m.group(1))
            else:
                for m in VISIBLE_STR.finditer(txt):
                    s = m.group(1)
                    if re.search(r'[\u3000-\u9fff\uff00-\uffef]', s) or '※' in s:
                        hits |= set(s)
                for m in re.finditer(r'>([^<>{}]{1,120})<', txt):
                    s = m.group(1)
                    if re.search(r'[\u3000-\u9fff\uff00-\uffef]', s):
                        hits |= set(s)
                # 网页文件里的 emoji（如 🎒）由浏览器的系统 emoji 字体显示，不需要像素字体覆盖
                hits = {c for c in hits if ord(c) < 0x1F000}
            hits = {c for c in hits if c == '\u4e00' or ord(c) >= 32}
            hits = {c for c in hits if c in ASCII_KEEP or ord(c) > 127}
            chars |= hits
            if hits:
                sources[f] = len(hits)
    return chars, sources

def main():
    font = sys.argv[1] if len(sys.argv) > 1 else DEFAULT_FONT
    scan = [a for a in sys.argv[2:] if not a.startswith('--')] or DEFAULT_SCAN
    if not os.path.exists(font):
        print('字体不存在:', font); sys.exit(2)

    f = TTFont(font, lazy=True)
    cmap = set(f.getBestCmap().keys())
    f.close()

    chars, sources = harvest(scan)
    have    = {c for c in chars if ord(c) in cmap}
    missing = sorted(c for c in chars if ord(c) not in cmap)

    full = os.path.getsize(font)
    # 实测子集化体积
    opts = Options()
    sub = TTFont(font)
    s = Subsetter(options=opts)
    s.populate(unicodes=[ord(c) for c in have])
    s.subset(sub)
    buf = io.BytesIO(); sub.save(buf); sub_size = buf.tell()

    print('=' * 58)
    print('字体        :', font, '(%.1f MB 全量)' % (full / 1048576))
    print('字体含字形  :', len(cmap))
    print('扫描来源    :', len(sources), '个文件')
    for k, v in sorted(sources.items(), key=lambda x: -x[1])[:12]:
        print('   %6d 字  %s' % (v, k))
    print('-' * 58)
    print('需要字形    :', len(chars))
    print('  其中 ASCII:', len([c for c in chars if ord(c) < 128]))
    print('  CJK/全角  :', len([c for c in chars if ord(c) >= 128]))
    print('字体已覆盖  :', len(have))
    print('** 缺字     :', len(missing), '**')
    if missing:
        print('  缺的字符  :', ''.join(missing)[:400])
    print('-' * 58)
    print('子集化后 ttf: %.0f KB  (压缩 %.1f 倍)' % (sub_size / 1024, full / max(1, sub_size)))
    # 位图图集估算：12px 网格，1bpp 近似按 4bpp 存
    for px in (10, 12):
        cols = 32
        rows = -(-len(have) // cols)
        print('位图图集 %2dpx: %d×%d 网格 ≈ %d×%d px 画布' % (
            px, cols, rows, cols * (px + 2), rows * (px + 2)))
    print('=' * 58)
    print('结论：APK 里放【子集化 ttf】还是【位图图集】，看上面两个数谁小。')
    sys.exit(1 if missing else 0)

main()
