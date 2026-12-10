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
        <div class="pSkills">${m.skills.map(s => `<div><b>${s.n || s.name}</b><small>${s.pw ? '威力 ' + s.pw : '辅助'} · ${s.cost ? '$' + s.cost : '免费'}</small></div>`).join('')}</div>
      </div>
      <div class="pFoot"><button class="uiBtn ghost pBack">返回</button><button class="uiBtn gold pLead" ${sel === 0 ? 'disabled' : ''}>设为 领队</button></div>
    </div>`;
    el.querySelectorAll('.pAv[data-i],.pCard').forEach(d => d.onclick = () => { sel = +d.dataset.i; render(); });
    el.querySelector('.pLead').onclick = () => { if (!sel) return; const [x] = S.party.splice(sel, 1); S.party.unshift(x); S.ai = 0; sel = 0; if (typeof W !== 'undefined') W.saveParty(); render(); };
    el.querySelector('.pBack').onclick = close; el.querySelector('.pX').onclick = close; fit();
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
