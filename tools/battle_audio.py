"""Offline mono Foley for SoundPool. No music samples or network/build dependencies.
Each cast combines its crest, movement, contact material and closing texture.
Run with python3 tools/battle_audio.py. The seed affects the noise, not the score.
"""

import random
import struct
import wave
from math import cos, exp, pi, sin, sqrt, tau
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

    def wood(self, at, hz, strength):
        self.sweep(at,.042,hz*4,hz*1.4,.45*strength,rise=.06)
        for mul, tail, level in [(1,.036,1),(1.52,.024,.44),(2.71,.017,.35),(4.21,.011,.22)]:
            self.mode(at,hz*mul,tail,level*strength,hz*.085)

    def glass(self, at, hz, strength):
        for mul, tail, level in [(1,.103,.75),(1.008,.081,.36),(2.36,.042,.29),(3.78,.024,.13)]:
            self.mode(at,hz*mul,tail,level*strength,6,.004)
        self.sweep(at,.046,2600,1500,.34*strength,rise=.09)

    def thud(self, at, hz, strength):
        self.mode(at,hz,.062,strength,hz*1.65,.003)
        self.mode(at,hz*1.93,.034,strength*.48,hz*.91)
        self.sweep(at,.111,620,118,.8*strength,rise=.065)

    def grains(self, at, span, hz, count, strength, wet=False):
        for _ in range(count):
            r = self.rng.random()
            f = hz*self.rng.uniform(.54,1.65)
            level = strength*self.rng.uniform(.3,1)*(1-.62*r)
            if wet:
                self.mode(at+r*span,f,.016,level,-.51*f,.001)
            else:
                self.sweep(at+r*span,self.rng.uniform(.007,.024),f,f*.71,level,.3,.12)

    def finish(self, path):
        # A short, diffuse room tail. No long delays that ring over the next turn.
        s = self.samples
        for delay, gain in [(421,.13),(751,-.1),(1051,.075),(1381,-.062)]:
            for i in range(delay,len(s)):
                s[i] += gain*s[i-delay]
        low = base = 0.
        for i, v in enumerate(s):
            base += .012*(v-base)
            low += .61*(v-base-low)
            s[i] = low*min(1,i/80,(len(s)-1-i)/1760)
        # Match the loudest 150 ms rather than boosting a short transient for its silence.
        window = int(RATE*.15)
        power = peak_power = 0.
        for i,v in enumerate(s):
            power += v*v
            if i>=window:
                power -= s[i-window]**2
            peak_power = max(peak_power,power)
        gain = min(.135/sqrt(peak_power/window),.61/max(map(abs,s)))
        with wave.open(str(path),'wb') as w:
            w.setparams((1,2,RATE,0,'NONE','NONE'))
            w.writeframes(struct.pack('<%dh'%len(s),*(round(v*gain*32767) for v in s)))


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
        b.sweep(.002,.22,300,1950,.63,.13,.42,3)
        for i,ratio in enumerate((.85,1.5,1.02)):
            b.wood(.021+i*.043,ratio*f,.68-i*.11)
        b.mode(.078,212,.08,.39,270)
    elif kind == 'glass':
        b.glass(0,f,.72)
        b.glass(.053,f*1.49,.27)
        b.grains(.014,.165,2370,18,.43)
        b.thud(.004,149,.38)
    elif kind == 'paper':
        b.sweep(0,.13,f*.42,f*2,.94,.45,.34,5)
        b.sweep(.062,.162,f*1.4,f*.5,.65,.29,.19,6)
        b.grains(.008,.142,2260,34,.63)
        b.wood(.09 if name in ('book','fan','scroll') else .022,226,.55)
    elif kind == 'wood':
        b.wood(.002,f,1)
        b.wood(.032,f*1.23,.55)
        b.thud(.006,129,.64)
        if name in ('gear','abacus','key','cursor'):
            b.wood(.094,f*.84,.45)
            b.wood(.139,f*1.53,.29)
    elif kind == 'cloth':
        b.sweep(.001,.165,f*1.55,f*.39,1,.7,.25,7)
        b.grains(.014,.108,1054,34,.84)
        b.thud(.048,157,.47)
        if name in ('film','reel'):
            for j in range(5):
                b.wood(.008+j*.033,312+j*22,.69-j*.089)
    elif kind == 'water':
        b.sweep(0,.26,184,f*2.55,.98,.51,.23,4)
        b.sweep(.041,.21,2000,900,.49,.42,.18)
        b.grains(.015,.25,f*1.3,38,.27,True)
        b.thud(.006,116,.74)
    elif kind == 'swim':
        b.sweep(0,.272,f*3,f*.68,.9,.36,.26,11)
        b.sweep(.027,.227,1370,235,.6,.53,.1,6)
        for mult in (1,1.015,1.94):
            b.mode(.003,f*mult,.115,.43,f*1.2,.034)
        if name=='whale':
            b.grains(.044,.205,869,21,.27,True)
    elif kind == 'ring':
        b.sweep(.002,.19,230,741,.44,.17,.28)
        for mult,level in [(1,.75),(1.01,.39),(2,.25),(3,.14)]:
            b.mode(.006,f*mult,.095,level,17,.012)
        b.thud(.008,133,.41)
    elif kind == 'metal':
        b.wood(0,f*.72,.63)
        b.glass(.016,f,.79)
        b.glass(.065,f*1.63,.39)
        b.sweep(.014,.13,2500,600,.52,.25,.18)
    elif kind == 'engine':
        b.sweep(.003,.245,105,f*2,.78,.34,.5,9)
        for ratio in (1,1.5,2,3):
            b.mode(.029,f*ratio,.069,.43,f*1.65,.008)
        b.wood(.111,312,.56)
    elif kind == 'light':
        b.sweep(.002,.228,660,2140,.69,.36,.35)
        b.grains(.016,.215,f*2.2,26,.42)
        for i,r in enumerate((1,1.52,1.98)):
            b.glass(.007+i*.041,f*r,.5/(i+1))
    elif kind == 'space':
        b.sweep(.002,.29,f*.61,f*3,.87,.19,.38)
        b.sweep(.046,.23,872,173,.67,.21,.21)
        for h in (1,1.015,1.5):
            b.mode(.019,f*h,.119,.47,-f*.55,.035)
    elif kind == 'fire':
        b.thud(.004,f*.74,1.12)
        b.sweep(.003,.31,910,164,1,.72,.09,5)
        b.grains(.005,.244,1408,49,.61)
    elif kind == 'electric':
        for t,r in ((0,1),(.028,1.5),(.081,.77)):
            b.sweep(t,.088,4*f*r,f*.57,.81,.29,.09,8)
            b.grains(t,.065,f*2.4,14,.75)
        b.thud(.015,155,.63)
    elif kind == 'signal':
        b.sweep(.001,.144,227,f*3,.88,.22,.51)
        b.sweep(.06,.19,f*2,203,.69,.48,.39)
        b.mode(.024,f,.082,.44,f)
        b.grains(.037,.132,1570,22,.56)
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
    b.sweep(0,.258,start,end,.82,.31,rise)
    b.sweep(.034,.213,start*.45,end*.63,.56,.47,rise)
    if pattern=='dragon':
        b.sweep(.055,.249,602,129,1.1,.22,.35,14)
        b.mode(.046,118,.101,.6,175,.019)
    elif pattern=='ratchet':
        b.sweep(.033,.197,122,430,1,.18,.62,12)
        b.thud(.174,123,.97)
    elif pattern=='shutter':
        b.wood(.169,194,1.24)
        b.wood(.201,368,.69)
    elif pattern=='fan':
        b.sweep(.039,.228,234,1670,1.15,.44,.64)
        b.grains(.107,.154,967,30,.26,True)
    elif pattern=='bind':
        b.thud(.207,132,.93)
        b.wood(.209,262,.66)
    elif pattern=='wave':
        b.grains(.018,.253,932,52,.29,True)
        b.sweep(.024,.287,200,718,.91,.6,.55,7)
    elif pattern=='radio':
        b.grains(.004,.229,2082,59,.66)
    for j,t in enumerate(times):
        f = 235+j*47
        if pattern in ('click','ratchet','shutter','fan','dragon'):
            b.wood(t,f,.8)
        elif pattern in ('bind','page'):
            b.sweep(t,.11,1900,563,.98,.51,.2,3)
            b.grains(t,.059,1410,15,.68)
        elif pattern=='metal':
            b.glass(t,f*1.75,.62)
        elif pattern in ('petal','wave'):
            b.grains(t,.088,1152,10,.47,pattern=='wave')
        elif pattern=='cut':
            b.sweep(t,.103,2570,327,1.35,.24,.19)
            b.sweep(t,.087,747,184,.81,.27,.22)
        elif pattern=='fall':
            b.sweep(t,.169,1437,184,1,.15,.61)
        elif pattern in ('hum','binary','strings'):
            h = (196,294,392,493.88)[j]
            b.mode(t,h,.081,.69,-48,.018)
            b.mode(t,h*2.01,.067,.33,-21,.01)
        elif pattern=='beat':
            b.thud(t,127,.95)
        elif pattern in ('radio','beam'):
            b.mode(t,231+j*81,.058,.56,431,.008)
            b.sweep(t,.092,1500,372,.9,.1,.55,11)
        elif pattern=='pull':
            b.sweep(t,.167,211,1477,1,.12,.88)
        elif pattern=='wash':
            b.sweep(t,.156,1432,327,.84,.49,.53,3)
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
