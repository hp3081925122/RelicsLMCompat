package com.hp.relicslmcompat;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 模组通用配置：控制 Boss 专属遗物掉率、全局数值倍率以及全部 12 件遗物的技能常数。
 * 面板成长属性仍可通过 Relics 原生 YAML 配置单独调整，与本配置协同生效。
 */
public final class RLMConfig {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.BooleanValue ENABLE_BOSS_DROPS;
    public static final ForgeConfigSpec.BooleanValue REQUIRE_PLAYER_KILL;
    private static final Map<String, ForgeConfigSpec.DoubleValue> BOSS_DROP_CHANCES = new LinkedHashMap<>();

    // 全局倍率配置
    public static final ForgeConfigSpec.DoubleValue GLOBAL_DAMAGE_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue GLOBAL_COOLDOWN_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue GLOBAL_DURATION_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue GLOBAL_RADIUS_MULTIPLIER;

    // 1. 积云风核（cumulus_core）
    public static final ForgeConfigSpec.IntValue CUMULUS_LIGHTNING_INTERVAL_TICKS;
    public static final ForgeConfigSpec.DoubleValue CUMULUS_LIGHTNING_RADIUS;
    public static final ForgeConfigSpec.IntValue CUMULUS_MAX_DAMAGE_STACKS;
    public static final ForgeConfigSpec.IntValue CUMULUS_MAX_STRENGTH_AMPLIFIER;
    public static final ForgeConfigSpec.DoubleValue CUMULUS_DAMAGE_PER_STACK;
    public static final ForgeConfigSpec.IntValue CUMULUS_BEAM_DURATION_TICKS;

    // 2. 永冻霜心（permafrost_heart）
    public static final ForgeConfigSpec.IntValue PERMAFROST_FREEZE_DURATION_TICKS;
    public static final ForgeConfigSpec.IntValue PERMAFROST_MAX_FREEZE_AMPLIFIER;
    public static final ForgeConfigSpec.DoubleValue PERMAFROST_MAX_DAMAGE_REDUCTION;
    public static final ForgeConfigSpec.DoubleValue PERMAFROST_HP_SHRED_PER_HIT;
    public static final ForgeConfigSpec.IntValue PERMAFROST_BASE_SHRED_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.IntValue PERMAFROST_RANK4_SHRED_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.DoubleValue PERMAFROST_MAX_HP_SHRED_CAP;

    // 3. 渊海铁锚坠（abyssal_anchor_pendant）
    public static final ForgeConfigSpec.DoubleValue ABYSSAL_RANK2_FALL_DAMAGE_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue ABYSSAL_MAX_ATTACK_SPEED_PENALTY;
    public static final ForgeConfigSpec.DoubleValue ABYSSAL_MAX_MOVE_SPEED_PENALTY;

    // 4. 自然之冠（overgrown_crown）
    public static final ForgeConfigSpec.DoubleValue OVERGROWN_DEBUFF_UPGRADE_CHANCE;
    public static final ForgeConfigSpec.DoubleValue OVERGROWN_RANK4_HEAL_RATIO;
    public static final ForgeConfigSpec.IntValue OVERGROWN_SAME_DEBUFF_HEAL_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.DoubleValue OVERGROWN_MAX_DURATION_REDUCTION;

    // 5. 流沙诅咒匣（sandstorm_censer）
    public static final ForgeConfigSpec.DoubleValue SANDSTORM_ATTACK_EXPLOSION_CHANCE;
    public static final ForgeConfigSpec.IntValue SANDSTORM_ATTACK_EXPLOSION_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.DoubleValue SANDSTORM_ATTACK_EXPLOSION_DAMAGE_RATIO;
    public static final ForgeConfigSpec.DoubleValue SANDSTORM_DEATH_EXPLOSION_DAMAGE_RATIO;
    public static final ForgeConfigSpec.DoubleValue SANDSTORM_RANK4_EXPLOSION_BONUS;

    // 6. 龙骨护腕（primal_bone_bracer）
    public static final ForgeConfigSpec.IntValue PRIMAL_SPRINT_CHARGE_TICKS;
    public static final ForgeConfigSpec.DoubleValue PRIMAL_SPRINT_SPEED_PER_SECOND;
    public static final ForgeConfigSpec.DoubleValue PRIMAL_MAX_SPRINT_SPEED_BONUS;
    public static final ForgeConfigSpec.DoubleValue PRIMAL_CHARGE_IMPACT_RADIUS;
    public static final ForgeConfigSpec.IntValue PRIMAL_CHARGE_BROKEN_ARMOR_TICKS;
    public static final ForgeConfigSpec.DoubleValue PRIMAL_MAX_CHARGE_REDUCTION;
    public static final ForgeConfigSpec.DoubleValue PRIMAL_TOUGHNESS_PER_PLATE;
    public static final ForgeConfigSpec.DoubleValue PRIMAL_HEAVY_HIT_THRESHOLD_RATIO;
    public static final ForgeConfigSpec.DoubleValue PRIMAL_HEAVY_HIT_DAMAGE_MULTIPLIER;
    public static final ForgeConfigSpec.IntValue PRIMAL_HEAVY_HIT_PLATE_COST;
    public static final ForgeConfigSpec.IntValue PRIMAL_RANK4_HEAVY_HIT_PLATE_COST;

    // 7. 吞焰胃囊（magma_maw_charm）
    public static final ForgeConfigSpec.IntValue MAGMA_FIRE_ABSORB_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.DoubleValue MAGMA_FIRE_ABSORB_SATURATION;
    public static final ForgeConfigSpec.DoubleValue MAGMA_RANK2_FIRE_HEAL_AMOUNT;
    public static final ForgeConfigSpec.DoubleValue MAGMA_PUSHBACK_RADIUS;
    public static final ForgeConfigSpec.IntValue MAGMA_PUSHBACK_FIRE_TICKS;
    public static final ForgeConfigSpec.DoubleValue MAGMA_PUSHBACK_STRENGTH;

    // 8. 怨骨肋笼（withered_ribcage）
    public static final ForgeConfigSpec.IntValue WITHERED_MAX_WITHER_AMPLIFIER;
    public static final ForgeConfigSpec.DoubleValue WITHERED_DETONATE_DAMAGE_PER_LEVEL;
    public static final ForgeConfigSpec.IntValue WITHERED_RANK2_EXTEND_TICKS;
    public static final ForgeConfigSpec.DoubleValue WITHERED_RANK5_EXECUTE_THRESHOLD_RATIO;
    public static final ForgeConfigSpec.IntValue WITHERED_SIPHON_INTERVAL_TICKS;
    public static final ForgeConfigSpec.DoubleValue WITHERED_SIPHON_HEAL_DIVISOR;
    public static final ForgeConfigSpec.IntValue WITHERED_RANK4_SIPHON_EXTEND_TICKS;

    // 9. 断剑勋章（oathbreaker_emblem）
    public static final ForgeConfigSpec.DoubleValue OATHBREAKER_VERTICAL_SLASH_CHANCE;
    public static final ForgeConfigSpec.DoubleValue OATHBREAKER_VERTICAL_SLASH_MULTIPLIER;
    public static final ForgeConfigSpec.IntValue OATHBREAKER_BLADE_ARRAY_SOUL_FRACTURE_TICKS;
    public static final ForgeConfigSpec.IntValue OATHBREAKER_BLADE_ARRAY_STUN_TICKS;

    // 10. 拟态潜影壳（mimic_carapace）
    public static final ForgeConfigSpec.IntValue MIMIC_AGGRO_DROP_DELAY_TICKS;
    public static final ForgeConfigSpec.DoubleValue MIMIC_AGGRO_DROP_RADIUS;
    public static final ForgeConfigSpec.DoubleValue MIMIC_AGGRO_DROP_MIN_DISTANCE;
    public static final ForgeConfigSpec.DoubleValue MIMIC_MAX_SHELL_REDUCTION;
    public static final ForgeConfigSpec.IntValue MIMIC_RANK2_GRAVITY_PULL_TICKS;
    public static final ForgeConfigSpec.IntValue MIMIC_RANK2_LEVITATION_TICKS;
    public static final ForgeConfigSpec.DoubleValue MIMIC_RANK4_LEVITATION_DAMAGE_BONUS;

    // 11. 紫颂折跃戒（chorus_blink_ring）
    public static final ForgeConfigSpec.IntValue CHORUS_TARGET_MARK_DURATION_TICKS;
    public static final ForgeConfigSpec.IntValue CHORUS_RANK2_RETURN_WINDOW_TICKS;
    public static final ForgeConfigSpec.IntValue CHORUS_BACKSTAB_INFECTION_TICKS;
    public static final ForgeConfigSpec.DoubleValue CHORUS_RANK4_TELEPORT_PUNISH_RATIO;
    public static final ForgeConfigSpec.IntValue CHORUS_TELEPORT_PUNISH_COOLDOWN_TICKS;

    // 12. 湮灭奇点核心（obliteration_singularity）
    public static final ForgeConfigSpec.IntValue OBLITERATION_CHARGE_TICKS;
    public static final ForgeConfigSpec.DoubleValue OBLITERATION_SNEAK_BOMB_DAMAGE_RATIO;
    public static final ForgeConfigSpec.IntValue OBLITERATION_SNEAK_BOMB_SPLIT_COUNT;
    public static final ForgeConfigSpec.DoubleValue OBLITERATION_RANK3_EXECUTE_HEALTH_THRESHOLD;
    public static final ForgeConfigSpec.DoubleValue OBLITERATION_RANK3_INSTANT_KILL_MAX_HEALTH;
    public static final ForgeConfigSpec.DoubleValue OBLITERATION_RANK3_BOSS_BONUS_DAMAGE_RATIO;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();

        builder.comment("Boss 遗物掉落全局配置").push("boss_drops");
        ENABLE_BOSS_DROPS = builder
                .comment("是否启用传奇怪物 Boss 掉落专属遗物")
                .define("enableBossDrops", true);
        REQUIRE_PLAYER_KILL = builder
                .comment("是否仅在玩家击杀（含驯服生物/玩家间接伤害）时掉落专属遗物，防止刷怪塔白嫖")
                .define("requirePlayerKill", true);

        builder.comment("各 Boss 专属遗物掉落概率（0.0 ~ 1.0，默认 1.0 必掉）").push("chances");
        registerBossChance(builder, "cloud_golem", "云筑魔像 -> 积云风核");
        registerBossChance(builder, "frostbitten_golem", "霜冻傀儡 -> 永冻霜心");
        registerBossChance(builder, "ancient_guardian", "荒古守卫者 -> 渊海铁锚坠");
        registerBossChance(builder, "overgrown_colossus", "蔓生巨像 -> 自然之冠");
        registerBossChance(builder, "dune_sentinel", "沙丘哨兵 -> 流沙诅咒匣");
        registerBossChance(builder, "skeletosaurus", "骸骨巨龙 -> 龙骨护腕");
        registerBossChance(builder, "lava_eater", "噬焰蜥 -> 吞焰胃囊");
        registerBossChance(builder, "withered_abomination", "凋零恶煞 -> 怨骨肋笼");
        registerBossChance(builder, "posessed_paladin", "堕落圣骑 -> 断剑勋章");
        registerBossChance(builder, "shulker_mimic", "潜影拟态者 -> 拟态潜影壳");
        registerBossChance(builder, "endersent", "紫颂遣使 -> 紫颂折跃戒");
        registerBossChance(builder, "the_obliterator", "湮灭构造体 -> 湮灭奇点核心");
        builder.pop();
        builder.pop();

        builder.comment("全部遗物数值配置（面板成长曲线亦可在 config/relics/ 中单独调整）").push("relics");

        builder.comment("全局数值倍率（默认 1.0 表示保持原数值）").push("global");
        GLOBAL_DAMAGE_MULTIPLIER = builder
                .comment("全局遗物技能伤害倍率")
                .defineInRange("damageMultiplier", 1.0D, 0.0D, 10.0D);
        GLOBAL_COOLDOWN_MULTIPLIER = builder
                .comment("全局遗物技能冷却倍率（越小冷却越短）")
                .defineInRange("cooldownMultiplier", 1.0D, 0.05D, 10.0D);
        GLOBAL_DURATION_MULTIPLIER = builder
                .comment("全局遗物增益与负面效果持续时间倍率")
                .defineInRange("durationMultiplier", 1.0D, 0.1D, 10.0D);
        GLOBAL_RADIUS_MULTIPLIER = builder
                .comment("全局遗物技能作用范围倍率")
                .defineInRange("radiusMultiplier", 1.0D, 0.1D, 5.0D);
        builder.pop();

        builder.comment("积云风核（云筑魔像）数值配置").push("cumulus_core");
        CUMULUS_LIGHTNING_INTERVAL_TICKS = builder
                .comment("自动召唤雷霆的间隔（tick，20 tick = 1 秒）")
                .defineInRange("lightningIntervalTicks", 600, 20, 72000);
        CUMULUS_LIGHTNING_RADIUS = builder
                .comment("落雷伤害范围半径（格）")
                .defineInRange("lightningRadius", 4.5D, 0.5D, 32.0D);
        CUMULUS_MAX_DAMAGE_STACKS = builder
                .comment("品阶 2 落雷增伤叠层上限")
                .defineInRange("maxDamageStacks", 10, 0, 100);
        CUMULUS_MAX_STRENGTH_AMPLIFIER = builder
                .comment("品阶 2 力量效果最高等级 amplifier（0 = 力量 I，4 = 力量 V）")
                .defineInRange("maxStrengthAmplifier", 4, 0, 20);
        CUMULUS_DAMAGE_PER_STACK = builder
                .comment("品阶 2 每层落雷额外增伤比例")
                .defineInRange("damagePerStack", 0.25D, 0.0D, 5.0D);
        CUMULUS_BEAM_DURATION_TICKS = builder
                .comment("能量激光持续时长（tick）")
                .defineInRange("beamDurationTicks", 75, 20, 400);
        builder.pop();

        builder.comment("永冻霜心（霜冻傀儡）数值配置").push("permafrost_heart");
        PERMAFROST_FREEZE_DURATION_TICKS = builder
                .comment("主动施加冻结效果持续时长（tick）")
                .defineInRange("freezeBuffDurationTicks", 600, 20, 12000);
        PERMAFROST_MAX_FREEZE_AMPLIFIER = builder
                .comment("受击叠加冻结最高等级 amplifier（9 = 10 级）")
                .defineInRange("maxFreezeAmplifier", 9, 0, 50);
        PERMAFROST_MAX_DAMAGE_REDUCTION = builder
                .comment("冻结减伤最高上限比例")
                .defineInRange("maxDamageReduction", 0.80D, 0.0D, 0.99D);
        PERMAFROST_HP_SHRED_PER_HIT = builder
                .comment("每次攻击削减目标最大生命值比例")
                .defineInRange("hpShredPerHit", 0.01D, 0.001D, 0.50D);
        PERMAFROST_BASE_SHRED_COOLDOWN_TICKS = builder
                .comment("基础削减最大生命冷却（tick）")
                .defineInRange("baseShredCooldownTicks", 40, 0, 1200);
        PERMAFROST_RANK4_SHRED_COOLDOWN_TICKS = builder
                .comment("品阶 4 削减最大生命冷却（tick）")
                .defineInRange("rank4ShredCooldownTicks", 20, 0, 1200);
        PERMAFROST_MAX_HP_SHRED_CAP = builder
                .comment("削减最大生命值硬上限比例")
                .defineInRange("maxHpShredCap", 0.60D, 0.05D, 0.95D);
        builder.pop();

        builder.comment("渊海铁锚坠（荒古守卫者）数值配置").push("abyssal_anchor_pendant");
        ABYSSAL_RANK2_FALL_DAMAGE_MULTIPLIER = builder
                .comment("品阶 2 摔落伤害倍率（0.5 表示减免 50%）")
                .defineInRange("rank2FallDamageMultiplier", 0.50D, 0.0D, 1.0D);
        ABYSSAL_MAX_ATTACK_SPEED_PENALTY = builder
                .comment("攻速惩罚硬上限比例")
                .defineInRange("maxAttackSpeedPenalty", 0.40D, 0.0D, 0.95D);
        ABYSSAL_MAX_MOVE_SPEED_PENALTY = builder
                .comment("移速惩罚硬上限比例")
                .defineInRange("maxMoveSpeedPenalty", 0.35D, 0.0D, 0.95D);
        builder.pop();

        builder.comment("自然之冠（蔓生巨像）数值配置").push("overgrown_crown");
        OVERGROWN_DEBUFF_UPGRADE_CHANCE = builder
                .comment("品阶 2 攻击触发敌方随机负面效果升阶概率")
                .defineInRange("debuffUpgradeChance", 0.30D, 0.0D, 1.0D);
        OVERGROWN_RANK4_HEAL_RATIO = builder
                .comment("品阶 4 获得负面效果时恢复最大生命值比例")
                .defineInRange("rank4HealRatio", 0.05D, 0.0D, 1.0D);
        OVERGROWN_SAME_DEBUFF_HEAL_COOLDOWN_TICKS = builder
                .comment("同种负面效果触发回血的节流冷却（tick）")
                .defineInRange("sameDebuffHealCooldownTicks", 20, 0, 600);
        OVERGROWN_MAX_DURATION_REDUCTION = builder
                .comment("缩短自身负面持续时间硬上限比例")
                .defineInRange("maxDurationReduction", 0.80D, 0.0D, 0.99D);
        builder.pop();

        builder.comment("流沙诅咒匣（沙丘哨兵）数值配置").push("sandstorm_censer");
        SANDSTORM_ATTACK_EXPLOSION_CHANCE = builder
                .comment("攻击触发敌我双重爆炸的概率")
                .defineInRange("attackExplosionChance", 0.30D, 0.0D, 1.0D);
        SANDSTORM_ATTACK_EXPLOSION_COOLDOWN_TICKS = builder
                .comment("攻击触发爆炸的内置冷却（tick）")
                .defineInRange("attackExplosionCooldownTicks", 20, 0, 1200);
        SANDSTORM_ATTACK_EXPLOSION_DAMAGE_RATIO = builder
                .comment("攻击爆炸伤害占玩家攻击力倍率")
                .defineInRange("attackExplosionDamageRatio", 1.0D, 0.0D, 10.0D);
        SANDSTORM_DEATH_EXPLOSION_DAMAGE_RATIO = builder
                .comment("品阶 2 击杀死亡爆裂伤害占玩家攻击力倍率")
                .defineInRange("deathExplosionDamageRatio", 1.0D, 0.0D, 10.0D);
        SANDSTORM_RANK4_EXPLOSION_BONUS = builder
                .comment("品阶 4 自身造成爆炸伤害的额外提升比例")
                .defineInRange("rank4ExplosionBonus", 0.50D, 0.0D, 10.0D);
        builder.pop();

        builder.comment("龙骨护腕（骸骨巨龙）数值配置").push("primal_bone_bracer");
        PRIMAL_SPRINT_CHARGE_TICKS = builder
                .comment("进入狂奔势能所需持续疾跑时长（tick）")
                .defineInRange("sprintChargeTicks", 40, 1, 400);
        PRIMAL_SPRINT_SPEED_PER_SECOND = builder
                .comment("品阶 2 疾跑每秒增加的移动速度比例")
                .defineInRange("sprintSpeedPerSecond", 0.10D, 0.0D, 2.0D);
        PRIMAL_MAX_SPRINT_SPEED_BONUS = builder
                .comment("品阶 2 疾跑加速移动速度加成上限")
                .defineInRange("maxSprintSpeedBonus", 0.80D, 0.0D, 5.0D);
        PRIMAL_CHARGE_IMPACT_RADIUS = builder
                .comment("狂奔撞击判定半径（格）")
                .defineInRange("chargeImpactRadius", 1.9D, 0.5D, 8.0D);
        PRIMAL_CHARGE_BROKEN_ARMOR_TICKS = builder
                .comment("狂奔撞击施加碎甲持续时长（tick）")
                .defineInRange("chargeBrokenArmorTicks", 80, 0, 1200);
        PRIMAL_MAX_CHARGE_REDUCTION = builder
                .comment("狂奔势能减伤硬上限比例")
                .defineInRange("maxChargeReduction", 0.60D, 0.0D, 0.99D);
        PRIMAL_TOUGHNESS_PER_PLATE = builder
                .comment("每层远古骨甲提供的护甲韧性")
                .defineInRange("toughnessPerPlate", 0.5D, 0.0D, 10.0D);
        PRIMAL_HEAVY_HIT_THRESHOLD_RATIO = builder
                .comment("触发骨甲重击减免的单次伤害占最大生命阈值")
                .defineInRange("heavyHitThresholdRatio", 0.25D, 0.01D, 1.0D);
        PRIMAL_HEAVY_HIT_DAMAGE_MULTIPLIER = builder
                .comment("骨甲触发重击减免后的伤害倍率（0.5 表示减半）")
                .defineInRange("heavyHitDamageMultiplier", 0.50D, 0.0D, 1.0D);
        PRIMAL_HEAVY_HIT_PLATE_COST = builder
                .comment("基础抵挡重击消耗的骨甲层数")
                .defineInRange("heavyHitPlateCost", 2, 0, 20);
        PRIMAL_RANK4_HEAVY_HIT_PLATE_COST = builder
                .comment("品阶 4 抵挡重击消耗的骨甲层数")
                .defineInRange("rank4HeavyHitPlateCost", 1, 0, 20);
        builder.pop();

        builder.comment("吞焰胃囊（噬焰蜥）数值配置").push("magma_maw_charm");
        MAGMA_FIRE_ABSORB_COOLDOWN_TICKS = builder
                .comment("受火焰伤害转化为饱食度/生命的节流间隔（tick）")
                .defineInRange("fireAbsorbCooldownTicks", 10, 1, 200);
        MAGMA_FIRE_ABSORB_SATURATION = builder
                .comment("转化饱食度附带的饱和度系数")
                .defineInRange("fireAbsorbSaturation", 0.25D, 0.0D, 2.0D);
        MAGMA_RANK2_FIRE_HEAL_AMOUNT = builder
                .comment("品阶 2 每次受火焰伤害恢复的生命值")
                .defineInRange("rank2FireHealAmount", 1.0D, 0.0D, 50.0D);
        MAGMA_PUSHBACK_RADIUS = builder
                .comment("品阶 4 喷火推开火焰圆环半径（格）")
                .defineInRange("pushbackRadius", 3.0D, 0.5D, 16.0D);
        MAGMA_PUSHBACK_FIRE_TICKS = builder
                .comment("品阶 4 推开目标施加燃烧持续时长（tick）")
                .defineInRange("pushbackFireTicks", 80, 0, 1200);
        MAGMA_PUSHBACK_STRENGTH = builder
                .comment("品阶 4 推开水平击退力度")
                .defineInRange("pushbackStrength", 1.1D, 0.0D, 5.0D);
        builder.pop();

        builder.comment("怨骨肋笼（凋零恶煞）数值配置").push("withered_ribcage");
        WITHERED_MAX_WITHER_AMPLIFIER = builder
                .comment("凋零叠加最高等级 amplifier（最高 120 以防网络同步溢出）")
                .defineInRange("maxWitherAmplifier", 120, 0, 120);
        WITHERED_DETONATE_DAMAGE_PER_LEVEL = builder
                .comment("蹲下引爆凋零时每级造成的真实伤害")
                .defineInRange("detonateDamagePerLevel", 2.0D, 0.0D, 50.0D);
        WITHERED_RANK2_EXTEND_TICKS = builder
                .comment("品阶 2 攻击延长目标凋零持续时长（tick）")
                .defineInRange("rank2ExtendDurationTicks", 20, 0, 1200);
        WITHERED_RANK5_EXECUTE_THRESHOLD_RATIO = builder
                .comment("品阶 5 引爆伤害达到目标最大生命该比例时直接斩杀")
                .defineInRange("rank5ExecuteThresholdRatio", 0.50D, 0.05D, 1.0D);
        WITHERED_SIPHON_INTERVAL_TICKS = builder
                .comment("二技能凋零汲取触发间隔（tick）")
                .defineInRange("siphonIntervalTicks", 40, 5, 1200);
        WITHERED_SIPHON_HEAL_DIVISOR = builder
                .comment("二技能回血除数（回复量 = 凋零等级 / 此值）")
                .defineInRange("siphonHealDivisor", 5.0D, 0.1D, 100.0D);
        WITHERED_RANK4_SIPHON_EXTEND_TICKS = builder
                .comment("品阶 4 汲取每次延长周围敌人凋零持续时长（tick）")
                .defineInRange("rank4SiphonExtendTicks", 20, 0, 1200);
        builder.pop();

        builder.comment("断剑勋章（堕落圣骑）数值配置").push("oathbreaker_emblem");
        OATHBREAKER_VERTICAL_SLASH_CHANCE = builder
                .comment("品阶 4 横扫追加无视无敌帧竖劈的触发概率")
                .defineInRange("verticalSlashChance", 0.30D, 0.0D, 1.0D);
        OATHBREAKER_VERTICAL_SLASH_MULTIPLIER = builder
                .comment("品阶 4 竖劈伤害相对额外横扫的倍率")
                .defineInRange("verticalSlashMultiplier", 1.35D, 0.1D, 10.0D);
        OATHBREAKER_BLADE_ARRAY_SOUL_FRACTURE_TICKS = builder
                .comment("断誓剑阵命中施加碎魂效果持续时长（tick）")
                .defineInRange("bladeArraySoulFractureTicks", 100, 0, 1200);
        OATHBREAKER_BLADE_ARRAY_STUN_TICKS = builder
                .comment("品阶 2 断誓剑阵命中施加眩晕持续时长（tick）")
                .defineInRange("bladeArrayStunTicks", 20, 0, 400);
        builder.pop();

        builder.comment("拟态潜影壳（潜影拟态者）数值配置").push("mimic_carapace");
        MIMIC_AGGRO_DROP_DELAY_TICKS = builder
                .comment("静止潜行触发脱战所需时长（tick）")
                .defineInRange("aggroDropDelayTicks", 40, 1, 600);
        MIMIC_AGGRO_DROP_RADIUS = builder
                .comment("静止潜行脱战检测半径（格）")
                .defineInRange("aggroDropRadius", 18.0D, 2.0D, 64.0D);
        MIMIC_AGGRO_DROP_MIN_DISTANCE = builder
                .comment("静止潜行脱战生效的最小距离（格，近于此距离的怪物不会脱战）")
                .defineInRange("aggroDropMinDistance", 6.0D, 0.0D, 32.0D);
        MIMIC_MAX_SHELL_REDUCTION = builder
                .comment("缩壳减伤硬上限比例")
                .defineInRange("maxShellReduction", 0.78D, 0.0D, 0.99D);
        MIMIC_RANK2_GRAVITY_PULL_TICKS = builder
                .comment("品阶 2 重力反噬施加重力牵引持续时长（tick）")
                .defineInRange("rank2GravityPullTicks", 50, 0, 600);
        MIMIC_RANK2_LEVITATION_TICKS = builder
                .comment("品阶 2 重力反噬施加漂浮持续时长（tick）")
                .defineInRange("rank2LevitationTicks", 35, 0, 600);
        MIMIC_RANK4_LEVITATION_DAMAGE_BONUS = builder
                .comment("品阶 4 攻击漂浮状态目标额外易伤比例")
                .defineInRange("rank4LevitationDamageBonus", 0.15D, 0.0D, 5.0D);
        builder.pop();

        builder.comment("紫颂折跃戒（紫颂遣使）数值配置").push("chorus_blink_ring");
        CHORUS_TARGET_MARK_DURATION_TICKS = builder
                .comment("最近攻击目标标记有效时长（tick）")
                .defineInRange("targetMarkDurationTicks", 200, 20, 2400);
        CHORUS_RANK2_RETURN_WINDOW_TICKS = builder
                .comment("品阶 2 残影免费回溯窗口时长（tick）")
                .defineInRange("rank2ReturnWindowTicks", 60, 10, 600);
        CHORUS_BACKSTAB_INFECTION_TICKS = builder
                .comment("折跃背刺施加紫颂侵染持续时长（tick）")
                .defineInRange("backstabInfectionTicks", 140, 0, 1200);
        CHORUS_RANK4_TELEPORT_PUNISH_RATIO = builder
                .comment("品阶 4 拦截传送对目标造成的最大生命比例伤害")
                .defineInRange("rank4TeleportPunishRatio", 0.20D, 0.0D, 1.0D);
        CHORUS_TELEPORT_PUNISH_COOLDOWN_TICKS = builder
                .comment("单目标传送反噬伤害节流冷却（tick）")
                .defineInRange("teleportPunishCooldownTicks", 20, 0, 600);
        builder.pop();

        builder.comment("湮灭奇点核心（湮灭构造体）数值配置").push("obliteration_singularity");
        OBLITERATION_CHARGE_TICKS = builder
                .comment("原子分裂炮主动蓄力时长（tick）")
                .defineInRange("chargeTicks", 30, 1, 200);
        OBLITERATION_SNEAK_BOMB_DAMAGE_RATIO = builder
                .comment("潜行发射大型爆弹相对光束基础伤害的倍率")
                .defineInRange("sneakBombDamageRatio", 0.70D, 0.1D, 5.0D);
        OBLITERATION_SNEAK_BOMB_SPLIT_COUNT = builder
                .comment("潜行发射大型爆弹分裂出的子爆弹数量")
                .defineInRange("sneakBombSplitCount", 16, 1, 64);
        OBLITERATION_RANK3_EXECUTE_HEALTH_THRESHOLD = builder
                .comment("品阶 3 终局处决触发的目标血量比例阈值")
                .defineInRange("rank3ExecuteHealthThreshold", 0.22D, 0.01D, 1.0D);
        OBLITERATION_RANK3_INSTANT_KILL_MAX_HEALTH = builder
                .comment("品阶 3 低于该最大生命值的低血目标直接斩杀，高于则附加高额额外伤害")
                .defineInRange("rank3InstantKillMaxHealth", 120.0D, 0.0D, 10000.0D);
        OBLITERATION_RANK3_BOSS_BONUS_DAMAGE_RATIO = builder
                .comment("品阶 3 对高最大生命值目标触发终局处决时的额外伤害倍率")
                .defineInRange("rank3BossBonusDamageRatio", 1.25D, 0.0D, 10.0D);
        builder.pop();

        builder.pop();
        SPEC = builder.build();
    }

    private RLMConfig() {
    }

    private static void registerBossChance(ForgeConfigSpec.Builder builder, String bossId, String comment) {
        BOSS_DROP_CHANCES.put(bossId, builder
                .comment(comment)
                .defineInRange(bossId, 1.0D, 0.0D, 1.0D));
    }

    /**
     * 安全读取浮点配置值，在配置尚未加载时回退默认值。
     */
    public static double getDouble(ForgeConfigSpec.DoubleValue value, double fallback) {
        return SPEC.isLoaded() ? value.get() : fallback;
    }

    /**
     * 安全读取整型配置值，在配置尚未加载时回退默认值。
     */
    public static int getInt(ForgeConfigSpec.IntValue value, int fallback) {
        return SPEC.isLoaded() ? value.get() : fallback;
    }

    /**
     * 应用全局技能伤害倍率。
     */
    public static double scaleDamage(double baseDamage) {
        return Math.max(0.0D, baseDamage * getDouble(GLOBAL_DAMAGE_MULTIPLIER, 1.0D));
    }

    /**
     * 应用全局技能冷却倍率（秒）。
     */
    public static double scaleCooldownSeconds(double baseSeconds) {
        return Math.max(0.05D, baseSeconds * getDouble(GLOBAL_COOLDOWN_MULTIPLIER, 1.0D));
    }

    /**
     * 应用全局技能冷却倍率（tick）。
     */
    public static long scaleCooldownTicks(long baseTicks) {
        if (baseTicks <= 0L) {
            return 0L;
        }
        return Math.max(1L, Math.round(baseTicks * getDouble(GLOBAL_COOLDOWN_MULTIPLIER, 1.0D)));
    }

    /**
     * 应用全局效果持续时间倍率（tick）。
     */
    public static int scaleDurationTicks(int baseTicks) {
        if (baseTicks <= 0) {
            return 0;
        }
        return Math.max(1, (int) Math.round(baseTicks * getDouble(GLOBAL_DURATION_MULTIPLIER, 1.0D)));
    }

    /**
     * 应用全局作用范围倍率（格）。
     */
    public static double scaleRadius(double baseRadius) {
        return Math.max(0.5D, baseRadius * getDouble(GLOBAL_RADIUS_MULTIPLIER, 1.0D));
    }

    /**
     * 获取指定 Boss 的当前配置掉率。
     */
    public static double getDropChance(String bossId) {
        ForgeConfigSpec.DoubleValue value = BOSS_DROP_CHANCES.get(bossId);
        return value == null ? 0.0D : getDouble(value, 1.0D);
    }
}
