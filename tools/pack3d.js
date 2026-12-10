#!/usr/bin/env node
/* 把 art/3d/src 里用到的 Kenney 3D 模型打包成一个 JS 文件（art/3d/models.js）
   原因：游戏要能直接双击 index.html（file://）打开，浏览器不让 file:// 用 fetch 读模型，
   所以把模型转成 base64 塞进 <script>。贴图也直接嵌进 GLB（data URI）。
   用法：node tools/pack3d.js            素材许可见 CREDITS.md（全部 Kenney CC0）           */
'use strict';
const fs = require('fs'), path = require('path');
const ROOT = path.join(__dirname, '..'), SRC = path.join(ROOT, 'art/3d/src');

const FURN = ['floorFull', 'wall', 'wallWindow', 'wallDoorway', 'doorwayOpen', 'bedSingle', 'desk', 'chairDesk', 'computerScreen',
  'computerKeyboard', 'computerMouse', 'bookcaseOpen', 'books', 'lampSquareTable', 'lampRoundFloor', 'rugRound', 'rugRectangle',
  'pottedPlant', 'plantSmall1', 'plantSmall2', 'cardboardBoxOpen', 'cardboardBoxClosed', 'trashcan', 'pillow', 'sideTableDrawers', 'speakerSmall',
  'loungeChair', 'coatRackStanding', 'radio', 'laptop', 'bear', 'paneling'];
const CITY = ['a', 'b', 'c', 'd', 'e', 'f', 'g', 'h', 'i'].map(c => 'building-' + c)
  .concat(['a', 'b', 'c', 'd', 'e'].map(c => 'building-skyscraper-' + c), ['detail-awning', 'detail-awning-wide', 'detail-parasol-a', 'detail-parasol-b']);
/* 主角：tools/build-hero.js 合成的 hero.glb（Kenney Animated Characters Protagonists，CC0） */
const CHARS = ['hero'];

/* GLB：把外链贴图换成 data URI，重新拼一个 GLB */
function embedGlb(file, texDir) {
  const b = fs.readFileSync(file);
  const jl = b.readUInt32LE(12); const json = JSON.parse(b.slice(20, 20 + jl).toString());
  const rest = b.slice(20 + jl);   /* BIN chunk（含 chunk 头） */
  (json.images || []).forEach(im => {
    if (im.uri && !im.uri.startsWith('data:')) im.uri = 'data:image/png;base64,' + fs.readFileSync(path.join(texDir, path.basename(im.uri))).toString('base64');
  });
  let js = Buffer.from(JSON.stringify(json)); const pad = (4 - js.length % 4) % 4; js = Buffer.concat([js, Buffer.alloc(pad, 0x20)]);
  const head = Buffer.alloc(20); head.writeUInt32LE(0x46546C67, 0); head.writeUInt32LE(2, 4); head.writeUInt32LE(20 + js.length + rest.length, 8);
  head.writeUInt32LE(js.length, 12); head.writeUInt32LE(0x4E4F534A, 16);
  return Buffer.concat([head, js, rest]).toString('base64');
}

/* 分两个文件：房间（家具 + 人物）和城市（楼），各自 Object.assign 进 window.M3D */
function write(name, obj) {
  const txt = '/* 自动生成：node tools/pack3d.js。Kenney Furniture Kit / City Kit Commercial / Animated Characters Protagonists，CC0 */\n' +
    'window.M3D=window.M3D||{furn:{},glb:{}};Object.assign(M3D.furn,' + JSON.stringify(obj.furn) + ');Object.assign(M3D.glb,' + JSON.stringify(obj.glb) + ');\n';
  fs.writeFileSync(path.join(ROOT, 'art/3d', name), txt);
  console.log('art/3d/' + name, (txt.length / 1024 / 1024).toFixed(2), 'MB');
}
const room = { furn: {}, glb: {} }, city = { furn: {}, glb: {} };
FURN.forEach(n => room.furn[n] = { obj: fs.readFileSync(path.join(SRC, 'furniture', n + '.obj'), 'utf8').replace(/^#.*\n/gm, ''), mtl: fs.readFileSync(path.join(SRC, 'furniture', n + '.mtl'), 'utf8').replace(/^#.*\n/gm, '') });
CHARS.forEach(n => room.glb[n] = embedGlb(path.join(SRC, n, n + '.glb'), path.join(SRC, n)));
CITY.forEach(n => city.glb[n] = embedGlb(path.join(SRC, 'city', n + '.glb'), path.join(SRC, 'city')));
write('models-room.js', room); write('models-city.js', city);
