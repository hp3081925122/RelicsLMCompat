**Relics: Legendary Monsters Compat** is an addon connecting **Relics** and **Legendary Monsters**, adding 12 exclusive wearable relics dropped by the 12 Eye-tracked bosses of Legendary Monsters.

Each relic is crafted around its boss's signature theme, mechanics, and native entities/effects, featuring upgradeable stats, tier-based milestone traits, Curios slot integration, and full configuration for boss drop rates.

## Boss Relics Overview

- **Cumulus Core** *(Cloud Golem — Charm)*: Periodically calls down visual-only lightning every 30s to shock nearby foes and grant Strength (escalating damage and Strength tier over time, resetting when unequipped); active ability fires a piercing Cloud Golem energy beam that scales with your Attack Damage at higher tiers.
- **Permafrost Heart** *(Frostbitten Golem — Necklace)*: Active ability grants 30s of Freeze I that turns incoming hits into escalating damage reduction (up to 80%) while raising Freeze level, plus powder-snow walking; attacks erode enemy Max Health by 1% per hit on a short cooldown.
- **Abyssal Anchor Pendant** *(Ancient Guardian — Necklace)*: Boosts Attack Damage and Armor at the cost of Attack Speed and Movement Speed, with halved fall damage and bonus Armor Toughness at higher tiers.
- **Nature's Crown** *(Overgrown Colossus — Head)*: Deals bonus damage per harmful debuff on targets with a chance to upgrade random enemy debuffs (capped at their debuff count); shortens debuffs applied to the wearer and heals 5% Max Health whenever afflicted.
- **Sandstorm Censer** *(Dune Sentinel — Belt)*: Attacks have a 30% chance to trigger non-griefing explosions equal to your Attack Damage on both foe and wearer, plus extra explosions on kills; grants Movement Speed and explosion immunity in deserts or on sand, and amplifies your own explosion damage by 50%.
- **Dragonbone Bracer** *(Skeletosaurus — Hands)*: Sprinting for 2s enters a damage-reducing trampling charge that inflicts Bleeding and Broken Armor while continuously ramping sprint speed; kills forge Bone Plates providing Armor, Toughness, and heavy-hit damage halving.
- **Magma Maw Charm** *(Lava Eater — Belt)*: Negates fire damage, hides burning fire visuals, converts fire hits into hunger, and heals 1 HP per fire hit; active ability unleashes the boss's flame stream with a 3-block radial pushback wave at higher tiers.
- **Withered Ribcage** *(Withered Abomination — Back)*: Attacks stack and extend Wither on foes while sneak attacks detonate Wither for `2 × level` true damage (executing targets when detonation exceeds 50% Max Health); periodically raises nearby withered foes' Wither level and heals you for `level / 5`.
- **Broken Sword Medal** *(Possessed Paladin — Body)*: Sweeping weapon hits trigger an extra invulnerability-ignoring soul sweep (with a 30% chance for a follow-up vertical slash) and a chance to summon a two-stage crimson soul blade array inflicting Soul Fracture and Stun.
- **Mimic Carapace** *(Shulker Mimic — Back)*: Crouching closes the carapace for heavy damage mitigation, projectile deflection, aggro drop, and gravity repulse; active ability teleports nearby foes onto your position with Levitation and grants bonus damage against levitating targets.
- **Chorus Blink Ring** *(Endersent — Ring)*: Active ability blinks behind your recently attacked target for a Chorus-empowered backstab (with free 3s afterimage return); passively anchors space to block nearby enemy teleportation and punish attempts for 20% Max Health.
- **Obliteration Singularity** *(The Obliterator — Charm)*: Active ability charges for 1.5s to fire an Annihilation Beam (or sneak-fires a splitting Annihilation Bomb) with low-HP execution; taking hits spawns a splitting Annihilation Bomb beneath the attacker and resets the cannon cooldown at max tier.

## Configuration

- Toggle boss relic drops globally (`enableBossDrops`).
- Require player kills (including tamed pets / indirect player damage) to prevent mob-farm exploits (`requirePlayerKill`).
- Customize drop chance individually (`0.0` – `1.0`) for all 12 bosses.

---

**Relics: Legendary Monsters Compat** 是一款面向 **Relics（遗物）** 与 **Legendary Monsters（传奇怪物）** 的独立联动附属模组，为传奇怪物全部 12 位定位之眼 Boss 打造了机制鲜明的专属可佩戴遗物。

每件遗物均紧扣对应 Boss 的战斗主题，深度复用原生实体、特效与状态效果，具备可成长数值、高阶质变特性、Curios 饰品槽位联动以及独立的 Boss 掉率配置。

## 12 件 Boss 专属遗物一览

- **积云风核**（云筑魔像 — 护符）：每 30 秒在自身位置召唤不损掉落物的雷霆造成范围雷伤并赋予力量（高阶随次数递增伤害与力量等级，摘下重置）；主动技发射穿透战场的能量激光，高阶附加攻击力比例伤害。
- **永冻霜心**（霜冻傀儡 — 项链）：主动技赋予 30 秒 1 级冻结，冻结期间受击按等级高额减伤（最高 80%）并叠加冻结等级，高阶支持细雪行走；攻击按冷却削减敌人 1% 最大生命值上限。
- **渊海铁锚坠**（荒古守卫者 — 项链）：佩戴时以降低攻速与移速为代价，换取高额攻击力与护甲加成，高阶附带 50% 摔落减伤与额外护甲韧性。
- **自然之冠**（蔓生巨像 — 头饰）：按目标身上的负面效果数量百分比增伤，高阶攻击概率使敌方随机负面效果升阶（不超过敌方负面总数）；缩短自身负面效果持续时长，高阶每次获得负面效果回复 5% 最大生命。
- **流沙诅咒匣**（沙丘哨兵 — 腰带）：攻击有 30% 概率在敌我位置触发等同于攻击力的无破坏爆炸，高阶击杀敌人额外引发死亡爆裂；在沙漠或沙地上获得移速提升并免疫爆炸伤害，高阶自身爆炸伤害提升 50%。
- **龙骨护腕**（骸骨巨龙 — 手饰）：持续疾跑 2 秒进入狂奔势能获得减伤并撞击前方敌人施加流血与碎甲，高阶疾跑持续加速；击杀积攒远古骨甲提供护甲与韧性，抵挡重击时消耗骨甲减半伤害。
- **吞焰胃囊**（噬焰蜥 — 腰带）：免疫火焰伤害并去除燃烧火焰特效，将火伤转化为饱食度且高阶每次受火伤回 1 点生命；主动技喷射 Boss 同款炽热炎流，高阶附带 3 格火焰推开冲击。
- **怨骨肋笼**（凋零恶煞 — 背饰）：攻击叠加并延长敌人凋零，蹲下攻击引爆凋零造成 `2 × 凋零等级` 真实伤害（满阶超目标 50% 最大生命直接斩杀）；每 2 秒提升周围带凋零敌人的凋零等级并按「凋零等级 / 5」回复生命。
- **断剑勋章**（堕落圣骑 — 胸部）：武器横扫命中追加一段无视无敌帧的额外横扫（高阶 30% 概率追加无视无敌帧竖劈），并有概率唤起两段式赤色断誓剑阵施加碎魂与眩晕。
- **拟态潜影壳**（潜影拟态者 — 背饰）：潜行缩壳减伤、概率弹返弹射物、静止脱战并在高阶受击触发重力反噬；主动技将周围敌人传送至身旁并施加漂浮，高阶攻击浮空目标获得易伤加成。
- **紫颂折跃戒**（紫颂遣使 — 戒指）：主动技折跃至最近攻击目标背后强化背刺并施加紫颂侵染（高阶 3 秒内可免费闪回）；被动拦截周围生物传送，高阶对尝试传送者造成 20% 最大生命反噬伤害。
- **湮灭奇点核心**（湮灭构造体 — 护符）：主动技点按蓄力 1.5 秒发射原生湮灭光束（潜行则改为发射大型可分裂湮灭爆弹），高阶对低血目标触发终结斩杀；受击在攻击者脚下生成分裂湮灭爆弹并在满阶重置主动技冷却。

## 可配置项

- 全局开启/关闭 Boss 遗物掉落（`enableBossDrops`）。
- 仅限玩家击杀（含驯服生物及间接伤害）掉落，避免刷怪塔白嫖（`requirePlayerKill`）。
- 全部 12 位 Boss 独立掉率配置（`0.0` ~ `1.0`）。
