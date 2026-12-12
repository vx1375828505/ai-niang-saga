"""Render original short electronic game cues with Python 3 and ffmpeg."""
import math
from pathlib import Path
import random
import struct
import subprocess

rate = 44100
tau = math.tau
rng = random.Random(104)
def make(label, width, notes, noise=0):
    result = bytearray()
    for i in range(int(rate * width)):
        t = i / rate
        v = noise * rng.uniform(-1, 1) * math.exp(-35*t)
        for start, length, freq, change, amp in notes:
            u = t - start
            if 0 <= u < length:
                phase = tau * (freq*u + change*u*u*.5/length)
                env = min(u/.004, 1) * (1-u/length)**2
                v += amp * env * (math.sin(phase) + .17*math.sin(phase*2.005))
        result.extend(struct.pack('<h', round(25500*math.tanh(v))))
    path = Path("art/audio") / ("cue_" + label + ".ogg")
    subprocess.run(["ffmpeg", "-loglevel","error","-y","-f","s16le","-ar",str(rate),"-ac","1",
                    "-i","pipe:0","-c:a","libvorbis","-q:a","4",str(path)],input=result,check=True)

make("tap", .09, [(0,.08,920,-360,.33),(.019,.065,1360,-280,.18)])
make("hit", .27, [(0,.26,152,-126,1),(0,.06,890,-814,.4),(.02,.24,90,-40,.50)],.4)
make("rise", .64, [(i*.052,.34,n,n*.13,.27) for i,n in enumerate([247,370,494,622,740,988])])
make("block", .35, [(0,.27,641,-50,.32),(.024,.31,961,-90,.21),(.055,.25,320,0,.65)],.09)
make("win", 1.12, [(i*.108,.49,n,0,.41) for i,n in enumerate([392,494,587,784,740,988])]+[(.54,.57,494,0,.24),(.54,.57,1175,0,.29)])
