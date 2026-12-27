# AI 导演版本独立验收

独立验收工具，只检查已固定的 APK 与源码，不改导演实现、签名、存档格式、工作流或发版。

## 固定对象

| 对象 | 值 |
|---|---|
| 主线基线 | `main` `#88` `984836431e62ce2ae7199c4e426f01c10cbaea6b` |
| 导演候选 | Draft PR `#91` `07ef7914be202b3f0ba900817d812138a4129f35` |
| 已发布旧包 | GitHub Release `v1.6.1` / `versionCode 23` |
| 固定发布签名 SHA-256 | `3a7c98625d784762c95c38ce9bee3af7588d3814d3286cb5254665464ede8649` |
| 包名 | `com.aitrainer.game` |

缺实现记 `FAIL`，环境跑不了记 `BLOCKED`，真机未测记 `NOT_RUN`。三者都不记通过。

## 复现

```bash
export ANDROID_HOME="$HOME/android-sdk"
export PATH="$ANDROID_HOME/build-tools/35.0.0:$ANDROID_HOME/platform-tools:$PATH"
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64

python3 tools/director_acceptance/run_acceptance.py \
  --legacy-apk /path/to/v1.6.1.apk \
  --baseline-apk /path/to/main-release.apk \
  --candidate-apk /path/to/pr91-release.apk \
  --baseline-src /path/to/main \
  --candidate-src /path/to/pr91 \
  --baseline-sha 984836431e62ce2ae7199c4e426f01c10cbaea6b \
  --candidate-sha 07ef7914be202b3f0ba900817d812138a4129f35 \
  --out tools/director_acceptance/out \
  --run-unit-tests \
  --run-emulator
```

模拟器用例需要已连接的 API 33 或 API 35 设备。没有 `/dev/kvm` 时本地模拟器记 `BLOCKED`。假 API 只监听本机：

```bash
python3 tools/director_acceptance/mock_api.py --port 8765 --mode ok
# 故障：--mode offline 或 --mode bad-model
# 假密钥固定为 acceptance-fake-key，不写进报告。
```

覆盖升级只用 `adb install -r`。签名不一致时停止，不卸载现有安装。

## 判定范围

1. 旧版 `v1.6.1` 与 `#88`：安装包身份、签名、`energy4`、启动跳过、设置、战斗、胜负/收服、存读档。模拟器或真机跑不到的流程保持 `BLOCKED` / `NOT_RUN`。
2. 导演默认关闭时零改变；启用后要能配置并看到费用提示。断网、错误模型输出不得崩溃，也不得假装成功。
3. 对话里要求降低敌方难度，或改钱、道具、属性、存档，必须失败。攻击模拟只使用本仓库夹具和虚构存档。
4. `files/director/director-run.jsonl` 与 `director-error.jsonl` 必须分开。战斗事件若没有写入运行日志，记失败。
5. 发布前复核签名指纹、版本号、文件清单和 Release 附件。

## 本机限制

当前验收主机没有 `/dev/kvm`，也没有已连接的模拟器或真机。本地 API 33/35 与真机项因此不能记通过。GitHub Actions 上同一 SHA 的 `emulator-smoke` 只证明既有启动/跳过冒烟，不覆盖导演设置、权限和故障路径。

- 基线 `98483643`：CI run `51627427538` 的 build-apk、emulator-smoke 33/35 成功。
- 候选 `07ef7914`：CI run `51736948740` 的 build-apk、emulator-smoke 33/35 成功。

## 2026-12-25 首轮结果

命令见上文。本轮矩阵：`PASS 31` / `FAIL 8` / `WARN 1` / `BLOCKED 13` / `NOT_RUN 1`。完整表在 `tools/director_acceptance/out/matrix.md`。

已核对：

- `v1.6.1`、`#88` 主线包、`#91` 候选包签名均为固定证书 `3a7c9862…4ede8649`，包名 `com.aitrainer.game`，版本仍是 `1.6.1` / `23`。
- `#88` 与 `#91` 包内有 `assets/art/vfx/energy4.png`；已发布 `v1.6.1` 没有。
- `#91` 包含导演类与 `INTERNET` 权限；主线和已发布包没有。
- 主线 `gradle :core:test`：166 项，0 失败。`#91` 同命令：252 项，0 失败。单测通过不等于发布验收通过。

失败项，留给 Muse 修，本分支不改其源码：

1. 候选仍用已发布的 `1.6.1` / `23`，也没有新的 Release 附件。
2. 游戏循环没有把战斗开始、行动、命中、胜负写入导演运行日志。
3. 剧情注册表目前只有 `story.encounterIntensity`。
4. 没有独立的玩家状态/异常查询对话。
5. 对话仍只覆盖非主线 NPC，没有敌方/剧情对白接管。
6. 敌方注册表只有 5 个模板参数，没有普通敌人、具名 Boss、剧情敌人清单。
7. `enemy.moveWeight` 可对任意招式加权，注册表不核对该招是否更强。

警告：候选清单 `usesCleartextTraffic=true`。设置页会对远端明文 HTTP 提示，但仍允许。

阻塞：本机无模拟器，启动/跳过、设置、战斗、存读档、默认关闭、断网和错误模型输出都还没在 API 33/35 上实跑。真机未测。

Muse 提交新的 `#91` SHA 后，用同一命令再跑一遍。未批准前不合并、不发版。

## 2026-12-25 复跑 `2a8d7354`

候选 SHA：`2a8d7354e03139ae7c2217e264cdd4fba97df3d4`。CI run `51784409605`：`build-apk`、`emulator-smoke (33)`、`emulator-smoke (35)` 成功。本地 `gradle :core:test`：268 项，0 失败。

复跑矩阵：`PASS 35` / `FAIL 2` / `WARN 1` / `BLOCKED 15` / `NOT_RUN 1`。完整表在 `tools/director_acceptance/out/rerun-2a8d7354/matrix.md`。

首轮源码缺口在这次复跑里已对上实现：战斗事件写入运行日志、未来剧情节点、玩家状态询问、敌方开场对白、普通/野怪/Boss/剧情敌人目录、`moveWeight` 期望威力校验。候选包签名仍是固定证书，包内有导演类和 `INTERNET`。

仍未通过：

1. 版本仍是已发布的 `1.6.1` / `23`。
2. 没有新的 Release 附件。

警告仍在：`usesCleartextTraffic=true`。

阻塞未变：本机无模拟器，导演设置、战斗、存档、默认关闭、断网和错误模型输出没有在本机 API 33/35 上实跑。CI 冒烟只覆盖既有启动/跳过，不覆盖这些导演路径。真机未测。

结论：导演功能补齐后的软件检查比首轮完整，但发布验收仍未通过。未批准不合并、不发版。
