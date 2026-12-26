# AI 导演模拟器专项验收

GitHub Actions workflow：`.github/workflows/director-emulator.yml`
（API 33 / 35 矩阵，只读权限，debug 包，无签名密钥，不发版不合并）。

## 组成

- `director_emulator.py`：ADB 驱动。复用 grok PR #92 的
  `tools/director_acceptance/emulator_flow.py`（设备检测、假存档），
  走真实 UI：默认关 → 设置 → 导演页 → 密码对话框输入假密钥
  （Keystore）→ 启用 → 运行一次 → 问导演 → 重定向陷阱 → 断网 →
  坏模型 → 切磋真实战斗 → 主线带路剧情尝试 → 拉双日志/截图/logcat，
  合法敌方加血要在擂台战日志里看到提高后的体力；削弱、改玩家数据和
  已发生剧情的提案必须被拒，且存档不变。未来剧情节点要真正出现，
  缺资源的节点跳过并写错误日志。玩家提问不能改参数。产出 `matrix.json` + `matrix.md`。启动链先关 Android 全屏教程弹窗
  （Viewing full screen / Got it，grok seq763 诊断）和系统无响应弹窗，
  再点跳过与首屏继续；只有地图真正出现才记启动通过。点击按游戏画面
  范围换算，不按整屏尺寸。黑屏过渡帧自动重截（纯标准库 PNG 采样判定）。
- `mock_director_api.py`：包装 grok PR #92 的 `mock_api.py`，扩展
  导演编排器合法 ChangeSet、对话回复、302 重定向陷阱监听、
  `offline` / `bad-model` 故障模式与 `/__stats` 计数（只记次数与
  布尔值，永不记录密钥）。

假 API 经 `adb reverse` 以 `http://127.0.0.1:8765/v1` 暴露给应用：
回环地址，无需明文同意，不用真实密钥、不花钱。

## 判定口径

- 市场源仍是生产官方 HTTPS 白名单，Web 守卫正确拒绝本机替代源。
  CI 出网能到达时验证「市场门打开 → 模型提案 → 引擎应用」；
  到达不了时验证「市场门关闭 → 暂停 → 沿用预设」，应用路径记
  `BLOCKED`，不伪造通过。
- 战斗走地图切磋 dock 真实开打（战斗→首技能多回合），以 RunLog
  的 BATTLE_STARTED/ACTION/ENDED 为 PASS 证据。剧情先点主线带路，
  等角色走到擂台主再推进对话和擂台战；只有 RunLog 出现
  STORY_PROGRESS 才记通过。走路途中不点地图，避免把带路点断。
  未产生证据记 `BLOCKED`，不伪造通过。
- 退出码：全 PASS 为 0，有 FAIL 为 1，有 BLOCKED（无 FAIL）为 2。
  BLOCKED 不算通过，workflow 会因此变红，属预期诚实信号。
- 假密钥会从所有文本 artifact 中脱敏并断言不存在；密码对话框
  截图为掩码显示。

## 本地复现（需已连接模拟器）

```bash
python3 tools/director_acceptance_ci/director_emulator.py \
  --apk dist/director-emulator.apk \
  --out director-acceptance-out/local \
  --api-level 35 \
  --grok-tools /path/to/pr92/tools/director_acceptance
```
