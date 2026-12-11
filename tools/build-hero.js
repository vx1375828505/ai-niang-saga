#!/usr/bin/env node
/* 主角模型：Kenney「Animated Characters Protagonists」(CC0) 的 character-medium
   + 自改贴图 hero-skin.png（skater-masculine 改成深色上衣）+ 各动作 GLB，合成一个 art/3d/src/hero/hero.glb
   动作改名成游戏里用的：idle / walk / sprint / die / jump
   用法（只在换模型时跑一次）：
     npm i --no-save @gltf-transform/core @gltf-transform/functions
     node tools/build-hero.js && node tools/pack3d.js                                  */
'use strict';
const path = require('path'), fs = require('fs');
const { NodeIO } = require('@gltf-transform/core');
const { mergeDocuments, prune, dedup, unpartition } = require('@gltf-transform/functions');
const DIR = path.join(__dirname, '..', 'art/3d/src/hero');
const ANIMS = { idle: 'idle', walk: 'walk', run: 'sprint', death: 'die', jump: 'jump' };

(async () => {
  const io = new NodeIO();
  const doc = await io.read(path.join(DIR, 'character-medium.glb'));
  const root = doc.getRoot();
  const byName = {}; root.listNodes().forEach(n => byName[n.getName()] = n);
  for (const [file, name] of Object.entries(ANIMS)) {
    const src = await io.read(path.join(DIR, 'anim-' + file + '.glb'));
    const before = new Set(root.listAnimations());
    mergeDocuments(doc, src);
    /* 新并进来的动画：把通道目标换成主模型里同名的骨骼，只留真正的动作（去掉 "0.Targeting Pose"） */
    root.listAnimations().filter(a => !before.has(a)).forEach(a => {
      if (/Targeting/i.test(a.getName())) { a.dispose(); return; }
      a.setName(name);
      a.listChannels().forEach(c => { const t = c.getTargetNode(); if (t && byName[t.getName()]) c.setTargetNode(byName[t.getName()]); });
    });
    /* 动作文件自带的场景、模型丢掉 */
    root.listScenes().slice(1).forEach(s => s.dispose());
  }
  const tex = doc.createTexture('hero-skin').setImage(fs.readFileSync(path.join(DIR, 'hero-skin.png'))).setMimeType('image/png');
  root.listMaterials().forEach(m => { if (root.listScenes()[0] && m.getName() === 'skin') m.setBaseColorTexture(tex).setRoughnessFactor(.8).setMetallicFactor(0); });
  /* 不在主场景树里的节点（动作文件带来的骨架和模型）全部删掉 */
  const keep = new Set(); root.listScenes()[0].traverse(n => keep.add(n));
  root.listNodes().filter(n => !keep.has(n)).forEach(n => n.dispose());
  root.listSkins().filter(s => !s.listJoints().length || !keep.has(s.listJoints()[0])).forEach(s => s.dispose());
  await doc.transform(prune(), dedup(), unpartition());
  const out = path.join(DIR, 'hero.glb'); await io.write(out, doc);
  console.log(out, (fs.statSync(out).size / 1024).toFixed(0) + ' KB', root.listAnimations().map(a => a.getName()));
})();
