package com.hp.relicslmcompat;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 模组通用配置，控制 Boss 专属遗物掉落开关、玩家击杀判定与逐 Boss 掉率。
 */
public final class RLMConfig {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.BooleanValue ENABLE_BOSS_DROPS;
    public static final ForgeConfigSpec.BooleanValue REQUIRE_PLAYER_KILL;
    private static final Map<String, ForgeConfigSpec.DoubleValue> BOSS_DROP_CHANCES = new LinkedHashMap<>();

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();

        builder.comment("Boss 遗物掉落全局配置 / Global settings for boss relic drops").push("boss_drops");
        ENABLE_BOSS_DROPS = builder
                .comment("是否启用传奇怪物 Boss 掉落专属遗物 / Enable exclusive relic drops from Legendary Monsters bosses")
                .define("enableBossDrops", true);
        REQUIRE_PLAYER_KILL = builder
                .comment("是否仅在玩家击杀（含驯服生物/玩家间接伤害）时掉落专属遗物 / Require player kill to drop boss relics")
                .define("requirePlayerKill", true);

        builder.comment("各 Boss 专属遗物掉落概率（0.0 ~ 1.0，默认 1.0 必掉） / Drop chance per boss (0.0 ~ 1.0)").push("chances");
        registerBossChance(builder, "cloud_golem", "云筑魔像 -> 积云风核 / Cloud Golem -> Cumulus Core");
        registerBossChance(builder, "frostbitten_golem", "霜冻傀儡 -> 永冻霜心 / Frostbitten Golem -> Permafrost Heart");
        registerBossChance(builder, "ancient_guardian", "荒古守卫者 -> 渊海铁锚坠 / Ancient Guardian -> Abyssal Anchor Pendant");
        registerBossChance(builder, "overgrown_colossus", "蔓生巨像 -> 自然之冠 / Overgrown Colossus -> Nature's Crown");
        registerBossChance(builder, "dune_sentinel", "沙丘哨兵 -> 流沙诅咒匣 / Dune Sentinel -> Sandstorm Censer");
        registerBossChance(builder, "skeletosaurus", "骸骨巨龙 -> 龙骨护腕 / Skeletosaurus -> Dragonbone Bracer");
        registerBossChance(builder, "lava_eater", "噬焰蜥 -> 吞焰胃囊 / Lava Eater -> Magma Maw Charm");
        registerBossChance(builder, "withered_abomination", "凋零恶煞 -> 怨骨肋笼 / Withered Abomination -> Withered Ribcage");
        registerBossChance(builder, "posessed_paladin", "堕落圣骑 -> 断剑勋章 / Possessed Paladin -> Broken Sword Medal");
        registerBossChance(builder, "shulker_mimic", "潜影拟态者 -> 拟态潜影壳 / Shulker Mimic -> Mimic Carapace");
        registerBossChance(builder, "endersent", "紫颂遣使 -> 紫颂折跃戒 / Endersent -> Chorus Blink Ring");
        registerBossChance(builder, "the_obliterator", "湮灭构造体 -> 湮灭奇点核心 / The Obliterator -> Obliteration Singularity");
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
     * 获取指定 Boss 的当前配置掉率。
     */
    public static double getDropChance(String bossId) {
        ForgeConfigSpec.DoubleValue value = BOSS_DROP_CHANCES.get(bossId);
        return value == null ? 0.0D : value.get();
    }
}
