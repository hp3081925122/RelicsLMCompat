package com.hp.relicslmcompat.item.relics;

import com.hp.relicslmcompat.RLMConfig;
import com.hp.relicslmcompat.RelicsLMCompat;
import com.hp.relicslmcompat.init.RLMItems;
import com.hp.relicslmcompat.item.base.RLMRelicItem;
import it.hurts.sskirillss.relics.api.relics.AbilityMetricTemplate;
import it.hurts.sskirillss.relics.api.relics.AbilityStatisticTemplate;
import it.hurts.sskirillss.relics.api.relics.RelicTemplate;
import it.hurts.sskirillss.relics.api.relics.VisibilityState;
import it.hurts.sskirillss.relics.api.relics.abilities.AbilitiesTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.AbilityTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.ExperienceSourceTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.ExperienceSourcesTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.stats.AbilityStatTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.stats.StatStackingType;
import it.hurts.sskirillss.relics.api.relics.abilities.targeting.AbilityTargetingTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.targeting.SelectorType;
import it.hurts.sskirillss.relics.init.RelicsScalingModels;
import it.hurts.sskirillss.relics.items.relics.base.data.leveling.LevelingTemplate;
import it.hurts.sskirillss.relics.items.relics.base.data.research.ResearchTemplate;
import it.hurts.sskirillss.relics.utils.EntityUtils;
import it.hurts.sskirillss.relics.utils.MathUtils;
import it.hurts.sskirillss.relics.utils.RelicStacks;
import it.hurts.sskirillss.relics.utils.ServerScheduler;
import it.hurts.sskirillss.relics.utils.TargetingUtils;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import top.theillusivec4.curios.api.SlotContext;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * 古藤生机冠（蔓生巨像专属遗物，head）。
 * 一技能（腐藤噬蚀，ID 保留 rooted_bloom）：根据敌方身上的负面效果数量提高伤害；品阶 2 起攻击有 30% 概率使敌方随机一个负面效果等级 +1，且升级后等级上限不超过敌方负面效果总数。
 * 二技能（生机净厄，ID 保留 thorn_echo）：缩短佩戴者自身受到的负面效果持续时间；品阶 4 起每次获得负面效果时恢复 5% 最大生命值。
 */
public class OvergrownCrownItem extends RLMRelicItem {
    public static final String ABILITY_ROOTED_BLOOM = "rooted_bloom";
    public static final String ABILITY_THORN_ECHO = "thorn_echo";

    // 旧版扎根护甲修饰符，用于穿脱时顺带清理历史存档可能残留的属性
    private static final ResourceLocation LEGACY_ROOT_ARMOR_ATTR = RelicsLMCompat.id("overgrown_crown/root_armor");

    private static final double DEBUFF_UPGRADE_CHANCE = 0.30D;
    private static final float RANK4_HEAL_RATIO = 0.05F;
    private static final long SAME_DEBUFF_HEAL_COOLDOWN_TICKS = 20L;

    @Override
    public RelicTemplate constructDefaultRelicTemplate() {
        return RelicTemplate.builder()
                .abilities(AbilitiesTemplate.builder()
                        .ability(AbilityTemplate.builder(ABILITY_ROOTED_BLOOM)
                                .rankModifier(2, "overgrowth_shield")
                                .targeting(AbilityTargetingTemplate.builder()
                                        .selector(SelectorType.HARMFUL)
                                        .build())
                                .stat(AbilityStatTemplate.builder("damage_bonus")
                                        .stacking(StatStackingType.ADDITIVE)
                                        .initialValue(0.06D, 0.10D)
                                        .targetValue(RelicsScalingModels.LOGARITHMIC.get(), 0.20D)
                                        .formatValue(v -> (int) MathUtils.round(v * 100D, 0))
                                        .build())
                                .experienceSources(ExperienceSourcesTemplate.builder()
                                        .source("rooting")
                                        .source(ExperienceSourceTemplate.builder("vine_lash")
                                                .rankModifierVisibilityState("overgrowth_shield", VisibilityState.OBFUSCATED)
                                                .build())
                                        .build())
                                .statistic(AbilityStatisticTemplate.builder()
                                        .metric(AbilityMetricTemplate.builder("heal_amount")
                                                .formatValue(v -> String.valueOf(MathUtils.round(v, 1)))
                                                .build())
                                        .metric(AbilityMetricTemplate.builder("root_time")
                                                .formatValue(v -> String.valueOf(v.intValue()))
                                                .rankModifierVisibilityState("overgrowth_shield", VisibilityState.OBFUSCATED)
                                                .build())
                                        .build())
                                .research(ResearchTemplate.builder()
                                        .star(0, 4, 8).star(1, 11, 4).star(2, 18, 8)
                                        .star(3, 5, 19).star(4, 11, 17).star(5, 17, 19).star(6, 11, 26)
                                        .link(0, 3).link(1, 4).link(2, 5).link(3, 4).link(4, 5).link(4, 6)
                                        .build())
                                .build())
                        .ability(AbilityTemplate.builder(ABILITY_THORN_ECHO)
                                .requiredLevel(3)
                                .rankModifier(4, "verdant_rebound")
                                .stat(AbilityStatTemplate.builder("duration_reduction")
                                        .stacking(StatStackingType.BEST)
                                        .thresholdValue(0.10D, 0.80D)
                                        .initialValue(0.20D, 0.30D)
                                        .targetValue(RelicsScalingModels.LOGARITHMIC.get(), 0.60D)
                                        .formatValue(v -> (int) MathUtils.round(v * 100D, 0))
                                        .build())
                                .experienceSources(ExperienceSourcesTemplate.builder()
                                        .source("thorn_reflect")
                                        .build())
                                .statistic(AbilityStatisticTemplate.builder()
                                        .metric(AbilityMetricTemplate.builder("damage_reflected")
                                                .formatValue(v -> MathUtils.formatTime(v.intValue()))
                                                .build())
                                        .build())
                                .research(ResearchTemplate.builder()
                                        .star(0, 11, 5).star(1, 4, 12).star(2, 18, 12).star(3, 6, 23).star(4, 16, 23)
                                        .link(0, 1).link(0, 2).link(1, 3).link(2, 4).link(1, 4).link(2, 3)
                                        .build())
                                .build())
                        .build())
                .leveling(LevelingTemplate.builder()
                        .initialCost(100)
                        .step(150)
                        .build())
                .build();
    }

    @Override
    public void onEquip(SlotContext slotContext, ItemStack prevStack, ItemStack stack) {
        super.onEquip(slotContext, prevStack, stack);
        if (slotContext.entity() != null && !slotContext.entity().level().isClientSide()) {
            EntityUtils.removeAttribute(slotContext.entity(), Attributes.ARMOR, AttributeModifier.Operation.ADD_VALUE, LEGACY_ROOT_ARMOR_ATTR);
        }
    }

    @Override
    public void onUnequip(SlotContext slotContext, ItemStack newStack, ItemStack stack) {
        super.onUnequip(slotContext, newStack, stack);
        if (slotContext.entity() != null && !slotContext.entity().level().isClientSide()) {
            EntityUtils.removeAttribute(slotContext.entity(), Attributes.ARMOR, AttributeModifier.Operation.ADD_VALUE, LEGACY_ROOT_ARMOR_ATTR);
        }
    }

    /**
     * 统计实体当前携带的负面效果（HARMFUL）总数。
     */
    private static int countHarmfulEffects(LivingEntity entity) {
        int count = 0;
        for (MobEffectInstance inst : entity.getActiveEffects()) {
            if (isHarmfulEffect(inst)) {
                count++;
            }
        }
        return count;
    }

    private static boolean isHarmfulEffect(MobEffectInstance instance) {
        return instance != null && instance.getEffect().value().getCategory() == MobEffectCategory.HARMFUL;
    }

    @EventBusSubscriber(modid = RelicsLMCompat.MOD_ID)
    public static class Events {
        // 按（实体 -> 负面效果 -> 上次回血时刻）节流，防止站在滞留药水或光环中每刻刷取 5% 回血
        private static final Map<LivingEntity, Map<Holder<MobEffect>, Long>> LAST_DEBUFF_HEAL_TICK = new WeakHashMap<>();

        @SubscribeEvent
        public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
            LivingEntity victim = event.getEntity();
            if (victim.level().isClientSide() || event.getAmount() <= 0.0F) {
                return;
            }
            if (!(event.getSource().getEntity() instanceof LivingEntity attacker) || attacker == victim) {
                return;
            }

            int debuffCount = countHarmfulEffects(victim);
            if (debuffCount <= 0) {
                return;
            }

            for (var entry : RelicStacks.of(attacker, RLMItems.OVERGROWN_CROWN.get(), ABILITY_ROOTED_BLOOM)) {
                if (!TargetingUtils.canHarm(attacker, victim, entry.ability())) {
                    continue;
                }
                double bonusRatio = debuffCount * entry.stackedStat("damage_bonus");
                float bonusDamage = (float) RLMConfig.scaleDamage(event.getAmount() * bonusRatio);
                if (bonusDamage > 0.0F) {
                    event.setAmount(event.getAmount() + bonusDamage);
                    entry.addMetric("heal_amount", bonusDamage);
                    entry.addExperience("rooting", Math.min(8.0D, 0.5D + bonusDamage * 0.25D));
                }
                break;
            }
        }

        @SubscribeEvent
        public static void onLivingDamagePost(LivingDamageEvent.Post event) {
            LivingEntity victim = event.getEntity();
            if (victim.level().isClientSide() || event.getNewDamage() <= 0.0F || !victim.isAlive()) {
                return;
            }
            if (!(event.getSource().getEntity() instanceof LivingEntity attacker) || attacker == victim) {
                return;
            }

            for (var entry : RelicStacks.of(attacker, RLMItems.OVERGROWN_CROWN.get(), ABILITY_ROOTED_BLOOM)) {
                if (!entry.rank("overgrowth_shield") || !TargetingUtils.canHarm(attacker, victim, entry.ability())) {
                    continue;
                }

                List<MobEffectInstance> harmfulEffects = new ArrayList<>();
                for (MobEffectInstance inst : victim.getActiveEffects()) {
                    if (isHarmfulEffect(inst)) {
                        harmfulEffects.add(inst);
                    }
                }
                int totalDebuffs = harmfulEffects.size();
                // 效果显示等级 = amplifier + 1，上限不超过敌方负面效果总数（即升级后 amplifier <= totalDebuffs - 1）
                double upgradeChance = RLMConfig.getDouble(RLMConfig.OVERGROWN_DEBUFF_UPGRADE_CHANCE, DEBUFF_UPGRADE_CHANCE);
                if (totalDebuffs <= 1 || attacker.getRandom().nextDouble() >= upgradeChance) {
                    break;
                }

                int maxAmplifier = Math.min(MobEffectInstance.MAX_AMPLIFIER, totalDebuffs - 1);
                List<MobEffectInstance> upgradeable = new ArrayList<>();
                for (MobEffectInstance inst : harmfulEffects) {
                    if (!inst.getEffect().value().isInstantenous() && inst.getAmplifier() < maxAmplifier) {
                        upgradeable.add(inst);
                    }
                }
                if (upgradeable.isEmpty()) {
                    break;
                }

                MobEffectInstance chosen = upgradeable.get(attacker.getRandom().nextInt(upgradeable.size()));
                MobEffectInstance upgraded = new MobEffectInstance(
                        chosen.getEffect(),
                        chosen.getDuration(),
                        chosen.getAmplifier() + 1,
                        chosen.isAmbient(),
                        chosen.isVisible(),
                        chosen.showIcon()
                );
                if (victim.addEffect(upgraded, attacker)) {
                    entry.addMetric("root_time", 1.0D);
                    entry.addExperience("vine_lash", 3.0D);
                }
                break;
            }
        }

        @SubscribeEvent
        public static void onMobEffectAdded(MobEffectEvent.Added event) {
            LivingEntity entity = event.getEntity();
            if (!(entity.level() instanceof ServerLevel level)) {
                return;
            }
            MobEffectInstance incoming = event.getEffectInstance();
            if (!isHarmfulEffect(incoming)) {
                return;
            }
            MobEffectInstance oldEffect = event.getOldEffectInstance();

            for (var entry : RelicStacks.of(entity, RLMItems.OVERGROWN_CROWN.get(), ABILITY_THORN_ECHO)) {
                // 1) 缩短非无限持续时间的负面效果持续时长
                if (!incoming.isInfiniteDuration() && incoming.getDuration() > 2) {
                    double maxDurReduction = RLMConfig.getDouble(RLMConfig.OVERGROWN_MAX_DURATION_REDUCTION, 0.80D);
                    double reduction = Math.max(0.0D, Math.min(maxDurReduction, entry.stat("duration_reduction")));
                    int reducedDuration = Math.max(1, (int) Math.round(incoming.getDuration() * (1.0D - reduction)));
                    // 若已有同种负面效果且剩余时长已高于本次缩减后时长，则不低于原剩余时长
                    int targetDuration = oldEffect != null && !oldEffect.isInfiniteDuration()
                            ? Math.max(oldEffect.getDuration(), reducedDuration)
                            : reducedDuration;
                    int savedTicks = Math.max(0, incoming.getDuration() - targetDuration);

                    if (savedTicks > 0) {
                        Holder<MobEffect> effectHolder = incoming.getEffect();
                        Entity effectSource = event.getEffectSource();
                        int scheduledDuration = Math.max(1, targetDuration - 1);
                        // MobEffectEvent.Added 触发时尚未写入 activeEffects，延迟 1 tick 使用 forceAddEffect 覆写且不重复触发本事件
                        ServerScheduler.schedule(1, () -> {
                            if (!entity.isAlive() || entity.level() != level) {
                                return;
                            }
                            MobEffectInstance active = entity.getEffect(effectHolder);
                            if (active == null || active.isInfiniteDuration() || active.getDuration() <= scheduledDuration) {
                                return;
                            }
                            MobEffectInstance shortened = new MobEffectInstance(
                                    effectHolder,
                                    scheduledDuration,
                                    active.getAmplifier(),
                                    active.isAmbient(),
                                    active.isVisible(),
                                    active.showIcon()
                            );
                            entity.forceAddEffect(shortened, effectSource);
                        });

                        double savedSeconds = savedTicks / 20.0D;
                        entry.addMetric("damage_reflected", savedSeconds);
                        entry.addExperience("thorn_reflect", Math.min(6.0D, 0.5D + savedSeconds * 0.4D));
                    }
                }

                // 2) 品阶 4：每次获得负面效果时恢复一定比例最大生命值
                if (entry.rank("verdant_rebound") && shouldTriggerDebuffHeal(entity, incoming, oldEffect, level.getGameTime())) {
                    float healAmount = entity.getMaxHealth() * (float) RLMConfig.getDouble(RLMConfig.OVERGROWN_RANK4_HEAL_RATIO, RANK4_HEAL_RATIO);
                    if (healAmount > 0.0F) {
                        entity.heal(healAmount);
                    }
                }
                break;
            }
        }

        private static boolean shouldTriggerDebuffHeal(LivingEntity entity, MobEffectInstance incoming,
                                                       MobEffectInstance oldEffect, long now) {
            boolean isNewOrMeaningfulRefresh = oldEffect == null
                    || incoming.getAmplifier() > oldEffect.getAmplifier()
                    || (!incoming.isInfiniteDuration() && !oldEffect.isInfiniteDuration()
                    && incoming.getDuration() > oldEffect.getDuration() + 20);
            if (!isNewOrMeaningfulRefresh) {
                return false;
            }
            Map<Holder<MobEffect>, Long> perEffect = LAST_DEBUFF_HEAL_TICK.computeIfAbsent(entity, k -> new HashMap<>());
            Holder<MobEffect> holder = incoming.getEffect();
            Long last = perEffect.get(holder);
            long healCd = RLMConfig.scaleCooldownTicks(RLMConfig.getInt(RLMConfig.OVERGROWN_SAME_DEBUFF_HEAL_COOLDOWN_TICKS, (int) SAME_DEBUFF_HEAL_COOLDOWN_TICKS));
            if (last != null && now - last < healCd) {
                return false;
            }
            perEffect.put(holder, now);
            return true;
        }
    }
}
