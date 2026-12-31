# batch14_feedback 表情反馈连续组 24 张清单

deepseek/qianwen/kimi/doubao 各 6 帧连续组 hurt(破功)/stumble(踉跄)/fly(打飞)/land_flat(拍扁)/getup_dizzy(爬起眩晕)/victory(胜利) 单人竖图;
生图空间3 ainiang-sheng-tu-kong-jian-2 组 batch14_feedback_表情反馈连续组 id25-48;原图背景实测多为白底(仅 deepseek_hurt 满幅品红,个别品红/深粉边框、qianwen_fly 黑底、doubao_stumble 棋盘格+粉框),transparent/ 为连通域抠背景(品红/近白/浅灰/近黑)+去边框线+去白边 768x1024 RGBA
(hurt/stumble/getup_dizzy/victory 脚底基线988,fly/land_flat 垂直居中)。形象锁对照 batch4 chars/<id>/walk_down_01.png。
只美术不拼装不合main不发版;分支 ai/muse/ai-niang-art-batch1 路径 art/space_library/batch14_feedback/。

## 自审残余(residuals.txt)

逐格目检(对照 ref_<id>.png=batch4 walk_down_01,原图24张+透明接触表):24/24齐全,单人,无文字/水印/多余人物;但整批与执行单有系统性偏离,交 Dot/Codex 判断,不宣称验收通过。
【整批】背景不合规:仅 deepseek_hurt 满幅品红#FF00FF;其余多为白底,deepseek_land_flat/qianwen_hurt/qianwen_getup_dizzy/qianwen_victory/kimi_hurt 带品红边框,doubao_hurt 深粉边框,doubao_stumble 棋盘格+粉装饰框,qianwen_fly 黑底+品红框。transparent/ 已改连通域抠背景(纯品红/纯白/中性浅灰/纯黑+去框线+补内洞+去白边)归一768x1024,非原定单纯抠品红。头身比约4.5-6头,非2.5-3头Q版,与batch4行走帧比例不一致,连续播放会跳。land_flat 四人全部失败:均为直立跳跃/奔跑,无一横躺拍扁/星形躺平。stumble 多为腾空奔跑/跳跃,前扑踉跄感弱。多张带执行单禁止的散粒子/特效旋涡/星星(deepseek_land_flat大星、qianwen_fly与kimi_fly与doubao_fly大旋涡、doubao_getup_dizzy星月旋涡等),透明版保留了与人物相连的特效。src_edge=0贴边/可能轻裁14张:deepseek_fly/victory、qianwen_stumble/land_flat、kimi_stumble/fly/getup_dizzy/victory、doubao全6张;透明版已留边36归一但原图边缘裁切无法恢复。
【deepseek】形象锁最稳:藏青波波头粉发尾+金齿轮夹+粉袖+藏青背带裤+鲸鱼玩偶六帧齐。hurt 最对版(后仰双臂上扬>_<大哭泪珠飞,品红底);stumble 惊恐不足、偏笑着奔跑;fly 空中斜身尖叫对版、带小旋涡线;land_flat 直立跳+三颗大青星+鲸鱼玩偶放大抱怀,非躺平;getup_dizzy 跪起扶头螺旋眼对版,但背带裤变短裤露腿;victory 双臂V踢脚大笑对版,同为短裤。
【qianwen】仅 hurt 接近参考(白宇航头盔+青耳罩+天线+藏青盘扣樱花上衣+长裤+白靴),但双臂上扬闭眼平静、无>_<大哭无泪。其余5帧系统漂移:盔下短发变藏青长马尾/长发,头盔变带青色兽耳/尖角的帽盔,下装变樱花短裙/短裤露腿,黑手套多消失。stumble 腾空奔跑;fly 黑底+青粉旋涡特效、螺旋眼尖叫姿势对;land_flat 直立奔跑+品红螺旋舌(透明版该舌因纯品红被抠除,脸部留暗区);getup_dizzy 头盔摘下抱怀、长马尾、单眼螺旋;victory 双臂V大笑对版但长发兽耳帽短裤。
【kimi】藏青长发+粉樱花饰+粉裙+蓝菱格袜大体齐,但发长远超参考帧,眼色多偏青绿非紫眼,青水晶/金星电路发夹不稳定,粉毛领毛袖在 getup_dizzy/victory 变藏青长外套(+getup_dizzy 多青色荷叶边内搭)。hurt 咬牙一臂上扬、无泪;stumble/fly 腾空惊恐尖叫、fly 带大水旋涡;land_flat 直立跳+吐舌、非躺平;getup_dizzy 跪地扶头但闭眼非螺旋眼、头顶旋涡星;victory 双臂V踢脚大笑对版。
【doubao】棕双马尾+兜帽+粉裙大体齐。hurt 兜帽未戴起、头顶发色偏藏青、闭眼微笑抱臂,无受击大哭,带深粉框;stumble 棋盘格底+粉框、惊恐腾空、袜色偏浅;fly 空中尖叫对版但巨型蓝旋涡占半幅;land_flat 直立跳、兜帽变尖顶女巫帽、螺旋舌,非躺平;getup_dizzy 跪地双手捂脸、星月旋涡环绕、无螺旋眼;victory 双臂V踢脚大笑对版、披风面积偏大。
【透明版残余】发丝间隙白底口袋未全抠净(kimi_getup_dizzy最明显,另kimi_hurt/stumble/land_flat、qianwen_stumble/land_flat发间白块);装饰边框线残留 qianwen_getup_dizzy/kimi_hurt/doubao_hurt/doubao_stumble;qianwen_land_flat品红螺旋舌被抠除;白底抠图边缘可能有浅色 fringe。真机/游戏内未测,未拼装未合main未发版。建议:land_flat四张与qianwen除hurt外五张如需严格对版应重生,本批先上分支留清单供验收判断。

| name | size | coverage | src_edge | bytes | sha256 |
|---|---|---|---|---|---|
| batch14fb_deepseek_hurt | 768x1024 | 0.2301 | 12 | 357569 | 6049c5566bf427624411297bda2fa590ecc21979b71e0b7cf0aaf7497e0a2817 |
| batch14fb_deepseek_stumble | 768x1024 | 0.2942 | 4 | 567273 | 45a9ccd654c3bc099faca5e433a97730db5571671be485132963d9587f85986e |
| batch14fb_deepseek_fly | 768x1024 | 0.3062 | 0 | 487981 | d68bf8faa407953559793867e2aa00fd22adb1d03419a47e68f3df8c08d8f88a |
| batch14fb_deepseek_land_flat | 768x1024 | 0.3403 | 24 | 529346 | 2e6c7d2dc0516cb5786c98dadc6005dbbe095614b219cc1af7fc03b540db16aa |
| batch14fb_deepseek_getup_dizzy | 768x1024 | 0.3681 | 11 | 532752 | 056233088188448b0b3d1e13d19e23bf2c1adaf64c2db743e76fe4ad90fd4091 |
| batch14fb_deepseek_victory | 768x1024 | 0.257 | 0 | 437520 | d4a732c0453ffd403873320510db0140242f808affe6a9ff8e87ada15510856f |
| batch14fb_qianwen_hurt | 768x1024 | 0.208 | 43 | 376865 | bbd38475e179f6c9f0eb120dfaac3564595d2aa201e431d7c786b9d9b1f65797 |
| batch14fb_qianwen_stumble | 768x1024 | 0.2629 | 0 | 549151 | 551d6de744a1adde8d678c39dd9b9bd3d473c1d22e168dcc2588d3c5c43134e9 |
| batch14fb_qianwen_fly | 768x1024 | 0.3173 | 20 | 604588 | aca15aab8834f0c030620619ec0cae1b31c0228a6bd8386d5a4dcf19d34ede4c |
| batch14fb_qianwen_land_flat | 768x1024 | 0.2768 | 0 | 515521 | 2074abe76b0b7c80a6bf5e4012fcac466e05132e454953a45ee0079e726484f6 |
| batch14fb_qianwen_getup_dizzy | 768x1024 | 0.3528 | 24 | 692241 | 9f23b7a9d0a09a790cd52739dfd302946448eed5249330f025e8adfdb1c7e94d |
| batch14fb_qianwen_victory | 768x1024 | 0.2735 | 29 | 532349 | 50370295a552a7a7ef2bc80d870fd727aae1b9915618ab37545f99f83e3ab155 |
| batch14fb_kimi_hurt | 768x1024 | 0.2882 | 30 | 492652 | d1b9b4611d07fda745629a9b42d7f830ee26068c0d0c7eae7fe3ecd9a9432c69 |
| batch14fb_kimi_stumble | 768x1024 | 0.3131 | 0 | 552397 | 506a0ddb90b2925286e122ae3932706672b9ec47e1529c19a0a9c9ac5903b24e |
| batch14fb_kimi_fly | 768x1024 | 0.3796 | 0 | 782595 | 7317660157a8d19eb08bfb9651163ec533bfb0907e2a70138876d6f0c02bd9b1 |
| batch14fb_kimi_land_flat | 768x1024 | 0.3275 | 6 | 543074 | 648ead7e66149f36e0f76ac4f44552fc1a474c05869312ceee304282e70dbeb8 |
| batch14fb_kimi_getup_dizzy | 768x1024 | 0.5084 | 0 | 819895 | 870ff371d3921dd32471b16e496a4f676e8194ee15dd022e1c88740c29561723 |
| batch14fb_kimi_victory | 768x1024 | 0.243 | 0 | 497316 | a017bb441e2cdd6a1fd223605863ed7414fec35ee4cafd24c1d9c1ee4b1bc04f |
| batch14fb_doubao_hurt | 768x1024 | 0.3026 | 0 | 547062 | d63f1a8defd9ba2890ea44630ea6895e0a0e079aa396e730a0fe59da7fe5f501 |
| batch14fb_doubao_stumble | 768x1024 | 0.3097 | 0 | 599197 | 6d2cc1a9418b6f2d68918247a43ab66fb26c28a3f81f2f7d271ac339d130d64c |
| batch14fb_doubao_fly | 768x1024 | 0.586 | 0 | 1147213 | 84f9df554ae5e3d4608b2090b88083e3612049b025c76a61215a24146f4f861f |
| batch14fb_doubao_land_flat | 768x1024 | 0.3321 | 0 | 551605 | c1533bb53600e3de4c904cb15a30d026084fbae48f8cfef3de848742227cf88c |
| batch14fb_doubao_getup_dizzy | 768x1024 | 0.4582 | 0 | 890440 | 82f1af525c87d50f7c65532ebcc0403a481baa2eecc66166e37110c9fa52c8ce |
| batch14fb_doubao_victory | 768x1024 | 0.37 | 0 | 636359 | e56754460fb3583bfddae2fa7ddce1ec305e09f2c00b6ec117342b3940199a86 |
