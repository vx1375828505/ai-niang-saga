"""Offline mono Foley for SoundPool. No music samples or network/build dependencies.
Each cast combines its crest, movement, contact material and closing texture.
Run with python3 tools/battle_audio.py. The seed affects the noise, not the score.
"""

import random
import struct
import wave
from math import cos, exp, pi, sin, sqrt, tanh, tau
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RATE = 32000
OUT = ROOT / "art/audio/battle"


class Foley:
    def __init__(self, name, length):
        self.rng = random.Random(name)
        self.samples = [0.] * int(length * RATE)

    def sweep(self, at, length, hz, end, level, width=.43, rise=.25, flutter=0):
        """Moving band of air, friction or spray. Two-pole damped noise resonator."""
        start, count = int(at*RATE), int(length*RATE)
        x = y = 0.
        ratio = (end/hz)**(1/count)
        noise = self.rng.random
        for i in range(min(count, len(self.samples)-start)):
            u = i/count
            hz *= ratio
            angle = tau*hz/RATE
            radius = exp(-angle*width)
            sample = (2*cos(angle)*radius*x - radius*radius*y +
                      (noise()-.5)*sqrt(1-radius)*sin(angle)*2.8)
            y, x = x, sample
            envelope = sin(pi*.5*min(u/rise,(1-u)/(1-rise)))**2
            self.samples[start+i] += sample*level*envelope*(1+.25*sin(flutter*tau*u))

    def mode(self, at, hz, decay, level, bend=0, attack=.002):
        """A single decaying resonance. Bend is the initial pitch offset in Hz."""
        start = int(at*RATE)
        for i in range(min(int(decay*RATE*6), len(self.samples)-start)):
            t = i/RATE
            phase = tau*(hz*t + bend*.026*(1-exp(-t/.026)))
            self.samples[start+i] += level*sin(phase)*exp(-t/decay)*min(1,t/attack)

    def fm(self, at, hz, ratio, index, decay, level, bend=0, attack=.002):
        """2-operator FM voice for crisp bells, metal clangs, sci-fi lasers and crystalline hits."""
        start = int(at*RATE)
        mod_decay = decay * .65
        for i in range(min(int(decay*RATE*6), len(self.samples)-start)):
            t = i/RATE
            env = exp(-t/decay)*min(1,t/attack)
            mod = index*exp(-t/mod_decay)*sin(tau*hz*ratio*t)
            phase = tau*(hz*t + bend*.032*(1-exp(-t/.032))) + mod
            self.samples[start+i] += level*sin(phase)*env

    def pulse(self, at, hz, decay, level, drive=3.6, bend=0, attack=.002):
        """Saturated synth/electric burst that cuts clearly on phone speakers."""
        start = int(at*RATE)
        norm = 1.0 / tanh(drive)
        for i in range(min(int(decay*RATE*5.5), len(self.samples)-start)):
            t = i/RATE
            env = exp(-t/decay)*min(1,t/attack)
            phase = tau*(hz*t + bend*.028*(1-exp(-t/.028)))
            raw = sin(phase) + .45*sin(2*phase) + .22*sin(3*phase)
            self.samples[start+i] += level*tanh(drive*raw)*norm*env

    def chord(self, at, freqs, decay, level, stagger=.022):
        """Bright ascending chime/arpeggio for light, heal, stars and musical moves."""
        for idx, freq in enumerate(freqs):
            self.fm(at + idx*stagger, freq, 2.0, 1.35, decay, level*(1.0 - idx*.12))

    def slash(self, at, start_hz, end_hz, length, level):
        """Sharp blade / energy cut with crisp transient edge."""
        self.sweep(at, length, start_hz, end_hz, level*1.15, .14, .12)
        self.fm(at, start_hz*.42, 2.71, 2.8, length*.55, level*.72, bend=(end_hz - start_hz)*.35)

    def wood(self, at, hz, strength):
        self.sweep(at,.036,hz*4.2,hz*1.3,.48*strength,rise=.05)
        for mul, tail, level in [(1,.032,1),(1.58,.021,.52),(2.78,.015,.40),(4.35,.010,.26)]:
            self.mode(at,hz*mul,tail,level*strength,hz*.11,.001)

    def glass(self, at, hz, strength):
        self.fm(at, hz*1.5, 2.76, 2.1, .095, .75*strength, 14)
        for mul, tail, level in [(1,.11,.72),(2.36,.05,.38),(3.92,.028,.22)]:
            self.mode(at,hz*mul,tail,level*strength,9,.002)
        self.sweep(at,.042,4200,1900,.36*strength,.22,.08)

    def thud(self, at, hz, strength):
        self.pulse(at, max(58, hz*.72), .078, strength*1.05, drive=2.6, bend=hz*2.1)
        self.mode(at, hz*1.9, .034, strength*.48, hz*.91)
        self.sweep(at, .095, 580, 96, .75*strength, .48, .05)

    def grains(self, at, span, hz, count, strength, wet=False):
        for _ in range(count):
            r = self.rng.random()
            f = hz*self.rng.uniform(.54,1.65)
            level = strength*self.rng.uniform(.35,1)*(1-.55*r)
            if wet:
                self.mode(at+r*span,f,.018,level,.62*f,.001)
            else:
                self.sweep(at+r*span,self.rng.uniform(.006,.020),f,f*.72,level,.24,.10)

    def finish(self, path):
        # A short, tight room tail. Preserve bright transients so phone speakers separate timbres clearly.
        s = self.samples
        for delay, gain in [(389,.11),(701,-.08),(1013,.055)]:
            for i in range(delay,len(s)):
                s[i] += gain*s[i-delay]
        low = base = 0.
        for i, v in enumerate(s):
            base += .012*(v-base)
            low += .84*(v-base-low)
            s[i] = low*min(1,i/64,(len(s)-1-i)/1440)
        # Match the loudest 150 ms while strictly keeping peak inside BattleAudioTest (1000..20000).
        window = int(RATE*.15)
        power = peak_power = 0.
        for i,v in enumerate(s):
            power += v*v
            if i>=window:
                power -= s[i-window]**2
            peak_power = max(peak_power,power)
        peak_abs = max(map(abs,s)) or 1e-9
        gain = min(.22/sqrt(max(peak_power/window, 1e-12)), .59/peak_abs)
        pcm = [round(v*gain*32767) for v in s]
        pcm[0] = 0
        pcm[-1] = 0
        with wave.open(str(path),'wb') as w:
            w.setparams((1,2,RATE,0,'NONE','NONE'))
            w.writeframes(struct.pack('<%dh'%len(pcm),*pcm))


# A material has its own design and centre frequency, shared between graphics and audio.
MATERIALS = """
wire sketch:430 grid:290 web:340 matrix:228 circuit:385 split:520 code:590
glass lens:578 prism:672 cube:488 eye:524 moon:425 mirror:806 ice:704 glint:970 glass:885
paper cards:1040 book:680 page:1270 quill:1760 scroll:846 fan:1120 news:1530 file:1380
wood clock:618 gear:288 bamboo:405 seal:187 abacus:584 stairs:215 box:260 key:490 cursor:623
cloth dust:1860 film:756 reel:500 wool:348 feather:925 leaf:1210 brush:735 paw:418 rabbit:636
water paint:580 ink:426 tide:330 drop:1180 plume:715 shell:489
swim dragon:129 whale:175 ghost:266 snake:208 gale:337 wind:445
ring voice:289 twins:380 note:544 mic:345 fork:475 echo:309 crowd:213 piano:330
metal chain:386 crown:490 coin:728 bell:385 lock:290 gate:203 scale:507 shield:323
engine car:120 core:108 chip:234 cable:248 radar:383 bug:276
light lotus:653 stars:907 lantern:510 crane:772 butterfly:795 heal:492 bloom:684 spark:980
space galaxy:211 world:193 stage:176 earth:130 infinity:237 cloud:255 rift:155 aura:302
fire sun:203 meteor:127 phoenix:342 flame:218 smoke:139 nova:159 sunburst:187
electric pixel:828 bolt:304 claw:525 speed:611 crack:579 shock:226 slash:914 tail:745
signal ring:402 record:334 flare:568 rays:458 storm:197
"""


def material(name, kind, f):
    b = Foley(name,.37)
    if kind == 'wire':
        # Digital synth data-chirp + crisp key ticks
        for i,ratio in enumerate((1.0, 1.5, 2.0, 1.25)):
            b.pulse(.005+i*.038, f*ratio, .036, .62-i*.08, drive=2.8, bend=f*.35)
        b.fm(.04, f*1.5, 3.0, 2.2, .09, .45, bend=180)
    elif kind == 'glass':
        # Bright crystalline shatter & high harmonic bell
        b.glass(0, f*1.25, .88)
        b.glass(.055, f*1.85, .48)
        b.grains(.010, .14, 3400, 22, .45)
    elif kind == 'paper':
        # Snappy crisp paper whip + rapid flutter
        b.sweep(0, .11, f*1.1, f*3.2, 1.05, .36, .22, 9)
        b.sweep(.055, .14, f*2.2, f*.75, .78, .28, .18, 12)
        b.grains(.004, .12, 3200, 38, .72)
        b.wood(.018 if name not in ('book','fan','scroll') else .078, 320, .62)
    elif kind == 'wood':
        # Dry percussive knock / mechanical click-clack
        b.wood(.002, f*1.15, 1.1)
        b.wood(.038, f*1.48, .72)
        b.thud(.005, 145, .58)
        if name in ('gear','abacus','key','cursor'):
            b.wood(.085, f*.92, .62)
            b.wood(.130, f*1.72, .45)
    elif kind == 'cloth':
        # Soft whip snap + airy whoosh
        b.sweep(.001, .17, f*1.8, f*.42, 1.05, .52, .22, 8)
        b.grains(.012, .11, 1450, 28, .72)
        b.thud(.045, 170, .52)
        if name in ('film','reel'):
            for j in range(5):
                b.wood(.006+j*.032, 390+j*34, .75-j*.08)
    elif kind == 'water':
        # Liquid splash + rising bubble pops
        b.sweep(0, .24, 240, f*3.0, .92, .42, .20, 6)
        b.grains(.010, .24, f*1.65, 42, .52, True)
        b.mode(.028, f*.85, .075, .58, bend=f*1.4)
        b.thud(.004, 112, .62)
    elif kind == 'swim':
        # Deep resonant roar / wind vortex
        b.pulse(.004, f*.85, .16, .78, drive=3.2, bend=-f*.42)
        b.sweep(0, .27, f*3.4, f*.72, .95, .28, .24, 14)
        b.fm(.015, f*1.2, 1.41, 2.4, .14, .55, bend=f*.9)
        if name == 'whale':
            b.grains(.040, .20, 980, 24, .38, True)
    elif kind == 'ring':
        # Pure musical chord / resonant vocal chime
        b.chord(.004, (f, f*1.25, f*1.5), .12, .75, .018)
        b.mode(.005, f*2.0, .095, .36, 12, .006)
    elif kind == 'metal':
        # Sharp metallic anvil clang + bright ring
        b.fm(0, f*1.35, 2.41, 4.6, .14, .95, bend=-35)
        b.fm(.018, f*2.15, 3.17, 3.2, .10, .62)
        b.wood(0, f*.95, .55)
    elif kind == 'engine':
        # Gritty mechanical rev + rhythmic sawtooth hum
        b.pulse(.003, f*.95, .17, .92, drive=4.8, bend=f*1.9)
        b.pulse(.075, f*1.45, .12, .68, drive=4.2, bend=-f*.5)
        b.sweep(.004, .22, 140, f*2.6, .62, .25, .45, 16)
    elif kind == 'light':
        # Sparkling major-7th fairy chime shimmer
        b.chord(.003, (f, f*1.25, f*1.5, f*1.875), .11, .72, .024)
        b.grains(.015, .19, f*3.0, 24, .36)
    elif kind == 'space':
        # Deep sci-fi warp shimmer & cosmic FM sweep
        b.fm(.004, f*1.1, 1.5, 3.8, .18, .82, bend=f*1.8)
        b.fm(.045, f*1.65, 2.5, 2.6, .15, .58, bend=-f*1.1)
        b.sweep(.004, .26, f*.65, f*3.6, .65, .18, .35, 9)
    elif kind == 'fire':
        # Heavy explosive sub-boom + roaring flame crackle
        b.thud(.002, max(72, f*.62), 1.35)
        b.sweep(.003, .30, 1250, 130, 1.05, .62, .07, 7)
        b.grains(.006, .24, 2100, 52, .72)
    elif kind == 'electric':
        # High-voltage laser zap + sharp plasma crackle
        for t, r in ((0, 1.15), (.034, 1.75), (.082, .85)):
            b.pulse(t, f*r, .055, .86, drive=5.2, bend=-f*r*.68)
            b.grains(t, .052, f*3.2, 16, .65)
        b.slash(.005, f*4.0, f*.6, .11, .75)
    elif kind == 'signal':
        # Crisp radar ping + sci-fi telemetry sweep
        b.fm(.002, f*1.5, 2.0, 2.5, .10, .82, bend=f*1.4)
        b.fm(.068, f*2.2, 2.0, 1.8, .09, .62, bend=-f*.8)
        b.sweep(.004, .18, 320, f*3.5, .62, .16, .42, 11)
    else:
        raise ValueError(kind)
    return b


# start and end of the moving noise band, rise fraction, distinct impulse pattern.
# Timings are normalised so an ultimate's longer movement can stretch in the player.
GESTURES = """
forge 230 820 .67 click 0.01,.065,.106,.135
bloom 490 2420 .62 petal .04,.117,.178,.226
surge 245 930 .49 wash 0,.073,.142
fuse 1600 160 .81 pull .013,.078,.114
roll 380 1130 .43 page 0,.049,.09,.131,.162
step 290 830 .7 click .008,.067,.126,.185
split 715 1560 .28 cut .012,.132
scan 2010 247 .49 beam .06
link 570 1800 .58 click 0,.09,.14,.175
rise 156 1380 .76 pull .03
orbit 362 1310 .28 wash .01,.131
beam 480 138 .17 beam .006,.068
stamp 820 112 .84 fall .112
spiral 318 1710 .67 wash .012,.092,.149
model 175 1200 .64 dragon .008,.055,.09
rush 325 1670 .74 cut .069
prism 930 2280 .45 petal .007,.035,.079
veil 235 725 .35 hum .026
swarm 1520 617 .6 petal .01,.057,.064,.121,.173
seal 1600 290 .63 click .013,.034,.173
clone 843 409 .51 page .03,.152
fall 1474 164 .73 fall .004,.063,.112
pull 119 1940 .86 pull .046,.104
warp 1340 230 .42 hum .022,.16
rake 1920 430 .45 cut .008,.087,.166
tether 338 1030 .8 metal 0,.032,.056,.075,.11,.139
cross 1190 493 .37 cut .034,.096
project 172 486 .71 ratchet .02,.068,.104,.13,.155
arc 308 940 .35 fall .029
dance 645 1204 .46 petal .01,.082,.162
twin 270 1700 .32 hum .026,.11
cinema 740 265 .41 shutter 0,.034,.066,.096,.123,.148
rain 1870 319 .5 fall 0,.032,.056,.089,.138
burst 346 2335 .25 petal .029,.037,.073,.103,.129,.134
script 530 1740 .59 fan 0,.021,.04,.056,.069
celestial 238 882 .52 binary .006,.096
slice 2150 310 .31 cut .02
flood 242 1140 .57 wave .022
library 752 1810 .38 bind .004,.059,.107,.155
broadcast 366 1610 .66 radio .01,.081,.136
opera 226 410 .59 hum .021,.093,.14
pulse 145 314 .44 beat .01,.084,.158
concert 224 720 .66 strings .011,.06,.096,.122
"""


def gesture(start, end, rise, pattern, times, name):
    b = Foley(name,.345)
    b.sweep(0,.24,start,end,.68,.28,rise)
    if pattern=='dragon':
        b.pulse(.032, 132, .19, .95, drive=4.2, bend=240)
        b.sweep(.045, .24, 720, 125, .95, .20, .35, 16)
    elif pattern=='ratchet':
        b.sweep(.030, .19, 160, 540, .85, .18, .62, 14)
        b.thud(.170, 120, 1.05)
    elif pattern=='shutter':
        b.wood(.160, 260, 1.25)
        b.wood(.195, 480, .82)
    elif pattern=='fan':
        b.sweep(.032, .22, 320, 2200, 1.15, .36, .60)
        b.grains(.090, .15, 1650, 32, .42, True)
    elif pattern=='bind':
        b.thud(.195, 128, 1.02)
        b.wood(.200, 340, .78)
    elif pattern=='wave':
        b.grains(.015, .24, 1200, 52, .45, True)
        b.sweep(.020, .27, 240, 1080, .92, .48, .52, 8)
    elif pattern=='radio':
        b.grains(.004, .22, 2600, 56, .62)
    for j,t in enumerate(times):
        f = 280+j*68
        if pattern in ('click','ratchet','shutter','fan','dragon'):
            b.wood(t, f, .92)
        elif pattern in ('bind','page'):
            b.sweep(t, .095, 2400, 680, .96, .42, .18, 4)
            b.grains(t, .055, 2200, 16, .72)
        elif pattern=='metal':
            b.fm(t, f*2.1, 2.41, 3.6, .085, .82)
        elif pattern in ('petal','wave'):
            b.chord(t, (f*2.2, f*2.75), .075, .52, .012)
            b.grains(t, .08, 1650, 10, .42, pattern=='wave')
        elif pattern=='cut':
            b.slash(t, 3100, 360, .11, 1.15)
        elif pattern=='fall':
            b.pulse(t, 420, .12, .85, drive=3.0, bend=-320)
            b.sweep(t, .15, 1750, 165, .88, .15, .58)
        elif pattern in ('hum','binary','strings'):
            h = (220, 330, 440, 554.37)[j % 4]
            b.fm(t, h, 2.0, 1.6, .095, .78, bend=-28)
        elif pattern=='beat':
            b.thud(t, 118, 1.18)
        elif pattern in ('radio','beam'):
            b.fm(t, 360+j*120, 2.0, 3.2, .085, .86, bend=520)
            b.sweep(t, .085, 2100, 410, .75, .12, .48, 13)
        elif pattern=='pull':
            b.fm(t, 180+j*55, 1.5, 2.4, .14, .82, bend=680)
            b.sweep(t, .16, 220, 1950, .86, .14, .82)
        elif pattern=='wash':
            b.sweep(t, .15, 1850, 340, .84, .42, .48, 5)
            b.mode(t, f*1.2, .065, .42, bend=-f*.3)
        else:
            raise ValueError(pattern)
    return b


def build():
    OUT.mkdir(exist_ok=True,parents=True)
    materials = {}
    for line in MATERIALS.strip().splitlines():
        kind,*entries = line.split()
        for entry in entries:
            name, hz = entry.split(':')
            assert name not in materials
            materials[name] = kind,int(hz)
    assert set(materials) == set((ROOT/'art/vfx/sheets.txt').read_text().split())
    names = set()
    for line in GESTURES.strip().splitlines():
        name,start,end,rise,pattern,hits = line.split()
        assert name not in names
        names.add(name)
        gesture(int(start),int(end),float(rise),pattern,
                list(map(float,hits.split(','))),name).finish(OUT/f'move_{name}.wav')
    for name,(kind,hz) in materials.items():
        material(name,kind,hz).finish(OUT/f'body_{name}.wav')
    print(f"Rendered {len(materials)} textures and {len(names)} gestures")


if __name__=='__main__':
    build()
