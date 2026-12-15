/* ============================================================
   场景卡（参考视频里「刻度维修」「旧胶片剪辑台」那种页面）
   左上：小字地点 + 大标题 + 一句说明；左边一列细线按钮；背景是镜头推近后的 3D 画面
   ============================================================ */
'use strict';
const SCN = (() => {
  const $ = id => document.getElementById(id);
  function card({ kicker, title, desc, quest, options }) {
    const el = $('wScene'); el.innerHTML = `<div class="sBars"></div><div class="sBox">
      <div class="sKick">${kicker || ''}</div><div class="sTitle">${title}</div><div class="sDesc">${desc || ''}</div>
      ${quest ? `<div class="sQuest"><b>主线</b>${quest}</div>` : ''}
      <div class="sOpts">${options.map((o, i) => `<button class="uiBtn ${i ? 'ghost' : 'gold'}" data-i="${i}">${o}</button>`).join('')}</div></div>`;
    el.className = 'show';
    return new Promise(res => el.querySelectorAll('.sOpts button').forEach(b => b.onclick = e => { e.stopPropagation(); el.className = 'out'; setTimeout(() => { el.className = ''; el.innerHTML = ''; }, 350); res(+b.dataset.i); }));
  }
  return { card };
})();
