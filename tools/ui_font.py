"""Build the Android HUD subset with fonttools and the Noto Sans CJK Bold collection."""
import sys
from pathlib import Path
from fontTools import subset
from fontTools.ttLib import TTFont

font = TTFont(sys.argv[1], fontNumber=2)
assert 'CJK SC' in font['name'].getDebugName(1)
sources = list(Path('content').glob('*.json')) + list(Path('content/lang').glob('*.json'))
sources += list(Path('core/src/main').rglob('*.kt'))
chars = set(''.join(p.read_text() for p in sources)) | set(map(chr, range(32, 127)))
chars = {ord(c) for c in chars if c.isprintable()}
print('Missing:', ''.join(map(chr, sorted(chars - font.getBestCmap().keys()))))
opts = subset.Options()
opts.hinting = False
opts.layout_features = []
builder = subset.Subsetter(options=opts)
builder.populate(unicodes=chars)
builder.subset(font)
font.save('art/fonts/Hud.otf')
