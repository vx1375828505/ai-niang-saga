# batch3 残余队列（34张，待生图空间 ainiang-sheng-tu-kong-jian 按组生成）

通用规格：Q版2.5-3头身、纯品红 #FF00FF 底、无地面无阴影无文字、脚底锚点图底中心；行走每人 down(正面朝镜头)/up(背面)/left(左向侧面)/right(右向侧面) 各1张关键姿势，参考图用 batch1/2 对应 _q/_mid 保持同脸同发色同服装。目标路径 art/world/hd2d/chars/<id>/walk_<dir>_00.png（本批关键姿势，后续补01..05中间帧）。

## 行走精灵组补（20）
- deepseek ×4（参考 batch1 三形态组/035_deepseek_mid.webp，工装背带裤+小蓝鲸）
- gemini ×4（参考 batch1 三形态组/036_gemini_mid.webp，蓝白跑步装+双子棱镜）
- qianwen ×4（参考 039_qianwen_q.webp）
- gpt ×4（参考 041_gpt_q.webp）
- claude ×4（参考 043_claude_q.webp）

## 地图分层组补（8，广场前景层，微俯视，品红底）
- 樱花树干（带根+低枝，无叶）/ 绿叶树冠（无干）/ 屋檐左角 / 屋檐右角 / 石喷泉 / 长椅+花坛 / 摊位棚顶 / 牌坊门楼上半

## UI缺件组（6，深蓝玻璃+金边+青宝石，品红底，单件居中）
- drink 能量饮料图标 / revive 复活卡图标 / 地图定位针 / 任务感叹号标记 / 商店招牌框（无字）/ 存档水晶图标

## 后续帧
trainer/kimi/doubao 及上列5人：每向补 walk_<dir>_01..05 中间帧（摆臂/迈步交替），共8人×4向×5=160帧另批。
