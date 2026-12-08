#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
pack.py —— DLC（内容包）合并与校验

结构：
  content/core.json              引擎契约：schema 版本、能力位、DLC 规则
  content/cards.json             基础内容（首发卡池）
  content/packs/_index.json      启用的包与顺序
  content/packs/<id>/pack.json   包元信息（requiresEngine / requiresCapabilities / adds）
  content/packs/<id>/cards.json  包内新增（只许新增）
  content/packs/<id>/story/*.json

规则（写在 core.json 里，可改）：
  1. packMayOnlyAdd   —— 包内不许出现基础卡 id，改了就是篡改玩家已有资产
  2. immutableIdsAcrossPacks —— 两个包也不许撞同一个 id
  3. requiresCapabilities —— 包用到的新机制，引擎不支持就整包跳过并报警
  4. requiresEngine     —— 引擎版本不够则跳过
产物：content/data.js（Web 读它），Android 直接读合并后的同一套 JSON

用法：
  python3 tools/pack.py build     # 合并 + 校验 + 生成 data.js
  python3 tools/pack.py check     # 只校验
  python3 tools/pack.py list      # 看现在启用了哪些包
"""
import json, os, io, sys, glob

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
C    = lambda *p: os.path.join(ROOT, 'content', *p)

def jload(path):
    if not os.path.exists(path): return None
    return json.load(io.open(path, encoding='utf-8'))

def vtuple(s):
    return tuple(int(x) for x in str(s or '0').split('.'))

def merge():
    core  = jload(C('core.json')) or {'engineVersion':'0.3','capabilities':[]}
    base  = jload(C('cards.json'))
    if base is None:
        sys.exit('content/cards.json 不存在')
    merged = json.loads(json.dumps(base, ensure_ascii=False))
    idx    = jload(C('packs', '_index.json')) or {'order': []}
    applied, skipped = [], []
    core_ids = {c['id'] for c in merged.get('cards', [])}

    for pid in idx.get('order', []):
        pdir = C('packs', pid)
        meta = jload(os.path.join(pdir, 'pack.json'))
        if meta is None:
            skipped.append((pid, 'pack.json 缺失')); continue
        # 版本门槛
        if vtuple(meta.get('requiresEngine','0')) > vtuple(core.get('engineVersion','0')):
            skipped.append((pid, '需要引擎 %s，当前 %s' % (meta['requiresEngine'], core['engineVersion'])))
            continue
        # 能力门槛
        caps = set(core.get('capabilities', []))
        need = [c for c in meta.get('requiresCapabilities', []) if caps and c not in caps]
        if need:
            skipped.append((pid, '引擎不支持: ' + ', '.join(need))); continue

        payload = jload(os.path.join(pdir, 'cards.json')) or {}
        merged.setdefault('cards', []).extend(payload.get('cards', []))
        if payload.get('reinforce'):
            merged.setdefault('reinforce', []).extend(payload['reinforce'])
        for k in ('chart','items'):
            if payload.get(k): merged.setdefault(k, {}).update(payload[k]) if k=='chart' else merged.update({k: payload[k]})
        # 剧情：整目录带进来
        stories = {}
        for f in glob.glob(os.path.join(pdir, 'story', '*.json')):
            stories[os.path.basename(f)] = jload(f)
        if stories:
            merged.setdefault('story', {})[pid] = stories
        # 立绘清单
        merged.setdefault('packArt', {})[pid] = meta.get('art', [])
        applied.append(pid)

    # 立绘寻址：基础卡走 art/sprites/，包内卡走包目录
    paths = {c['id']: 'art/sprites/%s.png' % c['art'] for c in merged.get('cards', [])}
    for pid in applied:
        meta = jload(C('packs', pid, 'pack.json')) or {}
        for a in meta.get('art', []):
            key = os.path.splitext(os.path.basename(a))[0]
            paths[key] = 'content/packs/%s/%s' % (pid, a)
    merged['artPaths'] = paths
    # 动画元信息：art/anim/<key>/idle.json 存在就收进来（fetch 在 minis:// 下不可靠，故构建期注入）
    anims = {}
    for d in sorted(glob.glob(os.path.join(ROOT, 'art', 'anim', '*', 'idle.json'))):
        key = os.path.basename(os.path.dirname(d))
        try:
            anims[key] = json.load(io.open(d, encoding='utf-8'))
            anims[key]['src'] = 'art/anim/%s/idle.png' % key
        except Exception:
            pass
    merged['animMeta'] = anims
    return core, merged, applied, skipped, core_ids

def validate(core, merged, applied):
    errs, warns = [], []
    ids = {}
    for c in merged.get('cards', []):
        cid = c.get('id')
        if not cid: errs.append('有无 id 的卡'); continue
        if cid in ids: errs.append('卡 id 冲突: %s' % cid)
        ids[cid] = 1
        for k in ('name','ship','ref','stats','skills','art','type','faction'):
            if k not in c: errs.append('%s 缺字段 %s' % (cid, k))
        for s in c.get('skills', []):
            if not s.get('name') or 'pw' not in s: errs.append('%s 技能不完整' % cid)
    types = {c['type'] for c in merged.get('cards', [])}
    chart = merged.get('chart', {})
    for t in types:
        if t not in chart: errs.append('相克表缺行 %s' % t); continue
        for t2 in types:
            if t2 not in chart[t]: errs.append('相克表缺格 %s→%s' % (t, t2))
    # 援军引用必须存在
    for r in merged.get('reinforce', []):
        if r['id'] not in ids: errs.append('reinforce 引用不存在: %s' % r['id'])
    # 立绘文件是否存在
    for pid, arts in (merged.get('packArt') or {}).items():
        for a in arts:
            if not os.path.exists(C('packs', pid, a)): warns.append('%s 缺立绘文件 %s' % (pid, a))
    return errs, warns

def build(merged):
    body = json.dumps(merged, ensure_ascii=False, separators=(',', ':'))
    io.open(C('data.js'), 'w', encoding='utf-8').write(
        '/* 自动生成，别手改。源：content/cards.json + content/packs/*\n'
        '   重新生成：python3 tools/pack.py build */\nwindow.CARDS = ' + body + ';\n')
    return len(body)

def main():
    cmd = sys.argv[1] if len(sys.argv) > 1 else 'check'
    core, merged, applied, skipped, _ = merge()
    print('引擎 %s ｜ 基础卡 %d ｜ 已装包: %s' % (
        core.get('engineVersion'), len(merged.get('cards', [])) - 0, ', '.join(applied) or '（无）'))
    for pid, why in skipped:
        print('  跳过 %s —— %s' % (pid, why))
    errs, warns = validate(core, merged, applied)
    for e in errs:  print('FAIL', e)
    for w in warns: print('warn', w)
    if cmd == 'list':
        for pid in (jload(C('packs','_index.json')) or {}).get('order', []):
            m = jload(C('packs', pid, 'pack.json')) or {}
            print('  %-16s %s  (需引擎 %s, 新增 %s)' % (pid, m.get('title','?'),
                  m.get('requiresEngine','?'), ','.join(m.get('adds',[]))))
    if cmd == 'build':
        if errs: print('\n%d 个错误，拒绝构建' % len(errs)); sys.exit(1)
        n = build(merged); print('已生成 content/data.js (%d 字节)' % n)
    print('校验：%d 错 %d 警' % (len(errs), len(warns)))
    sys.exit(1 if errs else 0)

main()
