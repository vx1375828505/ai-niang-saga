#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
fetch_pets.py —— 批量拉取桌宠动作包并降级成像素动画

对每个角色包：
  1) 读 pets/<id>/manifest.json
  2) 挑第一个「待机」类动作（找不到就用第一个动作）
  3) 下载它的 spritesheet
  4) 用 pet2pixel 降级（统一裁切框 + 统一调色板）
  5) 输出到 art/anim/<id>/idle.png + idle.json

用法：python3 tools/fetch_pets.py [--every 2] [--height 96] [--colors 16]
"""
import argparse, io, json, os, subprocess, sys, urllib.parse, urllib.request

API = 'https://api.github.com/repos/hunmer/aboutme-pets/contents/'
HDR = {'Accept': 'application/vnd.github.raw', 'User-Agent': 'minis'}

def get(url, binary=False, tries=3):
    for _ in range(tries):
        try:
            req = urllib.request.Request(url, headers=HDR)
            with urllib.request.urlopen(req, timeout=90) as r:
                data = r.read()
            return data if binary else json.loads(data.decode('utf-8'))
        except Exception as e:
            last = e
    print('   下载失败:', url.split('/')[-1][:40], last)
    return None

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--every', type=int, default=2)
    ap.add_argument('--height', type=int, default=96)
    ap.add_argument('--colors', type=int, default=16)
    ap.add_argument('--only', default='', help='只处理这些 id，逗号分隔')
    a = ap.parse_args()

    root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    pets = get(API + 'pets.json')
    if not pets: sys.exit('读不到 pets.json')
    ids = [p['id'] for p in pets['pets']]
    if a.only: ids = [i for i in ids if i.split('-')[0] in a.only.split(',') or i in a.only.split(',')]

    for pid in ids:
        key = pid.replace('-pet', '')
        m = get(API + 'pets/%s/manifest.json' % key)
        if not m: continue
        anims = m.get('animations', [])
        pick = next((x for x in anims if '待机' in (x.get('category','') + x.get('id',''))), anims[0] if anims else None)
        if not pick: continue
        rel = (pick.get('sources') or {}).get('webp')
        if not rel: continue
        outdir = os.path.join(root, 'art', 'anim', key)
        os.makedirs(outdir, exist_ok=True)
        if os.path.exists(os.path.join(outdir, 'idle.json')):
            print('%-8s 已存在，跳过' % key); continue
        print('%-8s %-18s %-12s ' % (key, pick['id'][:16], str(pick['spritesheet']['frameCount'])+'帧'), end='')
        raw = get(API + 'pets/%s/%s' % (key, urllib.parse.quote(rel)), binary=True)
        if not raw: print('X'); continue
        tmp = os.path.join(outdir, '_src.webp')
        io.open(tmp, 'wb').write(raw)
        sp = pick['spritesheet']
        cmd = [sys.executable, 'tools/pet2pixel.py', tmp, '--out', os.path.join(outdir, 'idle.png'),
               '--height', str(a.height), '--colors', str(a.colors), '--every', str(a.every),
               '--fps', str(sp.get('fps', 12)), '--grid', str(sp['columns']), str(sp['rows']),
               '--count', str(sp['frameCount']), '--fw', str(sp['frameWidth']), '--fh', str(sp['frameHeight'])]
        r = subprocess.run(cmd, capture_output=True, text=True)
        print((r.stdout.strip().split(':')[-1] if r.returncode == 0 else 'FAIL ' + r.stderr.strip()[-120:]))
        try: os.remove(tmp)
        except Exception: pass

main()
