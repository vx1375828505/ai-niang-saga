# 第一阶段：依赖与本步解耦

基线：`main` `d7ff390`。本步只把卡牌数据从画面类里拿出来，不改战斗数值、存档键、导演权限或地图规则。

## 现状

- 画面、输入、存档、剧情推进和战斗演出集中在 `AiTrainerGame`（约 5900 行）。
- 战斗结算已经在 `battle/BattleEngine`，但 `Skill`、`CardDef`、`Mon` 原先嵌在 `AiTrainerGame` 里，所以战斗包、Boss 数值和导演测试都要引用画面类。
- 存档文件格式在 `SaveFile`。手机进度仍由 `AiTrainerGame.saveProgress` / `loadProgress` 直接读写 `ai_trainer_save`。
- 导演权限、双日志和模型调用在 `director/`，由 `AiTrainerGame` 在开战和剧情节点处调用。

## 本步改动

`Skill`、`CardDef`、`Mon` 移到 `Cards.kt`。战斗包不再引用 `AiTrainerGame`。单测锁住这一点。

## 第二步

队伍字符串 `id:等级:体力` 和刷怪冷却字符串从 `AiTrainerGame` 移到 `ProgressCodec`。存档键名、缺省值和旧档兼容规则不变。

## 第三步

出场单位和战斗快照的互转移到 `BattleBridge`。扣费、演出、胜负仍由原来的战斗流程处理。

## 第四步

手机进度的键名、缺省值和读写移到 `ProgressStore`。范围裁剪、队伍重建和坐标校正仍由原来的读取流程处理。

## 还没拆的耦合

- 战斗演出、扣费、胜负仍在 `AiTrainerGame`。
- 地图行走、剧情脚本、导演设置页也还在同一个类。
- 这些留到后续小步，不在本步重写。
