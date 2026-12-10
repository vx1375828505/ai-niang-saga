# 自己合成的 8-bit 电子风背景音乐（原创旋律，无版权问题）
# 用法：python3 tools/make_bgm.py <输出目录>，再用 ffmpeg 转成 art/audio/*.ogg
import numpy as np, wave, sys
SR = 32000
def midi(n): return 440.0 * 2 ** ((n - 69) / 12)
NOTE = {'C':0,'D':2,'E':4,'F':5,'G':7,'A':9,'B':11}
def nn(s):  # 'A4' 'C#5'
    n = NOTE[s[0]]; i = 1
    if s[1] == '#': n += 1; i = 2
    elif s[1] == 'b': n -= 1; i = 2
    return 12 * (int(s[i:]) + 1) + n

def pulse(f, t, duty):
    ph = (f * t) % 1.0
    return np.where(ph < duty, 1.0, -1.0)
def tri(f, t):
    ph = (f * t) % 1.0
    return 4 * np.abs(ph - 0.5) - 1
def env(n, a=0.005, d=0.08, s=0.6, r=0.04):
    t = np.arange(n) / SR; L = n / SR
    e = np.ones(n) * s
    e[t < a] = t[t < a] / a
    m = (t >= a) & (t < a + d)
    e[m] = 1 - (1 - s) * (t[m] - a) / d
    rel = t > L - r
    e[rel] *= np.clip((L - t[rel]) / r, 0, 1)
    return e

def song(bpm, chords, bars_lead, bass_div, kick_every, name, lead_duty=0.25, arp_div=4):
    beat = 60 / bpm; bar = beat * 4
    nbar = len(chords)
    N = int(SR * bar * nbar)
    out = np.zeros(N)
    def add(sig, start):
        i = int(start * SR); j = min(N, i + len(sig)); out[i:j] += sig[: j - i]
    rng = np.random.default_rng(7)
    noise = rng.uniform(-1, 1, int(SR * 0.3))
    for b, ch in enumerate(chords):
        root = nn(ch[0]); tones = [nn(x) for x in ch]
        t0 = b * bar
        # 低音：三角波，八分/十六分音符，八度跳
        step = bar / bass_div
        for k in range(bass_div):
            f = midi(root - 24 + (12 if k % 2 else 0))
            n = int(step * SR * 0.9); t = np.arange(n) / SR
            add(0.32 * tri(f, t) * env(n, d=0.05, s=0.7), t0 + k * step)
        # 琶音：12.5% 方波，十六分
        step = beat / arp_div
        seq = tones + [tones[1]]
        for k in range(4 * arp_div):
            f = midi(seq[k % len(seq)] + 12)
            n = int(step * SR * 0.8); t = np.arange(n) / SR
            add(0.07 * pulse(f, t, 0.125) * env(n, d=0.04, s=0.3), t0 + k * step)
        # 主旋律
        for (pos, length, note) in bars_lead[b % len(bars_lead)]:
            if note is None: continue
            f = midi(nn(note)); n = int(length * beat * SR * 0.92); t = np.arange(n) / SR
            vib = 1 + 0.004 * np.sin(2 * np.pi * 5.5 * t) * (t > 0.12)
            ph = np.cumsum(f * vib) / SR
            sig = np.where((ph % 1.0) < lead_duty, 1.0, -1.0)
            add(0.16 * sig * env(n, d=0.1, s=0.65, r=0.03), t0 + pos * beat)
        # 鼓：底鼓（下滑正弦）、军鼓（噪声）、踩镲（短噪声）
        for k in range(4):
            if k % kick_every == 0:
                n = int(0.16 * SR); t = np.arange(n) / SR
                f = 120 * np.exp(-t * 28) + 45
                add(0.55 * np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-t * 18), t0 + k * beat)
            if k % 2 == 1:
                n = int(0.14 * SR)
                add(0.22 * noise[:n] * np.exp(-np.arange(n) / SR * 22), t0 + k * beat)
            for h in range(2):
                n = int(0.03 * SR)
                hh = noise[1000:1000 + n] - np.convolve(noise[1000:1000 + n], np.ones(4) / 4, 'same')
                add(0.10 * hh * np.exp(-np.arange(n) / SR * 90), t0 + k * beat + h * beat / 2)
    # 柔一点：简单低通 + 限幅
    out = np.convolve(out, np.ones(3) / 3, 'same')
    out = np.tanh(out * 1.1) * 0.85
    pcm = (out * 32767).astype(np.int16)
    with wave.open(name, 'wb') as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes(pcm.tobytes())

# ---- 地图曲：Am F C G，124 BPM，轻快 ----
L = lambda *xs: list(xs)
map_lead = [
    L((0,1,'E5'),(1,0.5,'A5'),(1.5,0.5,'G5'),(2,1,'E5'),(3,1,'C5')),
    L((0,1.5,'F5'),(1.5,0.5,'E5'),(2,1,'C5'),(3,1,'A4')),
    L((0,1,'G5'),(1,0.5,'E5'),(1.5,0.5,'G5'),(2,1.5,'C6'),(3.5,0.5,'B5')),
    L((0,1.5,'B5'),(1.5,0.5,'A5'),(2,2,'G5')),
    L((0,0.5,'A5'),(0.5,0.5,'C6'),(1,1,'E6'),(2,0.5,'D6'),(2.5,0.5,'C6'),(3,1,'A5')),
    L((0,1,'A5'),(1,1,'F5'),(2,0.5,'C5'),(2.5,0.5,'F5'),(3,1,'A5')),
    L((0,1,'G5'),(1,1,'E5'),(2,1,'C5'),(3,0.5,'E5'),(3.5,0.5,'G5')),
    L((0,2,'D5'),(2,1,'B4'),(3,1,None)),
]
map_ch = [['A3','C4','E4'],['F3','A3','C4'],['C4','E4','G4'],['G3','B3','D4']] * 4
song(124, map_ch, map_lead, 8, 1, sys.argv[1] + '/bgm_map.wav')

# ---- 战斗曲：Am G F E，152 BPM，紧张 ----
bat_lead = [
    L((0,0.5,'A5'),(0.5,0.5,'A5'),(1,0.5,'C6'),(1.5,0.5,'A5'),(2,1,'E6'),(3,0.5,'D6'),(3.5,0.5,'C6')),
    L((0,1,'B5'),(1,0.5,'G5'),(1.5,0.5,'B5'),(2,1,'D6'),(3,1,'B5')),
    L((0,0.5,'A5'),(0.5,0.5,'F5'),(1,0.5,'A5'),(1.5,0.5,'C6'),(2,1,'F6'),(3,0.5,'E6'),(3.5,0.5,'C6')),
    L((0,1.5,'G#5'),(1.5,0.5,'B5'),(2,1,'E6'),(3,1,'G#5')),
]
bat_ch = [['A3','C4','E4'],['G3','B3','D4'],['F3','A3','C4'],['E3','G#3','B3']] * 4
song(152, bat_ch, bat_lead, 16, 1, sys.argv[1] + '/bgm_battle.wav', lead_duty=0.5)
