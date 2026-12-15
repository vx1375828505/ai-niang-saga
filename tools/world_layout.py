#!/usr/bin/env python3
"""8 张独立地图的布局（系统侧，2026-12-15）。

改布局只改这个脚本，然后运行：
    python3 tools/world_layout.py
它会重新生成
  - core/src/main/kotlin/com/aitrainer/game/world/MapLayouts.kt（游戏读的数据，别手改）
  - docs/WORLD_MAP_SPEC.md 里 <!-- grids:start --> 到 <!-- grids:end --> 之间的格子图
并做一遍可达性检查：从入口出发，所有传送点、大厦门、副本门、营地、导览牌、刷怪区都要走得到。

格子图例（每格 60×60 像素，地图底图 = 宽格数×60 × 高格数×60）：
  #  挡路的景物（按本图主题画：树、围栏、机柜、灯架、花坛……）
  .  可走的地面        =  可走的大路        ,  可走的小路/土路    o  可走的广场地砖
  ~  水（不可走）      F  地标/喷泉/雕塑（不可走）
  B  主线大厦本体（不可走）                  D  大厦门口（可走，踩上去进大厦）
  g  副本门的门楼（不可走）                  G  副本入口（可走，踩上去进副本）
  P  传送点（可走，踩上去传送到另一张图）    R  预留传送台（以后新分支用，现在不可走）
  S  排行榜/导览牌（不可走，站在它正下方一格点开）
  H  营地（可走，踩上去花钱回血）
"""
import json, os, sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TILE_PX = 60
WALK = set('.=,oDGPH')

maps = []

class Map:
    def __init__(self, id, w, h):
        self.id, self.w, self.h = id, w, h
        self.m = [['.'] * w for _ in range(h)]
        for x in range(w): self.m[0][x] = '#'; self.m[h-1][x] = '#'
        for y in range(h): self.m[y][0] = '#'; self.m[y][w-1] = '#'
        self.portals, self.gates, self.npcs, self.spawns, self.reserved = [], [], [], [], []
        self.building = None; self.assoc = None; self.board = None; self.camp = None; self.entry = None
        self.keep = set()
        self.seed = 7 + sum(map(ord, id))
    def s(self, x, y, c):
        if 0 <= x < self.w and 0 <= y < self.h: self.m[y][x] = c
    def t(self, x, y):
        return self.m[y][x] if 0 <= x < self.w and 0 <= y < self.h else '#'
    def hl(self, y, x0, x1, c='='):
        for x in range(min(x0, x1), max(x0, x1) + 1): self.s(x, y, c)
    def vl(self, x, y0, y1, c='='):
        for y in range(min(y0, y1), max(y0, y1) + 1): self.s(x, y, c)
    def rect(self, x, y, w, h, c):
        for yy in range(y, y + h):
            for xx in range(x, x + w): self.s(xx, yy, c)
    def bld(self, x, y, w, h):
        self.rect(x, y, w, h, 'B'); self.s(x + w // 2, y + h, 'D')
        self.building = dict(x=x, y=y, w=w, h=h, doorX=x + w // 2, doorY=y + h)
        self.keep |= around(x + w // 2, y + h + 1)
    def lake(self, x0, y0, x1, y1):
        cx, cy = (x0 + x1) / 2, (y0 + y1) / 2; rx, ry = (x1 - x0 + 1) / 2, (y1 - y0 + 1) / 2
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                if ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2 < 1: self.s(x, y, '~')
    def portal(self, x, y, to):
        self.s(x, y, 'P')
        ax, ay = x, y
        if x == 0: ax = 1
        elif x == self.w - 1: ax = self.w - 2
        elif y == 0: ay = 1
        elif y == self.h - 1: ay = self.h - 2
        self.portals.append(dict(x=x, y=y, to=to, arriveX=ax, arriveY=ay))
        self.keep |= around(ax, ay)
    def pad(self, x, y, angle):
        """预留传送台：以后按 AI 发展史长出新分支时，把 R 换成 P"""
        self.s(x, y, 'R'); self.reserved.append(dict(x=x, y=y, angle=angle))
    def gate(self, dungeon, x, y, big=False):
        """副本入口：G 是入口格，正上方是门楼 g（大副本门楼 3 宽 2 高）"""
        if big: self.rect(x - 1, y - 2, 3, 2, 'g')
        else: self.s(x, y - 1, 'g')
        self.s(x, y, 'G')
        self.gates.append(dict(dungeon=dungeon, x=x, y=y, big=big))
        self.keep |= around(x, y)
    def npc(self, id, x, y):
        self.npcs.append(dict(id=id, x=x, y=y)); self.keep |= around(x, y)
    def zone(self, id, x, y, w, h, beasts, elite=False):
        self.spawns.append(dict(id=id, x=x, y=y, w=w, h=h, beasts=beasts, elite=elite))
        self.keep |= {(xx, yy) for yy in range(y, y + h) for xx in range(x, x + w)}
    def rnd(self):
        self.seed = (self.seed * 16807) % 2147483647; return self.seed / 2147483647
    def scatter(self, p, x0=1, y0=1, x1=None, y1=None, extra=()):
        x1 = self.w - 2 if x1 is None else x1; y1 = self.h - 2 if y1 is None else y1
        keep = self.keep | set(extra)
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                if self.m[y][x] == '.' and (x, y) not in keep and self.rnd() < p: self.m[y][x] = '#'
    def rows(self): return [''.join(r) for r in self.m]

def around(x, y, r=1):
    return {(x + dx, y + dy) for dy in range(-r, r + 1) for dx in range(-r, r + 1)}

def box(x0, y0, x1, y1):
    return {(x, y) for y in range(y0, y1 + 1) for x in range(x0, x1 + 1)}

# ================= 世界树（和 WorldTree.kt 的 WORLD 一一对应，改这里也要改那里，测试会对一遍） =================
# 剧情 8 张图手工排；公司图和分支枢纽用模板生成。
CHILDREN = {}
def child(parent, id): CHILDREN.setdefault(parent, []).append(id)
for parent, kids in [
    ('plaza', ['launch', 'hq', 'valley', 'exchange', 'jungle', 'bigtech', 'startup', 'studio']),
    ('hq', ['xhq']),
    ('valley', ['google', 'cohere', 'cursor']),
    ('exchange', ['huawei']),
    ('jungle', ['datacenter', 'meta', 'mistral', 'zhipu', 'workshop']),
    ('bigtech', ['baidu', 'tencent', 'alibaba', 'bytedance', 'ant', 'meituan', 'xiaomi']),
    ('startup', ['minimax', 'stepfun', 'moonshot', 'unisound']),
    ('studio', ['stability', 'suno']),
]:
    for k in kids: child(parent, k)
PARENT = {k: p for p, ks in CHILDREN.items() for k in ks}

# ================= plaza 中央广场（枢纽，宏伟大图 30×40） =================
m = Map('plaza', 30, 40)
m.rect(6, 12, 18, 16, 'o')                      # 中央大广场地砖 x6..23 y12..27
m.rect(13, 18, 4, 4, 'F')                        # 中央喷泉/AI 发展史纪念碑 x13..16 y18..21
m.rect(13, 9, 4, 2, 'S')                         # 老板身价排行榜/副本导览大屏 x13..16 y9..10
m.board = dict(x=13, y=9, w=4, h=2, useX=14, useY=11)
m.keep |= box(13, 11, 16, 11)
m.vl(14, 1, 8); m.vl(15, 1, 8)                   # 北大道（去发布会）
m.vl(14, 28, 38); m.vl(15, 28, 38)               # 南大道（去交易所）
m.hl(19, 1, 5); m.hl(20, 1, 5)                   # 西大道（去开源丛林）
m.hl(19, 24, 28); m.hl(20, 24, 28)
m.hl(6, 16, 28)                                  # 东北路（去总部）
m.hl(26, 24, 28)                                 # 东南路（去硅谷）
m.vl(28, 20, 26)
m.bld(3, 3, 7, 4)                                # 训练师协会（主线第一段「入会」）门 (6,7)
m.assoc = m.building; m.building = None
m.vl(6, 8, 11, ',')
m.portal(15, 0, 'launch'); m.portal(29, 6, 'hq'); m.portal(29, 26, 'valley')
m.portal(15, 39, 'exchange'); m.portal(0, 20, 'jungle')
m.portal(0, 8, 'bigtech'); m.hl(8, 1, 5, '='); m.vl(5, 9, 11, '=')
m.portal(0, 33, 'startup'); m.hl(33, 1, 6, '='); m.vl(6, 28, 32, '=')
m.portal(29, 30, 'studio'); m.hl(30, 24, 28, '='); m.vl(24, 28, 29, '=')
m.pad(22, 0, 20); m.vl(22, 1, 5, ',')            # 预留：以后的新分支
m.pad(29, 14, 90); m.hl(14, 24, 28, ',')
m.pad(10, 39, 190); m.vl(10, 28, 38, ',')
m.s(8, 25, 'H'); m.camp = dict(x=8, y=25); m.keep |= around(8, 25)
m.npc('rival', 20, 16)                           # 主线「竞技场」对手训练师
m.zone('plaza_w1', 2, 23, 3, 6, ['spam'])
m.zone('plaza_e1', 25, 9, 3, 4, ['spam'])
m.zone('plaza_elite', 18, 2, 3, 3, ['spam'], elite=True)
m.lake(21, 31, 28, 37)
m.entry = (14, 23)
m.keep |= around(14, 23) | box(13, 22, 16, 23)
m.scatter(0.08)
maps.append(m)

# ================= launch 发布会会场（主线 Boss GPT，赢了收服 GPT） =================
m = Map('launch', 18, 24)
m.bld(5, 3, 8, 4)                                # 发布会大厅 门 (9,7)
m.vl(9, 8, 22); m.hl(12, 3, 15, ',')
for y in range(9, 21, 2): m.s(2, y, '#'); m.s(15, y, '#')   # 舞台灯架
m.portal(9, 23, 'plaza')
m.s(4, 21, 'H'); m.camp = dict(x=4, y=21); m.keep |= around(4, 21)
m.zone('launch_1', 4, 14, 4, 5, ['flash'])
m.zone('launch_elite', 11, 16, 4, 3, ['flash'], elite=True)
m.entry = (9, 22)
m.scatter(0.06, extra=box(3, 8, 14, 21))
maps.append(m)

# ================= hq OpenAI 总部（主线 Boss Altman） =================
m = Map('hq', 18, 24)
m.bld(6, 2, 6, 5)                                # 总部大楼 门 (9,7)
m.vl(9, 8, 20); m.hl(20, 1, 8); m.hl(8, 10, 16)
m.rect(3, 10, 2, 3, '#'); m.rect(13, 12, 2, 3, '#')         # 树篱花坛
m.portal(0, 20, 'plaza'); m.portal(17, 8, 'xhq')
m.s(3, 21, 'H'); m.camp = dict(x=3, y=21); m.keep |= around(3, 21)
m.zone('hq_1', 2, 14, 4, 4, ['leak'])
m.zone('hq_elite', 12, 16, 4, 3, ['leak'], elite=True)
m.entry = (1, 20)
m.scatter(0.08)
maps.append(m)

# ================= xhq X 总部（主线 Boss 马斯克；大副本 Grok） =================
m = Map('xhq', 18, 24)
m.bld(6, 3, 6, 5)                                # X 总部大楼 门 (9,8)
m.vl(9, 9, 15); m.hl(15, 1, 8); m.hl(17, 9, 14, ','); m.vl(14, 18, 19, ',')
m.rect(13, 9, 2, 3, 'F')                         # 火箭发射台
m.portal(0, 15, 'hq')
m.gate('grok', 14, 20, big=True)
m.s(3, 16, 'H'); m.camp = dict(x=3, y=16); m.keep |= around(3, 16)
m.zone('xhq_1', 2, 18, 4, 4, ['flash', 'leak'])
m.zone('xhq_elite', 2, 3, 3, 4, ['leak'], elite=True)
m.entry = (1, 15)
m.scatter(0.08, extra=box(12, 8, 16, 13))
maps.append(m)

# ================= valley Anthropic 园区（主线 Boss Claude，赢了收服 Claude） =================
m = Map('valley', 18, 24)
m.bld(8, 3, 6, 4)                                # 研发园区主楼 门 (11,7)
m.hl(7, 1, 10); m.hl(7, 12, 16); m.vl(10, 8, 18, ','); m.hl(18, 3, 16, ','); m.hl(13, 11, 16, ',')
m.portal(0, 7, 'plaza'); m.portal(17, 7, 'google'); m.portal(17, 13, 'cohere'); m.portal(17, 18, 'cursor')
m.lake(12, 19, 16, 22)
m.s(2, 8, 'H'); m.camp = dict(x=2, y=8); m.keep |= around(2, 8)
m.zone('valley_1', 2, 19, 5, 3, ['ghost'])
m.zone('valley_elite', 3, 11, 4, 4, ['ghost'], elite=True)
m.entry = (1, 7)
m.scatter(0.08)
maps.append(m)

# ================= exchange 算力交易所 / NVIDIA（主线 Boss 黄仁勋） =================
m = Map('exchange', 18, 24)
m.bld(5, 4, 8, 4)                                # 交易所大楼 门 (9,8)
m.vl(3, 1, 13); m.hl(8, 3, 8); m.hl(13, 3, 16)
m.portal(3, 0, 'plaza'); m.portal(17, 13, 'huawei')
m.gate('nemotron', 14, 12)
m.lake(9, 16, 16, 21)
m.s(2, 2, 'H'); m.camp = dict(x=2, y=2); m.keep |= around(2, 2)
m.zone('exchange_1', 2, 15, 5, 5, ['miner'])
m.zone('exchange_elite', 13, 2, 3, 4, ['miner'], elite=True)
m.entry = (3, 1)
m.scatter(0.08)
maps.append(m)

# ================= jungle 开源丛林（野外枢纽） =================
m = Map('jungle', 24, 30)
m.hl(14, 3, 22, ','); m.vl(3, 15, 28, ',')
m.vl(10, 4, 13, ','); m.hl(4, 4, 18, ','); m.vl(18, 1, 13, ',')
m.vl(12, 15, 25, ','); m.hl(25, 4, 20, ',')
m.hl(9, 1, 9, ','); m.hl(22, 1, 2, ','); m.vl(4, 1, 3, ',')
m.portal(23, 14, 'plaza'); m.portal(3, 29, 'datacenter')
m.portal(0, 22, 'meta'); m.portal(0, 9, 'mistral'); m.portal(4, 0, 'zhipu'); m.portal(18, 0, 'workshop')
m.s(21, 15, 'H'); m.camp = dict(x=21, y=15); m.keep |= around(21, 15)
m.zone('jungle_1', 5, 22, 5, 2, ['bug'])
m.zone('jungle_2', 14, 15, 5, 2, ['bug', 'spam'])
m.zone('jungle_elite', 19, 18, 3, 4, ['bug'], elite=True)
m.entry = (22, 14)
m.scatter(0.42)
maps.append(m)

# ================= datacenter DeepSeek 算力中心（主线 Boss 梁文锋） =================
m = Map('datacenter', 18, 24)
m.bld(5, 9, 6, 4)                                # 机房主楼 门 (8,13)
m.vl(14, 1, 5); m.hl(5, 3, 14); m.vl(3, 6, 14); m.hl(14, 3, 13)
for y in (17, 19, 21):
    for x in range(2, 16):
        if x not in (4, 9, 13): m.s(x, y, '#')   # 机柜排，留过道
m.portal(14, 0, 'jungle')
m.gate('deepseek', 13, 10)
m.s(15, 2, 'H'); m.camp = dict(x=15, y=2); m.keep |= around(15, 2)
m.zone('datacenter_1', 2, 18, 14, 1, ['heat'])
m.zone('datacenter_elite', 5, 22, 8, 1, ['heat'], elite=True)
m.entry = (14, 1)
m.scatter(0.06, y1=15)
maps.append(m)

# ================= 模板：公司图和分支枢纽（18×24） =================
# 回上一层的传送点固定在底边正中；去下一层的传送点按顺序占 7 个边缘位；副本门最多 4 个。
CHILD_SLOTS = [(9, 0), (0, 12), (17, 12), (0, 5), (17, 5), (0, 19), (17, 19)]
GATE_SLOTS = [(6, 8), (12, 8), (6, 16), (12, 16)]
def template(id, gates=(), big=None, beasts=('spam',), landmark=True):
    m = Map(id, 18, 24)
    kids = CHILDREN.get(id, [])
    top = big is not None or (kids and True)
    m.vl(9, 1 if not big else 6, 22); m.hl(12, 1, 16)
    m.portal(9, 23, PARENT[id])
    slots = CHILD_SLOTS if not big else CHILD_SLOTS[1:]
    for k, (x, y) in zip(kids, slots):
        m.portal(x, y, k)
        if x == 0: m.hl(y, 1, 8)
        elif x == 17: m.hl(y, 10, 16)
    if big:
        m.gate(big, 9, 5, big=True)
    if landmark:
        m.rect(12, 2, 4, 3, 'F')                 # 公司标志性建筑（外景地标，不能进）
    for d, (x, y) in zip(gates, GATE_SLOTS):
        m.gate(d, x, y)
        m.hl(y, min(x, 9) + (1 if x < 9 else 0), max(x, 9) - (1 if x > 9 else 0), ',')
    m.s(3, 21, 'H'); m.camp = dict(x=3, y=21); m.hl(21, 4, 8, ','); m.keep |= around(3, 21)
    m.zone(id + '_1', 12, 19, 4, 3, list(beasts))
    m.zone(id + '_elite', 2, 1 if not landmark else 2, 4, 2, [beasts[0]], elite=True)
    m.entry = (9, 22)
    m.scatter(0.07)
    maps.append(m)

template('bigtech', beasts=('spam',))
template('startup', beasts=('spam', 'flash'))
template('studio', gates=['comfyui'], beasts=('flash',))
template('google', big='gemini', beasts=('ghost', 'flash'))
template('cohere', gates=['cohere'], beasts=('ghost',))
template('cursor', gates=['cursor'], beasts=('bug', 'ghost'))
template('huawei', gates=['ascend'], beasts=('miner', 'heat'))
template('meta', gates=['llama'], beasts=('bug',))
template('mistral', gates=['mistral'], beasts=('bug', 'ghost'))
template('zhipu', gates=['glm'], beasts=('bug', 'spam'))
template('workshop', gates=['ollama', 'rwkv', 'moss'], beasts=('bug',))
template('baidu', gates=['ernie'], beasts=('spam',))
template('tencent', gates=['hunyuan'], beasts=('spam', 'flash'))
template('alibaba', beasts=('spam', 'miner'))
template('bytedance', beasts=('spam', 'flash'))
template('ant', gates=['ling'], beasts=('spam', 'leak'))
template('meituan', gates=['longcat'], beasts=('spam',))
template('xiaomi', gates=['mimo'], beasts=('spam', 'leak'))
template('minimax', gates=['minimax'], beasts=('spam', 'flash'))
template('stepfun', gates=['stepfun'], beasts=('spam', 'ghost'))
template('moonshot', beasts=('spam', 'ghost'))
template('unisound', gates=['unisound'], beasts=('spam', 'flash'))
template('stability', gates=['stability'], beasts=('flash',))
template('suno', gates=['suno'], beasts=('flash', 'spam'))

# ================= 检查 =================
def check(m):
    rows = m.rows(); errs = []
    def t(x, y): return rows[y][x] if 0 <= x < m.w and 0 <= y < m.h else '#'
    npc = {(n['x'], n['y']) for n in m.npcs}
    sx, sy = m.entry
    if t(sx, sy) not in WALK: errs.append('entry not walkable')
    seen = {(sx, sy)}; q = [(sx, sy)]
    while q:
        x, y = q.pop()
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            p = (x + dx, y + dy)
            if p not in seen and t(*p) in WALK and p not in npc:
                seen.add(p); q.append(p)
    def need(x, y, what):
        if (x, y) not in seen: errs.append('unreachable %s (%d,%d)' % (what, x, y))
    for p in m.portals: need(p['x'], p['y'], 'portal ' + p['to']); need(p['arriveX'], p['arriveY'], 'arrive ' + p['to'])
    for g in m.gates: need(g['x'], g['y'], 'gate ' + g['dungeon'])
    for b, name in ((m.building, 'door'), (m.assoc, 'assoc')):
        if b: need(b['doorX'], b['doorY'], name)
    if m.board: need(m.board['useX'], m.board['useY'], 'board')
    if m.camp: need(m.camp['x'], m.camp['y'], 'camp')
    for n in m.npcs:
        if not any((n['x'] + a, n['y'] + b) in seen for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))): errs.append('npc ' + n['id'])
    for z in m.spawns:
        tiles = [(x, y) for y in range(z['y'], z['y'] + z['h']) for x in range(z['x'], z['x'] + z['w'])]
        ok = [p for p in tiles if p in seen and t(*p) in '.,=o']
        if len(ok) < 3: errs.append('zone %s only %d tiles' % (z['id'], len(ok)))
    return errs

ids = [m.id for m in maps]
assert len(ids) == len(set(ids))
for m in maps:
    want = set(CHILDREN.get(m.id, [])) | ({PARENT[m.id]} if m.id in PARENT else set())
    got = {p['to'] for p in m.portals}
    assert want == got, (m.id, want, got)
bad = 0
for m in maps:
    for e in check(m): print(m.id, e); bad += 1
if bad: sys.exit('layout check failed')

# ================= 生成 Kotlin =================
def kstr(s): return '"' + s.replace('\\', '\\\\').replace('"', '\\"') + '"'
def rect(d): return 'Rect(%d, %d, %d, %d)' % (d['x'], d['y'], d['w'], d['h'])
out = []
out.append('package com.aitrainer.game.world\n')
out.append('// 本文件由 tools/world_layout.py 生成，别手改：改布局请改脚本再运行 python3 tools/world_layout.py。')
out.append('// 图例和每张图要画什么见 docs/WORLD_MAP_SPEC.md。\n')
out.append('object MapLayouts {')
out.append('    const val TILE_PX = %d\n' % TILE_PX)
out.append('    val ALL: List<MapLayout> = listOf(')
items = []
for m in maps:
    L = []
    L.append('        MapLayout(')
    L.append('            id = %s, w = %d, h = %d,' % (kstr(m.id), m.w, m.h))
    L.append('            entry = Cell(%d, %d),' % m.entry)
    L.append('            rows = listOf(')
    L.append(',\n'.join('                ' + kstr(r) for r in m.rows()))
    L.append('            ),')
    L.append('            portals = listOf(%s),' % ', '.join('Portal(%d, %d, %s, Cell(%d, %d))' % (p['x'], p['y'], kstr(p['to']), p['arriveX'], p['arriveY']) for p in m.portals))
    L.append('            building = %s,' % ('Building(%s, Cell(%d, %d))' % (rect(m.building), m.building['doorX'], m.building['doorY']) if m.building else 'null'))
    L.append('            gates = listOf(%s),' % ', '.join('DungeonGate(%s, Cell(%d, %d), big = %s)' % (kstr(g['dungeon']), g['x'], g['y'], 'true' if g['big'] else 'false') for g in m.gates))
    L.append('            spawns = listOf(%s),' % ', '.join('SpawnZone(%s, %s, listOf(%s), elite = %s)' % (kstr(z['id']), rect(z), ', '.join(kstr(b) for b in z['beasts']), 'true' if z['elite'] else 'false') for z in m.spawns))
    L.append('            npcs = listOf(%s),' % ', '.join('NpcSpot(%s, Cell(%d, %d))' % (kstr(n['id']), n['x'], n['y']) for n in m.npcs))
    L.append('            camp = %s,' % ('Cell(%d, %d)' % (m.camp['x'], m.camp['y']) if m.camp else 'null'))
    L.append('            board = %s,' % ('Board(%s, Cell(%d, %d))' % (rect(m.board), m.board['useX'], m.board['useY']) if m.board else 'null'))
    L.append('            assoc = %s,' % ('Building(%s, Cell(%d, %d))' % (rect(m.assoc), m.assoc['doorX'], m.assoc['doorY']) if m.assoc else 'null'))
    L.append('            reservedPads = listOf(%s)' % ', '.join('ReservedPad(Cell(%d, %d), %d)' % (r['x'], r['y'], r['angle']) for r in m.reserved))
    L.append('        )')
    items.append('\n'.join(L))
out.append(',\n'.join(items))
out.append('    )')
out.append('}')
open(os.path.join(ROOT, 'core/src/main/kotlin/com/aitrainer/game/world/MapLayouts.kt'), 'w').write('\n'.join(out) + '\n')

# ================= 文档格子图 =================
doc = os.path.join(ROOT, 'docs/WORLD_MAP_SPEC.md')
if os.path.exists(doc):
    text = open(doc, encoding='utf-8').read()
    a, b = '<!-- grids:start -->', '<!-- grids:end -->'
    if a in text and b in text:
        g = [a, '']
        for m in maps:
            g.append('### %s（%d×%d 格，底图 %d×%d 像素）\n' % (m.id, m.w, m.h, m.w * TILE_PX, m.h * TILE_PX))
            g.append('```')
            g.append('     ' + ''.join(str(x % 10) for x in range(m.w)))
            for y, r in enumerate(m.rows()): g.append('%3d  %s' % (y, r))
            g.append('```\n')
        g.append(b)
        text = text[:text.index(a)] + '\n'.join(g) + text[text.index(b) + len(b):]
        open(doc, 'w', encoding='utf-8').write(text)
for m in maps:
    print(m.id, m.w, m.h, 'gates', [g['dungeon'] for g in m.gates])
