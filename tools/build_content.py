#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
build_content.py — 内容构建 ＋ 三条 CI 校验

  python3 tools/build_content.py build     # cards.json → content/data.js（Web 用）
  python3 tools/build_content.py check     # 只跑校验
  python3 tools/build_content.py coverage  # 各 locale 覆盖率

三条校验（技术方案里定的，i18n 项目最容易烂在这三处）：
  C1 所有 locale 的 key 集合必须完全一致
  C2 所有文本用到的字符必须在字体里（交给 check_font.py，这里只查明显异常）
  C3 卡片引用的 skill / story key 必须存在，story 引用的 key 每语言都要有译文
"""
import json, os, re, sys, io

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CARDS = os.path.join(ROOT, 'content', 'cards.json')
I18N  = os.path.join(ROOT, 'content', 'i18n')
OUT   = os.path.join(ROOT, 'content', 'data.js')

def load_cards():
    return json.load(io.open(CARDS, encoding='utf-8'))

def locales():
    if not os.path.isdir(I18N): return []
    return sorted(d for d in os.listdir(I18N) if os.path.isdir(os.path.join(I18N, d)))

def flat(d, pre=''):
    out = {}
    for k, v in d.items():
        key = pre + k
        if isinstance(v, dict): out.update(flat(v, key + '.'))
        else: out[key] = v
    return out

def read_locale(loc):
    acc = {}
    p = os.path.join(I18N, loc)
    for f in sorted(os.listdir(p)):
        if f.endswith('.json'):
            acc.update(flat(json.load(io.open(os.path.join(p, f), encoding='utf-8'))))
    return acc

# ---------- 校验 ----------
def check(cards):
    errs, warns = [], []
    ids = {c['id'] for c in cards['cards']}

    # C3-a 卡片内部引用自洽
    for c in cards['cards']:
        for s in c.get('skills', []):
            if not s.get('name'): errs.append('skill 缺 name: %s' % c['id'])
            if 'pw' not in s:     errs.append('skill 缺 pw: %s/%s' % (c['id'], s.get('id')))
        for k in ('name','faction','type','art','stats'):
            if k not in c: errs.append('card 缺字段 %s: %s' % (k, c['id']))
        for k in ('hp','atk','df','spd'):
            if k not in c.get('stats', {}): errs.append('stats 缺 %s: %s' % (k, c['id']))

    # C3-b 相克表必须覆盖所有出现过的类型
    types = {c['type'] for c in cards['cards']}
    for t in types:
        if t not in cards['chart']:
            errs.append('相克表缺行: %s' % t)
        else:
            for t2 in types:
                if t2 not in cards['chart'][t]:
                    errs.append('相克表缺格: %s→%s' % (t, t2))

    # C3-c 援军引用的卡必须存在
    for r in cards.get('reinforce', []):
        if r['id'] not in ids: errs.append('reinforce 引用不存在的卡: %s' % r['id'])

    # C1 locale key 一致
    locs = locales()
    if locs:
        base = set(read_locale(locs[0]))
        for loc in locs[1:]:
            got = set(read_locale(loc))
            miss, extra = base - got, got - base
            if miss: errs.append('[%s] 缺 %d 个 key: %s' % (loc, len(miss), sorted(miss)[:6]))
            if extra: errs.append('[%s] 多 %d 个 key: %s' % (loc, len(extra), sorted(extra)[:6]))
        # C3-d flavor key 必须每语言都有
        need = {c['flavorKey'] for c in cards['cards'] if c.get('flavorKey')}
        for loc in locs:
            have = set(read_locale(loc))
            gap = need - have
            if gap: errs.append('[%s] 缺 flavor 译文 %d 条: %s' % (loc, len(gap), sorted(gap)[:6]))
        # 空串检查
        for loc in locs:
            for k, v in read_locale(loc).items():
                if isinstance(v, str) and not v.strip():
                    warns.append('[%s] 空文案 %s' % (loc, k))
        # 行长检查（像素对话框只有两行）
        for loc in locs:
            cjk = loc.startswith('zh') or loc.startswith('ja') or loc.startswith('ko')
            lim = 22 if cjk else 40
            for k, v in read_locale(loc).items():
                if isinstance(v, str) and len(v) > lim:
                    warns.append('[%s] 超 %d 字(%d): %s' % (loc, lim, len(v), k))
    else:
        warns.append('还没有 content/i18n/ —— M0 未完成，Web 版只能用 cards.json 里的中文')

    return errs, warns, locs

# ---------- 构建 ----------
def build(cards):
    body = json.dumps(cards, ensure_ascii=False, separators=(',', ':'))
    io.open(OUT, 'w', encoding='utf-8').write(
        '/* 自动生成，别手改。源文件：content/cards.json\n'
        '   重新生成：python3 tools/build_content.py build */\n'
        'window.CARDS = ' + body + ';\n')
    return OUT, len(body)

def coverage(cards, locs):
    print('主语言 = cards.json 内嵌中文；已备 locale:', ', '.join(locs) or '（无）')
    for loc in locs:
        d = read_locale(loc)
        print('  %-8s %4d 条' % (loc, len(d)))

def main():
    cmd = sys.argv[1] if len(sys.argv) > 1 else 'check'
    cards = load_cards()
    errs, warns, locs = check(cards)
    for e in errs:  print('FAIL ', e)
    for w in warns: print('warn ', w)
    if cmd == 'build':
        if errs:
            print('\n有 %d 个错误，拒绝构建。' % len(errs)); sys.exit(1)
        p, n = build(cards)
        print('已生成 %s (%d 字节)' % (os.path.relpath(p, ROOT), n))
    if cmd == 'coverage': coverage(cards, locs)
    print('\n校验：%d 错 %d 警' % (len(errs), len(warns)))
    sys.exit(1 if errs else 0)

main()
