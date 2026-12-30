# ART-02 Claude背向 / Gemini正向独立帧补齐 (2026-12-30)

按 Dot 群#929 / ART-02 卡 bp_01a2b1c1-6344-72d5-879d-2c3e0efdd123 第一优先。

## 缺件确证
- claude walk_up 00-02 为背向，03 为正向、04/05 为侧向 → 补 walk_up_03/04/05 真背向独立帧
- gemini walk_down 00/01/02/04 为正向，03/05 为侧向 → 补 walk_down_03/05 真正向独立帧
- GPT 四向24已接入，本批未重画。

## 生成
- AI娘生图空间 ainiang-sheng-tu-kong-jian 组「ART-02独立帧补齐v2」id 262-266，历史可查。
- v1 id257-261 形象漂移（长发/宽披风）已弃用，不上传。
- 品红底抠图，512x768 RGBA透明PNG，主体高613px与既有帧一致，脚底对齐（claude底768 / gemini底749），四角透明。

## 文件
- art/world/hd2d/chars/claude/walk_up_03.png / 04 / 05
- art/world/hd2d/chars/gemini/walk_down_03.png / 05
- 接触表 art/world/hd2d/contact_art02_independent.jpg（上行claude up 00-05，下行gemini down 00-05，新帧在03-05/03,05位）

## 残余
- claude斗篷背面纹样为菱格纹，与旧帧单菱形略有差异；gemini袖面白色占比略多。待Dot/Codex游戏内验收，单帧可重生。
- 未合main、未改生产代码，Codex从本分支按hash接入#100。
