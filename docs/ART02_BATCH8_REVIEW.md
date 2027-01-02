# ART-02 随行伙伴第八批预览

Muse 交付 1ad97a5cfd5d376254ebf471aeab47342dec7a4d，来源为 art/space_library/batch8_2026-12-31/BATCH8_WALK_MANIFEST_V2.json。96 帧完整解码且像素互不重复。保存在 core/src/test/resources/art02-review/ 下，桌面测试单独使用实际渲染器和锚点绘制，Android 仍沿用现有伙伴显示。待美术复核通过再替换。

## 待修动作

对 512 × 768 源图按 alpha ≥ 96 测量轮廓。宽度变化可能来自自然摆动，以下同时结合头身比例和衣饰目检。

| 伙伴 | 方向、帧号和像素宽度 | 需复核处 |
|---|---|---|
| Cohere | 右 04→05 为 403→246，左 02→03 为 334→294 | 右末帧和左半程头身跳变，背面迈步不明显 |
| 文心 | 左 03→04 为 312→241 | 侧向末两帧比例和发饰变化，背向天线缺失 |
| GLM | 左 02→03 为 453→271，右 02→03 为 453→290 | 侧向后半头身、袖口和靴子突变 |
| Grok | 左 01→02 为 422→253 | 侧向披风被截，法杖和兜帽造型突变，背向中段内衬变化 |

优先按同一比例交付整组六帧，逐方向连看 00→05 和 05→00。检查重叠的披风、法杖与发束，避免靠拉宽或复用帧修补。下表路径相对于预览目录。

| 路径 | SHA256 |
|---|---|
| art/world/hd2d/chars/cohere/walk_down_00.png | 29684d14d7341bee805d04f48b56a2350421d1ff1020aa40f3e1f23aa65e4866 |
| art/world/hd2d/chars/cohere/walk_down_01.png | a798a123bfc7f91df799c46949bce7802142acd78b59b04f3a1606ef9bd05e67 |
| art/world/hd2d/chars/cohere/walk_down_02.png | 5000809e698f7a998b6ec155679f800d4e98ad7f8a37243a5d951d150879eb00 |
| art/world/hd2d/chars/cohere/walk_down_03.png | 8192a34ef92967e22b4941b0ff02814d99e8679a5f079a39dbb2a5f9c4350f07 |
| art/world/hd2d/chars/cohere/walk_down_04.png | 8b71a3d163f06d1c25212164212fb27d5f3f14cae766de1baa3e79a0e9254412 |
| art/world/hd2d/chars/cohere/walk_down_05.png | 89bdf8cc240e13fcfee2ec041699486ac6d9e06ccfeee6ea8842403b8e53734a |
| art/world/hd2d/chars/cohere/walk_left_00.png | 0fc5765a16ed8ba77d668e1c8773df016fae29a8b76dda6e1c6ea337a8b5c500 |
| art/world/hd2d/chars/cohere/walk_left_01.png | d48714baa9145bd9d851ef6441b2973307fa7d727dd6e8b5e4c479692b4ffade |
| art/world/hd2d/chars/cohere/walk_left_02.png | ffe7e303d813e4fcdec863ae9461067a0eb2f70075f94f75f7eb04d0c08fa6c6 |
| art/world/hd2d/chars/cohere/walk_left_03.png | cc805346bfb6415062870b71d19fcdcd18e57432e4bd8ead9ccfa7f781ed0d68 |
| art/world/hd2d/chars/cohere/walk_left_04.png | cf392f6da724407d8e5ee3570f065b9579c184102e130418298398e0fcb138e6 |
| art/world/hd2d/chars/cohere/walk_left_05.png | ba4649c21bf9c034096ee44b6caba7a5c5a3664e74ae7682831f024dcc5caa60 |
| art/world/hd2d/chars/cohere/walk_right_00.png | 0046fcd7bcb684cb9e4b96cf5850f74ac52517de58c77837955430d9f2bb910b |
| art/world/hd2d/chars/cohere/walk_right_01.png | b3585c5d58447bab8e184518314d8eb50e640a1d308b46e11963580ca75dad80 |
| art/world/hd2d/chars/cohere/walk_right_02.png | c66319db51a5048cd8d81e859d3da946ebfda6dcffe9ecf6d6be9dfa44d681fa |
| art/world/hd2d/chars/cohere/walk_right_03.png | cd1e2195717bc50e25a3d78d162112172cc606e5e7924d43959b2cfb401a3488 |
| art/world/hd2d/chars/cohere/walk_right_04.png | 41adde716b5ce03591f44c59d10dbd612f34e27fde0fabed39575a49d822d14d |
| art/world/hd2d/chars/cohere/walk_right_05.png | 4db528ccb5b5fa5f0121b219af783d3b9569f52d38d876396c635b29b58fff0c |
| art/world/hd2d/chars/cohere/walk_up_00.png | e94565120e419b8f58c5364e51a4e9bdddafb01612cbc118e4f7f5c8d1f1b335 |
| art/world/hd2d/chars/cohere/walk_up_01.png | c479beffa8c747d58fd616c8129f26c6065e002e9724558c1b3719d73b5f5401 |
| art/world/hd2d/chars/cohere/walk_up_02.png | c93394b316f6af20cc3533d7f6f01514ee46c24bf5630c069cfe98cc4191e286 |
| art/world/hd2d/chars/cohere/walk_up_03.png | 72c3852a645246adbbdc1ba78a2818896b528ac853e3396e209fb93d0c1c4ebc |
| art/world/hd2d/chars/cohere/walk_up_04.png | da7c78ef3bf481a6ee28d21115026dff2326fd7ddd461141e100af9aaa697ec9 |
| art/world/hd2d/chars/cohere/walk_up_05.png | 98da87480d69c232f95ef1bcd5606cca9ae36861d79b360bf7974426382f8df7 |
| art/world/hd2d/chars/ernie/walk_down_00.png | 43ed752452ba3b56d96a6143834b938e9fb9019c2b82e4793104a17b869c479c |
| art/world/hd2d/chars/ernie/walk_down_01.png | d0d15ec557af644db97b2bf974e0ed19fbbf8566f03e061039114a1163677ba6 |
| art/world/hd2d/chars/ernie/walk_down_02.png | fcca09c73b9f55a03acde4c945646aac91c8ae49d390c5852a32fa7b885b16e3 |
| art/world/hd2d/chars/ernie/walk_down_03.png | 2ff19ae01342d73b53c4071a251203e95ce0c817585b000246b8f7262836844d |
| art/world/hd2d/chars/ernie/walk_down_04.png | 71cdafe3c7e73b34fd15520e5df0660dd84930d0d21917221d2de696543c95bb |
| art/world/hd2d/chars/ernie/walk_down_05.png | 84ca04fb04e9606406dd49eaedcab167b07c64b9a568b3b9041d35922b8b92f7 |
| art/world/hd2d/chars/ernie/walk_left_00.png | ac1ba3b1bab85409f02467b008bb05c1d87347bc8ca82cd50c3bec1d6d600d5d |
| art/world/hd2d/chars/ernie/walk_left_01.png | fbc53a343a6fc41771ae1539dfa0890a3d003510c43bc1069c06c3e95239b2a1 |
| art/world/hd2d/chars/ernie/walk_left_02.png | 291c7bd21d1dd250c31934d360da509bedbe913eaf76dede9fee3f89b6b14839 |
| art/world/hd2d/chars/ernie/walk_left_03.png | ab288e5980ccdf7caa15684f95b759592510d7f11627f87bc2da88e964f2efc8 |
| art/world/hd2d/chars/ernie/walk_left_04.png | 481003b37edba3c51479f2057abb26ceb48e7e9dc7c38f2cc703a11c0190e729 |
| art/world/hd2d/chars/ernie/walk_left_05.png | e2b3e50a242f671d0540ebdb6efc8e0345668da58f9085f816874ff1494f452c |
| art/world/hd2d/chars/ernie/walk_right_00.png | 1316d4d97952ac37d49aa68b06af2823e8a1577ec2601abb93ea0bbe52b0ded4 |
| art/world/hd2d/chars/ernie/walk_right_01.png | 3417eb6de200caa292edbd680e86d3e60646d86d9bb44982d4361541b7016c7e |
| art/world/hd2d/chars/ernie/walk_right_02.png | 39e5ab9d9329e8d66b2e902228c397db642b726dbfb3110e42921ae47f9e9d86 |
| art/world/hd2d/chars/ernie/walk_right_03.png | 4f9477e0d01e8fc216c78fb74c6edd7c04effd3ddbc99f7f24382a373bc16d54 |
| art/world/hd2d/chars/ernie/walk_right_04.png | 01bcc8fabd3432045938514c904dae6f0d4c5d9fff5ddfc152348aaca8619163 |
| art/world/hd2d/chars/ernie/walk_right_05.png | 16d91155585dd8c85a6211ac2abb0186fd6e018147f80804eed9f6a0e14eaede |
| art/world/hd2d/chars/ernie/walk_up_00.png | 547ab1b151fdf5e6bc8d951bfbbfa07a8b496910fd5f34537ebd3bff085f29f4 |
| art/world/hd2d/chars/ernie/walk_up_01.png | 164c62bd7c237e78e493c9766f4fed512ff9eba91a8e9bc4af9a9a6996e0e973 |
| art/world/hd2d/chars/ernie/walk_up_02.png | 42f5f32fdbae06fd67e97233dd88445e11e6ebd564470f92b74829e6e23544bb |
| art/world/hd2d/chars/ernie/walk_up_03.png | c8e02fbd9a303a5b7eee7690065dc46bff7868deaf138fd768e2840d49335f73 |
| art/world/hd2d/chars/ernie/walk_up_04.png | 5b34f549e8560eaed600f2bc230b9a7467993302cd699e89227972199081c8df |
| art/world/hd2d/chars/ernie/walk_up_05.png | 2ee7daf86c286cd90d54e64aaf4f0d79e54f300dd1b76ea369b8c6c4c6905a8f |
| art/world/hd2d/chars/glm/walk_down_00.png | f1cee62916259cb1e3d34123443555957746f4e9d0cc8356d99301f2522df8fe |
| art/world/hd2d/chars/glm/walk_down_01.png | eeb8a1dc97e2301820a3aa562fe3de8baadf9166568efa3ad838ede6f809c7da |
| art/world/hd2d/chars/glm/walk_down_02.png | dc2666ae1a8029fc5eafb460e7e2f59a083a41c3fa13267fa85f416d84732f6b |
| art/world/hd2d/chars/glm/walk_down_03.png | 25b900bf6e3535e5a52814b7ceebf33eeea0247e82d92d1f856bf88941e0c49b |
| art/world/hd2d/chars/glm/walk_down_04.png | e7d9b3eaecc31395efb8fa9bf549ebcd1fb2d8a8e0eb64c7d04d82dab6a7cddd |
| art/world/hd2d/chars/glm/walk_down_05.png | dbdada9c6a20537ef4a265826a45c89ad59cb15e3c920372223390280c403332 |
| art/world/hd2d/chars/glm/walk_left_00.png | 1763556fdc76410ba6d60b633c3a103f0447816ef2481d43256a53aed8f29a1d |
| art/world/hd2d/chars/glm/walk_left_01.png | c9aeaf43584d37b13d0a1718e2ce4f06fc2db4bbe24f05918be229b2b0a2282e |
| art/world/hd2d/chars/glm/walk_left_02.png | a77646d2c22330b5975445d7ab2f7d22482a72300737a0df5210f853bcb575ff |
| art/world/hd2d/chars/glm/walk_left_03.png | dd8aeb78e718e1dac38ebd45b31961fafd7a91f5902a0a989b8408c482595313 |
| art/world/hd2d/chars/glm/walk_left_04.png | 1d245e1cd5a4c567ddb051437ce23574fe7d3d68d748495df0bbd09d55ce94df |
| art/world/hd2d/chars/glm/walk_left_05.png | f97be0ce21e73653231181f2f2e2b5b41a9376e972a2662959313c90ca8df41a |
| art/world/hd2d/chars/glm/walk_right_00.png | b11e2d13402191250083f347fa4d48e29b1e437ea32ec4e19aa9273d11d97082 |
| art/world/hd2d/chars/glm/walk_right_01.png | 1702fba4d9f0e524421944f70396a97599d09946478f0d1e0acca2e6add3dbb3 |
| art/world/hd2d/chars/glm/walk_right_02.png | 02de74353b12da7231856c82ffa766ed42098459d6312f106928dce89b174906 |
| art/world/hd2d/chars/glm/walk_right_03.png | 8c7dba57b0c6ff3bc8066da61a0f99ddc8916091ceee0c2cf8a8ba68a5fa321b |
| art/world/hd2d/chars/glm/walk_right_04.png | ee88d952acdc8c72c26d01489c24fc7f3b6ee53b3e2da94708b51b59a19a9092 |
| art/world/hd2d/chars/glm/walk_right_05.png | 2890f0de2222a2273a843fd4b20c52ea6ab6491c75d2b6417f9252375a9ca07f |
| art/world/hd2d/chars/glm/walk_up_00.png | 20aeed214f4dc812b264e939c2e400be70294e1c42e26e274461a3abbbaca2dd |
| art/world/hd2d/chars/glm/walk_up_01.png | 54268e6f4cd0a1769d2e131b8c6e659c0a4e0bea0f98c4f00c6e07fdef7f5b06 |
| art/world/hd2d/chars/glm/walk_up_02.png | b1621837f78a38afcca6ff8988d884a451e68b8131340ef759fa7b163fd17f3a |
| art/world/hd2d/chars/glm/walk_up_03.png | f09e7947b7dc436bf0bd2f5274666ee9c1b413ea2526264b3550d19785af31e2 |
| art/world/hd2d/chars/glm/walk_up_04.png | 915b0a9899871fbe5dbcb6756c4dcd15176d1e709fe7dd62943993c74a8af2dc |
| art/world/hd2d/chars/glm/walk_up_05.png | 92bcfa0d12f79597939f9217c6317458b620a15b0ef4f9ed8ba17c8ce59e9427 |
| art/world/hd2d/chars/grok/walk_down_00.png | 99dc6432c4fb7d5dcc25eb148cb8b62d34db95cf8c6d850dd26fc40721b056a3 |
| art/world/hd2d/chars/grok/walk_down_01.png | afae165d0f3233ae5bb249b799e877f393d5bcdb4fe573251ccc77ad38fcf1b5 |
| art/world/hd2d/chars/grok/walk_down_02.png | a471b9701479ffdfc038bec64f1aaf18eff7cea7bc8f2493f0648da1cacf1203 |
| art/world/hd2d/chars/grok/walk_down_03.png | 79ba48335412d40f2a40d636159fd57c03c659bbbdb2321d446e51c514eadcc0 |
| art/world/hd2d/chars/grok/walk_down_04.png | a6706cde428081924e174d3e4dc334571ece4301ec0a2b91f9b285289b0aea3a |
| art/world/hd2d/chars/grok/walk_down_05.png | 830ef55ada6b704e61e8a2aa4c87c238ef5bc964b12ebc5a13dcd9fbd8711e43 |
| art/world/hd2d/chars/grok/walk_left_00.png | 3176c2cf788bfed341ea462fcad61f44384a8672196ea2b31ce1aee38531d9bd |
| art/world/hd2d/chars/grok/walk_left_01.png | 36a1db0e5b6e3fce8bae5f80d33f95f2b61fe6c6a61221fa0bae6636448f0314 |
| art/world/hd2d/chars/grok/walk_left_02.png | 233c9e9a3d54cc4b0003691f4e50d99dd4cb3f1bfa7595f9c158b6c8dd5832fb |
| art/world/hd2d/chars/grok/walk_left_03.png | 91a27a2ff3c3b3b1d5ca8e8089a6e886f53ae2554490c71fcac0c35912789cb8 |
| art/world/hd2d/chars/grok/walk_left_04.png | a162351d0c7f539263205a2162b710a8addf633a5d2159007aef1ad12f41da94 |
| art/world/hd2d/chars/grok/walk_left_05.png | 8d46b9e52e01e7dd3c9139ef7a7ae63dcd3399aad2ab0089065a01a834edce72 |
| art/world/hd2d/chars/grok/walk_right_00.png | efeee12d7fdf80422722f035601e58d75b2b6258714143287d27a2b99e426313 |
| art/world/hd2d/chars/grok/walk_right_01.png | 4534f63784e0955e07a2a688c3d3e39b2a69e72a539e90d6db548f8e7ea1d108 |
| art/world/hd2d/chars/grok/walk_right_02.png | 51f8d11eec2367efe3a1ac84d395c550f41b5c5b4f4c564c714007cd9a2a32bb |
| art/world/hd2d/chars/grok/walk_right_03.png | 8a62595253c0a58f94fcc5cd8c373a429cdb80749bffe0ca38ce8edcd7af2037 |
| art/world/hd2d/chars/grok/walk_right_04.png | db86ba235a6cb143805eec36744d53fc70b23d177942f2cb040b1c5fc94d4ae2 |
| art/world/hd2d/chars/grok/walk_right_05.png | e7f41e94d4ff4f8933b0343064517cddfed6abe7ffb07e53617b412876524a86 |
| art/world/hd2d/chars/grok/walk_up_00.png | 5332275fd4bb5056fe020e2a0c24ef2fc0042bae153af7a2b29e0b6123206e45 |
| art/world/hd2d/chars/grok/walk_up_01.png | 92eb7f69ac8b85ffced8bb6177c1e8b87c344a1d113421f263dab9908e4a52a9 |
| art/world/hd2d/chars/grok/walk_up_02.png | beb3f2f007fb42867b52a3ed4afd48a2ab8c2ceb8b14127f2540305eef950f2a |
| art/world/hd2d/chars/grok/walk_up_03.png | 9ab49abfb0e4f22a5369e99db2c15912f620cd95e4f5c0100b760fb601e6f7e2 |
| art/world/hd2d/chars/grok/walk_up_04.png | 6837f01a4225081867020ce9cdeb5ec29701e172c61e2ea443154317b5095086 |
| art/world/hd2d/chars/grok/walk_up_05.png | 97b099bda491a8c6df7bac9cee2b8d0c8b909e96f242fc0a057fb4aee0b285d0 |
