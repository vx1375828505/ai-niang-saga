/* ============================================================
   出击编队（参考视频里的「出击编队」：左边全部伙伴头像，右边三张大立绘）
   - 从房间的电脑、地图顶栏的「编队」进
   - 点左边头像 = 看详情；点「设为 领队」= 换到第一位（战斗时第一个上场）
   ============================================================ */
'use strict';
const PARTY = (() => {
  const $ = id => document.getElementById(id);
  let sel = 0, el = null;
  const TYPE_C = { 长文: '#ff9a3d', 代码: '#4aa8ff', 流量: '#ff5fa2', 多模态: '#b07bff', 搜索: '#3ddc97' };
  function art(key) { return HD.artSrc(key); }
  function render() {
    const P = (typeof FLAGS !== 'undefined' && !FLAGS.starter) ? [] : S.party; if (!P.length) { el.innerHTML = `<div class="pApp"><div class="pHead"><b>出击编队</b><small>SORTIE</small></div><div class="pEmpty">还 没有 伙伴。<br>先 去 协会 报到 吧。</div><button class="uiBtn ghost pBack">返回</button></div>`; el.querySelector('.pBack').onclick = close; return; }
    sel = Math.min(sel, P.length - 1); const m = P[sel];
    const front = P.slice(0, 3);
    el.innerHTML = `<div class="pApp">
      <div class="pHead"><b>出击编队</b><small>SORTIE · ${P.length}/6</small><button class="pX">×</button></div>
      <div class="pStage">${front.map((f, i) => { const a = art(f.art); return `<div class="pCard ${i === 0 ? 'lead' : ''}" data-i="${i}" style="--c:${TYPE_C[f.type] || '#8fb0ff'}"><img class="${a.px ? 'px' : ''}" src="${a.src}"><div class="pTag"><i>${i === 0 ? '领队' : '0' + (i + 1)}</i><b>${f.name}</b><small>Lv${f.lv} · ${f.type}</small></div></div>`; }).join('')}</div>
      <div class="pList">${P.map((f, i) => { const a = art(f.art); return `<div class="pAv ${i === sel ? 'on' : ''}" data-i="${i}" style="--c:${TYPE_C[f.type] || '#8fb0ff'}"><img class="${a.px ? 'px' : ''}" src="${a.src}"><span>${i < 3 ? (i ? '0' + (i + 1) : '领') : ''}</span></div>`; }).join('')}${'<div class="pAv empty"></div>'.repeat(6 - P.length)}</div>
      <div class="pInfo">
        <div class="pName"><b>${m.name}</b><span style="background:${TYPE_C[m.type]}">${m.type}</span><small>Lv${m.lv}</small></div>
        <div class="pBars"><div><small>体力</small><i><em style="width:${Math.round(m.hp / m.hpMax * 100)}%"></em></i><b>${m.hp}/${m.hpMax}</b></div>
          <div class="pStat"><span>攻击 <b>${m.atk}</b></span><span>防御 <b>${m.df}</b></span><span>速度 <b>${m.spd}</b></span></div></div>
        ${verBox(m)}
        <div class="pSkills">${m.skills.map(s => `<div><b>${s.n || s.name}</b><small>${s.pw ? '威力 ' + s.pw : '辅助'} · ${skCost(m, s)}</small></div>`).join('')}</div>
      </div>
      <div class="pFoot"><button class="uiBtn ghost pBack">返回</button><button class="uiBtn gold pLead" ${sel === 0 ? 'disabled' : ''}>设为 领队</button></div>
    </div>`;
    el.querySelectorAll('.pAv[data-i],.pCard').forEach(d => d.onclick = () => { sel = +d.dataset.i; render(); });
    el.querySelector('.pLead').onclick = () => { if (!sel) return; const [x] = S.party.splice(sel, 1); S.party.unshift(x); S.ai = 0; sel = 0; if (typeof W !== 'undefined') W.saveParty(); render(); };
    el.querySelectorAll('.pVer button[data-d]').forEach(b => b.onclick = () => setVer(m, +b.dataset.d));
    el.querySelector('.pBack').onclick = close; el.querySelector('.pX').onclick = close; fit();
  }
  /* 版本：花 累计消费 解锁（不扣钱），可以 随时 切回 旧版本 */
  const E = () => typeof ECON !== 'undefined' && window.STORY ? ECON : null;
  function skCost(m, s) { const e = E(); if (e && m.verE) { const c = e.cost(m, s); return `${e.usdTxt(c.usd)} · ${e.tokTxt(c.tok)} token`; } return s.cost ? '$' + s.cost : '免费'; }
  function verBox(m) {
    const e = E(); const l = e && e.line(m.key); if (!l) return '';
    const i = m.verI || 0, v = l[i], nx = l[i + 1], sp = e.spend(), need = nx ? e.unlockAt(nx) : 0;
    const nTxt = !nx ? '已是 最新 版本' : sp >= need ? `下一版：${nx.v}` : `下一版 ${nx.v} 需 累计消费 ${e.usdTxt(need)}（现 ${e.usdTxt(sp)}）`;
    return `<div class="pVer"><div class="pVerN"><small>当前 版本 ${i + 1}/${l.length} · ${v.d}</small><b>${v.v}</b><small>API $${v.i} / $${v.o} 每百万 token（入 / 出）</small></div>
      <div class="pVerB"><button class="uiBtn ghost" data-d="-1" ${i ? '' : 'disabled'}>◀ 旧版</button><button class="uiBtn gold" data-d="1" ${nx && sp >= need ? '' : 'disabled'}>升级 ▶</button></div><small class="pVerT">${nTxt}</small></div>`;
  }
  function setVer(m, d) {
    const e = E(); const l = e && e.line(m.key); if (!l) return;
    const i = Math.max(0, Math.min(l.length - 1, (m.verI || 0) + d)); if (d > 0 && e.spend() < e.unlockAt(l[i])) return;
    e.setVer(m.key, i); const r = m.hp / m.hpMax; const n = e.dress(mkMon(m.key, m.lv)); n.hp = Math.max(1, Math.round(n.hpMax * r));
    S.party[sel] = n; if (typeof W !== 'undefined') W.saveParty(); render();
    if (d > 0 && n.art !== m.art) evolve(m, n);
  }
  /* 造型 变了 的 升级：全屏 变身 演出（旧 造型 发白 → 光柱 → 新 造型 落地） */
  function evolve(a, b) {
    const ov = document.createElement('div'); ov.className = 'pEvo';
    ov.innerHTML = `<div class="beam"></div><div class="ring"></div><img class="a" src="${art(a.art).src}"><img class="b" src="${art(b.art).src}">` +
      `<div class="sp">${'<i></i>'.repeat(18)}</div><div class="t"><small>${a.verName} →</small><b>${b.verName}</b><em>变 身 ！</em></div><div class="tip">点 一下 继续</div>`;
    ov.querySelectorAll('.sp i').forEach((x, k) => { x.style.left = (8 + Math.random() * 84) + '%'; x.style.animationDelay = (1.1 + Math.random() * .9).toFixed(2) + 's'; });
    (el.querySelector('.pApp') || el).appendChild(ov);
    const end = () => { ov.classList.add('out'); setTimeout(() => ov.remove(), 300); };
    setTimeout(() => ov.onclick = end, 1500); setTimeout(end, 4200);
  }
  let done = null;
  function fit() { const a = el && el.querySelector('.pApp'); if (a) a.style.transform = `scale(${Math.min(innerWidth / 390, innerHeight / 844)})`; }
  function open() {
    el = $('partyScene'); el.style.display = ''; sel = 0; render(); fit(); addEventListener('resize', fit);
    return new Promise(r => done = r);
  }
  function close() { el.classList.add('out'); setTimeout(() => { el.style.display = 'none'; el.classList.remove('out'); removeEventListener('resize', fit); done && done(); done = null; }, 250); }
  return { open };
})();
