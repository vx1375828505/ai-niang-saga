# 立绘生产流水线（已验证可用）

## 规格
- 输入：Q 版（chibi）三视图里的**正面**那张，纯色背景
- 输出：**96×96 逻辑像素，14 色，1px 统一描边 #241a2a**
- 游戏内显示：我方 1.75 倍（168px）、敌方 1.4 倍（134px）

像素图、放大预览和调色板分别保存在 [sprites](../art/pixel-exports/sprites)、[previews](../art/pixel-exports/previews) 和 [palettes](../art/pixel-exports/palettes)。

## 命令
```bash
# 1) 从原图裁出正面（左 1/3，去掉底部水印条）
python3 - <<'PY2'
from PIL import Image
im = Image.open('SRC.png').convert('RGB'); w,h = im.size
im.crop((0,0,w//3,int(h*0.94))).save('art/raw/KEY.png')
PY2
# 2) 像素化（flood fill 抠背景 + 紧裁 + 统一占比 + 量化 + 描边）
python3 tools/chibi2pixel.py art/raw/KEY.png --size 96 --colors 14 --outline --bg white
# 3) 接进游戏
cp art/pixel-exports/sprites/KEY_px96.png art/sprites/KEY.png
```

## 踩过的两个坑（别再犯）
1. **按颜色距离抠背景会把白发角色抠没**（gpt/kimi 碎成点状）→ 必须用**从四角连通的 flood fill**
2. **不做统一 bbox 紧裁＋等比铺满**，七张角色大小会不一致

## 当前状态
| 角色 | 立绘 | 来源 |
|---|---|---|
| claude | ✅ PNG | 抖音 85859025965（橙发＋太阳花发饰＋黑白裙） |
| deepseek | ✅ PNG | 同上「05 CHIBI BLUE MAID」（蓝发女仆＋鲸鱼围裙＋鱼尾） |
| gemini | ✅ PNG | 同上（蓝紫渐变＋猫耳＋星星） |
| gpt | ✅ PNG | 同上（白发龙娘＋龙角龙翼） |
| kimi | ✅ PNG | 同上（银发＋月亮发饰＋K 挂牌） |
| qianwen | ✅ PNG | 同上（蓝发＋帽＋折扇＋中式） |
| wolf | ✅ PNG | 同上（黑蓝渐变＋狼耳＋Z 眼罩）**待确认是谁** |
| doubao | ❌ 缺图 | 走程序化兜底 |
| grok | ❌ 缺图 | 走程序化兜底 |

## 待补的出名角色
豆包、Grok、智谱GLM、文心一言、MiniMax海螺、腾讯元宝、讯飞星火、阶跃、
Llama、Mistral、Copilot、Perplexity、Midjourney、Suno
