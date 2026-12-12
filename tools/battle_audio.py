"""Original short mono SoundPool cues. One hand-scored motif per character."""
import json
from math import exp, sin, tau, tanh, sqrt
import random
from pathlib import Path
import struct
import wave

RATE = 22050
ROOT = Path(__file__).resolve().parents[1]
# pitch, articulations, intervals, note spacing (ms), attack noise
SCORES = {
    "gpt": (392, "glass", (0, 7, 16), 54, .09),       # three planes of a prism
    "claude": (220, "wood", (12, 7, 4, 0), 62, .52),  # keys and a closing stamp
    "doubao": (330, "pop", (0, 5, 12), 77, .08),
    "deepseek": (147, "sonar", (12, 0, 7), 85, .14),
    "gemini": (440, "bell", (0, 12, 7, 19), 40, .05),
    "qianwen": (294, "lute", (0, 4, 7, 14), 59, .17),
    "kimi": (523, "felt", (7, 4, 0), 72, .64),
    "grok": (196, "radio", (0, 12, 0, 3), 43, .28),
    "minimax": (247, "voice", (0, 3, 10), 82, .04),
    "stepfun": (262, "wood", (0, 2, 5, 7), 47, .22),
    "ernie": (349, "lute", (7, 2, 0), 70, .31),
    "hunyuan": (185, "glass", (0, 12, 7), 91, .15),
    "ling": (587, "bell", (0, 7, 12), 83, .18),
    "llama": (196, "felt", (12, 9, 5), 62, .16),
    "longcat": (415, "pop", (7, 0, 9, 12), 42, .17),
    "unisound": (466, "sonar", (0, 3, 0), 67, .05),
    "cohere": (277, "wood", (7, 0, 12), 78, .37),
    "mistral": (330, "flute", (0, 2, 7, 9), 37, .43),
    "mimo": (370, "radio", (0, 7, 4), 64, .09),
    "cursor": (247, "keys", (0, 0, 7, 12), 51, .8),
    "nemotron": (123, "drive", (0, 7, 12, 19), 59, .27),
    "rwkv": (311, "sonar", (0, 7, 0, 7), 57, .1),
    "comfyui": (392, "keys", (0, 4, 11), 77, .24),
    "ollama": (165, "felt", (7, 12, 0), 84, .25),
    "moss": (196, "voice", (7, 4, 0), 64, .16),
    "suno": (294, "lute", (0, 7, 12, 16), 33, .04),
    "stability": (440, "flute", (12, 7, 2), 82, .48),
    "ascend": (147, "drive", (0, 4, 7, 12), 48, .34),
}


def render(role, stage):
    root, instrument, notes, beat, grit = SCORES[role]
    impact = stage in ('touch', 'accent')
    rich = stage in ('chord', 'accent')
    rng = random.Random(role + stage)
    buffer = [0] * int(RATE * (.55 if rich else .36))
    if impact:
        notes = (notes[-1]-12, 0, 7) if rich else (notes[1]-12, 0)
    elif not rich:
        notes = notes[:2]
    for index, semitone in enumerate(notes):
        start = round(RATE * index * beat / (2300 if impact else 1000))
        f = root * 2**(semitone/12)
        # Keep upper harmonics mellow on a phone speaker.
        f = min(f, 1350)
        noise = 0
        for n in range(start, len(buffer)):
            t = (n - start) / RATE
            noise = .68*noise + .32*rng.uniform(-1, 1)
            p = tau * f * t
            v = sin(p)
            decay = 15
            if instrument == 'glass':
                v += .41*sin(2.01*p) + .18*sin(3.94*p)
                decay = 11
            elif instrument == 'wood':
                v = sin(p + .85*sin(2.7*p)*exp(-70*t)) + .38*sin(2*p)
                decay = 29
            elif instrument in ('sonar', 'pop'):
                sign = -1 if impact else 1
                v = sin(p - sign * f * .03 * (1-exp(-46*t)) + .32*sin(t*34))
                decay = 24 if instrument == 'pop' else 9
            elif instrument == 'bell':
                v += .37*sin(p*2.73)*exp(-7*t) + .21*sin(4.1*p)
                decay = 10
            elif instrument == 'lute':
                v += (.42*sin(2*p)+.26*sin(3*p)+.2*sin(4*p))*exp(-16*t)
            elif instrument == 'felt':
                v = sin(p)*.7 + .25*sin(p*1.006) + .3*sin(2*p)
                decay = 19
            elif instrument == 'radio':
                v = tanh(2*sin(p+sin(91*t)))*(.7+.29*sin(123*t))
                decay = 21
            elif instrument == 'voice':
                v = sin(p + .7*sin(38*t)) + .3*sin(2*p+.6*sin(38*t))+.27*sin(3*p)
                decay = 10
            elif instrument == 'flute':
                v = sin(p+.4*sin(31*t)) + .19*sin(2*p) + noise*.4
                decay = 12
            elif instrument == 'keys':
                v += .48*sin(3.2*p)*exp(-42*t)
                decay = 36
            elif instrument == 'drive':
                v = tanh(sin(p)+.54*sin(p*1.01)+.55*sin(2*p))
            attack = 65 if instrument in ('voice', 'flute') else 420
            value = (1-exp(-attack*t))*v*exp(-decay*t) + grit*3*noise*exp(-53*t)
            if impact and index == 0:
                value += .76*sin(tau*(107*t+2.5*(1-exp(-38*t))))*exp(-23*t)
            buffer[n] += value
    for n, value in enumerate(buffer):
        buffer[n] = tanh(value*.83)*min(1, n/50, (len(buffer)-n)/550)
    rms = sqrt(sum(v*v for v in buffer)/len(buffer))
    gain = min(.165 / rms, .82 / max(map(abs, buffer)))
    return struct.pack('<%dh' % len(buffer), *(round(x*gain*32767) for x in buffer))


if __name__ == '__main__':
    out = ROOT/'art/audio/battle'
    out.mkdir(exist_ok=True)
    market = json.loads((ROOT/'content/market.json').read_text(encoding='utf8'))
    assert set(SCORES) == {key for key, row in market.items() if row['skills']}
    for key in SCORES:
        for cue in ('draw', 'touch', 'chord', 'accent'):
            with wave.open(str(out/f'{key}_{cue}.wav'), 'wb') as file:
                file.setparams((1, 2, RATE, 0, 'NONE', 'NONE'))
                file.writeframes(render(key, cue))
