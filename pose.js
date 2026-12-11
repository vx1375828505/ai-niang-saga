/* ==================== 姿势系统（状态 → 立绘） ==================== */
/* 每个角色 12 个姿势（128px），来自 crosspet 的姿势库。
   玩法侧只声明"现在是什么状态"，这里负责选图、别名归一化与超时回落。 */

const POSE_DIR = 'art/poses/';
const POSE_FALLBACK = 'idle';

/* 战斗状态 → 姿势名 */
const STATE_POSE = {
  idle:    'idle',
  charge:  'puffed',
  attack:  'redhot',
  hit:     'annoyed',
  dizzy:   'dizzy',
  ban:     'dizzy',
  win:     'proud',
  faint:   'tired',
  flee:    'bye',
  coax:    'coaxed',
  think:   'thinking',
  write:   'writing',
  search:  'searching',
};

/* 表情延续多久后自动回 idle（毫秒）；idle/charge 不超时 */
const POSE_HOLD = { attack: 700, hit: 600, win: 1600, faint: 999999, dizzy: 1200, ban: 900 };

/* 这些角色不用姿势库：走"单张立绘＋程序化动作"（豆包用官方形象，没有姿势素材） */
const NO_POSE = new Set(['doubao']);

/* 个别角色的尺寸修正：豆包用的是成人比例 3D 全身像，同样像素高度下比 Q 版看着大一圈 */
const CHAR_SCALE = { doubao: 0.84 };

const POSE_CACHE = {};
const POSE_NOW = { ally: 'idle', foe: 'idle' };   // 当前姿势
const POSE_UNTIL = { ally: 0, foe: 0 };

function poseKey(key) {
  key = String(key).replace(/_(v\d+|maid|noble)$/, '');   /* 版本造型（gpt_v3、claude_noble…）用本体的姿势库 */
  return (typeof artAlias === 'function') ? artAlias(key) : (key === 'qianwen' ? 'qwen' : key);
}

function posePath(key, state) {
  const p = STATE_POSE[state] || POSE_FALLBACK;
  return POSE_DIR + poseKey(key) + '/' + p + '.png';
}

function getPoseImage(key, state) {
  const path = posePath(key, state);
  let im = POSE_CACHE[path];
  if (!im) {
    im = new Image();
    im.onload = () => { if (window.render) window.render(); };
    im.src = path;
    POSE_CACHE[path] = im;
  }
  return im;
}

/* 设置某一方的姿势；不给 hold 就用表里的默认值 */
function setPose(side, state, hold) {
  const prev = POSE_NOW[side];
  POSE_NOW[side] = state;
  const ms = hold != null ? hold : (POSE_HOLD[state] || 0);
  POSE_UNTIL[side] = ms ? performance.now() + ms : 0;
  /* 姿势切换时叠加轻微挤压弹性，消除硬切僵硬感 */
  if (prev !== state && typeof ACT !== 'undefined' && ACT.posePop && typeof MOT !== 'undefined' && MOT[side]) {
    ACT.posePop(MOT[side]);
  }
}

/* 每帧调用：到点回 idle */
function tickPose() {
  const now = performance.now();
  ['ally', 'foe'].forEach(side => {
    if (POSE_UNTIL[side] && now > POSE_UNTIL[side]) {
      POSE_NOW[side] = 'idle';
      POSE_UNTIL[side] = 0;
    }
  });
}

/* 供 sprites.js 调用：拿当前该画的那张 */
function currentPoseImage(key, side) {
  if (NO_POSE.has(key)) return null;      /* 交给 sprites.js 用静态图＋drawStateFx */
  return getPoseImage(key, POSE_NOW[side]);
}