"""Render original layered trainer sprites. Run with Python 3 and Inkscape from repo root."""
from pathlib import Path
import subprocess

out = Path('art/trainer')
out.mkdir(exist_ok=True)
ink = '#272441'


def path(d, fill, width=0):
    return f'<path d="{d}" fill="{fill}" stroke="{ink}" stroke-width="{width}" stroke-linejoin="round"/>'


def oval(x, y, rx, ry, fill):
    return f'<ellipse cx="{x}" cy="{y}" rx="{rx}" ry="{ry}" fill="{fill}"/>'


def pair(s):
    return s + '<g transform="translate(120 0) scale(-1 1)">' + s + '</g>'


def save(name, color, sprite):
    def tint(v):
        return '#' + ''.join(f'{round(c*(1-abs(v))+max(v,0)*255):02x}' for c in bytes.fromhex(color))
    stops = ''.join(f'<stop offset="{i}" stop-color="{tint(v)}"/>' for i,v in
                    [(0,.12),(.28,.38),(.36,.08),(.65,0),(1,-.48)])
    svg = f'''<svg xmlns="http://www.w3.org/2000/svg" width="360" height="480" viewBox="0 0 120 160">
    <defs><linearGradient id="paint" x2="0" y2="1">{stops}</linearGradient></defs>
    {sprite}</svg>'''
    subprocess.run(['inkscape','--pipe','-o',str(out/(name+'.png'))],input=svg.encode(),check=True)


paint = 'url(#paint)'
white = '#fff9ef'
mint = '#64ffe5'
gold = '#ffd27c'
for back in range(2):
    boots = pair(path('M41 121L58 121L56 152Q51 159 35 155Q32 149 40 144Z', '#363753', 2)
                 + path('M39 142L56 143V146L38 145Z', mint)
                 + path('M35 152Q42 155 56 152V155Q45 158 35 155Z', white))
    sleeves = pair(oval(34,122,6,7,'#ffc7a5') +
                   path('M45 94Q30 95 26 119L40 124L49 109Z',paint,2) +
                   path('M27 114L42 119L40 123L26 119Z',white,1))
    coat = path('M43 91H77L84 129Q60 138 36 129Z',paint,2)
    coat += pair(path('M39 122L49 125L47 128L38 125Z', gold))
    if back:
        coat += path('M36 94Q60 83 84 94Q80 114 60 114Q40 114 36 94Z', white,2)
        coat += path('M60 99L66 105L60 111L54 105Z',mint,1.5)
    else:
        coat += path('M48 96L72 96L60 111Z',ink) + path('M59 109H61V132H59Z',white)
        coat += pair(path('M35 91L57 98L51 110L34 98Z',white,1.5))
        coat += path('M60 98L66 104L60 112L54 104Z', gold,1.5)
    for i,c in enumerate('35313f d0413a 3a6fd0 3f9a4a 7a4ad0 e07a2a'.split()):
        save(f'coat_{back}_{i}',c,boots+sleeves+coat)

    for long in range(2):
        hair = path('M18 66C6 42 21 10 55 12Q49 4 40 7Q55 -1 64 12C103 11 112 47 102 68L106 78L98 75Q96 92 80 94H40Q24 92 22 75L14 78Z',paint,2.2)
        locks = pair(path('M22 55Q23 104 10 115Q22 119 32 104L28 118Q41 111 38 76Z',paint,2))
        if long:
            hair = locks + hair
        if not back:
            hair += path('M24 52Q17 93 60 97Q103 93 96 52Z','#ffe0c9',2)
            eye = oval(43,70,8,10,white)+oval(44,69,6.7,9,ink)+oval(44,74,5,3,'#4099af')
            eye += path('M32 60Q36 64 39 62Q49 58 52 67Q44 62 38 67Z',ink)
            eye += oval(42,65,2.6,2.6,'white')+oval(47,73,1.4,1.4,white)+oval(34,80,5,2,'#ffab9e')
            hair += pair(eye)+path('M55 83Q60 87 65 83Q60 92 55 83','#ae5860')
            hair += path('M21 52Q24 29 52 27Q96 21 100 57L92 79L87 55L90 60Q76 57 67 43L70 58L58 51L49 60L51 46Q44 56 32 60L28 78Z',paint,1.6)
        else:
            hair += path('M25 61Q31 85 48 87L43 79Q60 96 75 83L71 89Q92 83 96 60Q99 98 60 98Q24 98 25 61',paint)
        hair += pair(path('M18 52Q13 59 19 72L26 72L26 51Z',ink,2)+oval(21,61,3,8,mint))
        hair += path('M29 37Q35 26 50 25L44 31L46 32Z',white)
        hair += path('M86 32L89 39L96 42L89 45L86 52L83 45L76 42L83 39Z',gold,1.4)
        for i,c in enumerate('2a2433 6b4226 e8c050 3d6fd1 e58fb5 e4e4ee'.split()):
            save(f'head_{back}_{long}_{i}',c,hair)
