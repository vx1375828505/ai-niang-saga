#!/usr/bin/env python3
"""把 art/hd 里安卓版要用的高清立绘缩小一份放进 art/hd_android/（安卓 APK 用）。

- 裁掉四周透明边，高度缩到 420 像素，压成 256 色 PNG（体积约原来的 1/5，手机上看不出差别）
- 安卓版每个 AI 娘用 3 套造型（不够 3 套的用现有的），4 个真人 Boss 各 1 张
- 换了 art/hd 的原图后重新跑一次：python3 tools/make_android_hd.py
"""
import os
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, 'art', 'hd')
OUT = os.path.join(ROOT, 'art', 'hd_android')

# 和 core/.../AiTrainerGame.kt 里的 LOOKS 保持一致：第 1 套 → 第 3 套
LOOKS = {
    'claude': ['claude', 'claude_maid', 'claude_noble'],
    'deepseek': ['deepseek', 'deepseek_v2'],
    'doubao': ['doubao', 'doubao_v3', 'doubao_v2'],
    'gemini': ['gemini', 'gemini_v2'],
    'glm': ['glm', 'glm_v2', 'glm_v3'],
    'gpt': ['gpt', 'gpt_v2', 'gpt_v3'],
    'grok': ['grok', 'grok_v2', 'grok_v3'],
    'kimi': ['kimi', 'kimi_v2', 'kimi_v3'],
    'minimax': ['minimax', 'minimax_v2', 'minimax_v3'],
    'qianwen': ['qianwen', 'qianwen_v2', 'qianwen_v3'],
    # 第二批 19 个（路边切磋加入），各 1 套
    **{k: [k] for k in ['stepfun', 'ernie', 'hunyuan', 'ling', 'llama', 'longcat', 'unisound', 'cohere',
                        'mistral', 'cursor', 'nemotron', 'rwkv', 'comfyui', 'ollama', 'moss', 'suno',
                        'stability', 'ascend']},
    'mimo': ['mimo_v2'],
}
PEOPLE = ['boss_altman', 'boss_jensen', 'boss_liang', 'boss_musk']
H = 420


def main():
    os.makedirs(OUT, exist_ok=True)
    names = [n for v in LOOKS.values() for n in v] + PEOPLE
    total = 0
    for n in names:
        im = Image.open(os.path.join(SRC, n + '.png')).convert('RGBA')
        im = im.crop(im.getbbox())
        if im.height > H:
            im = im.resize((round(im.width * H / im.height), H), Image.LANCZOS)
        im = im.quantize(256, method=Image.FASTOCTREE)
        p = os.path.join(OUT, n + '.png')
        im.save(p, optimize=True)
        total += os.path.getsize(p)
    print(f'{len(names)} 张 → art/hd_android/，共 {total // 1024} KB')


if __name__ == '__main__':
    main()
