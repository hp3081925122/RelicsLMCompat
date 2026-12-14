package com.hp.relicslmcompat.item.relics;

import com.hp.relicslmcompat.RLMConfig;
import com.hp.relicslmcompat.RelicsLMCompat;
import com.hp.relicslmcompat.init.RLMItems;
import com.hp.relicslmcompat.item.base.RLMRelicItem;
import com.hp.relicslmcompat.util.RLMRelicHelper;
import com.hp.relicslmcompat.util.RLMServerScheduler;
import it.hurts.sskirillss.relics.items.relics.base.data.RelicData;
import it.hurts.sskirillss.relics.items.relics.base.data.leveling.AbilitiesData;
import it.hurts.sskirillss.relics.items.relics.base.data.leveling.AbilityData;
import it.hurts.sskirillss.relics.items.relics.base.data.leveling.LevelingData;
import it.hurts.sskirillss.relics.items.relics.base.data.leveling.StatData;
import it.hurts.sskirillss.relics.items.relics.base.data.leveling.misc.UpgradeOperation;
import it.hurts.sskirillss.relics.utils.MathUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * 自然之冠（蔓生巨像专属遗物，head）。
 * 一技能（腐藤噬蚀，ID 保留 rooted_bloom）：根据敌方身上的负面效果数量提高伤害；品阶 2（4 级）攻击有 30% 概率使敌方随机 1 个负面效果等级 +1，且升级后等级上限不超过敌方负面效果总数。
 * 二技能（生机净厄，ID 保留 thorn_echo）：缩短佩戴者自身受到的负面效果持续时间；品阶 4（8 级）每次获得负面效果时恢复 5% 最大生命值。
 */
public class OvergrownCrownItem extends RLMRelicItem {
    public static final String ABILITY_ROOTED_BLOOM = "rooted_bloom";
    public static final String ABILITY_THORN_ECHO = "thorn_echo";

    private static final double DEBUFF_UPGRADE_CHANCE = 0.30D;
    private static final float RANK4_HEAL_RATIO = 0.05F;
    private static final long SAME_DEBUFF_HEAL_COOLDOWN_TICKS = 20L;
    private static final int MAX_AMPLIFIER = 127;

    @Override
    public RelicData constructDefaultRelicData() {
        return RelicData.builder()
                .abilities(AbilitiesData.builder()
                        .ability(AbilityData.builder(ABILITY_ROOTED_BLOOM)
                                .maxLevel(10)
                                .stat(StatData.builder("damage_bonus")
                                        .initialValue(0.06D, 0.10D)
                                        .upgradeModifier(UpgradeOperation.ADD, 0.012D)
                                        .thresholdValue(0.05D, 0.30D)
                                        .formatValue(v -> (int) MathUtils.round(v * 100.0D, 0))
                                        .build())
                                .build())
                        .ability(AbilityData.builder(ABILITY_THORN_ECHO)
                                .requiredLevel(3)
                                .maxLevel(10)
                                .stat(StatData.builder("duration_reduction")
                                        .initialValue(0.20D, 0.30D)
                                        .upgradeModifier(UpgradeOperation.ADD, 0.035D)
                                        .thresholdValue(0.10D, 0.80D)
                                        .formatValue(v -> (int) MathUtils.round(v * 100.0D, 0))
                                        .build())
                                .build())
                        .build())
                .leveling(LevelingData.builder()
                        .initialCost(100)
                        .maxLevel(20)
                        .step(150)
                        .build())
                .build();
    }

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
        return instance != null && instance.getEffect().getCategory() == MobEffectCategory.HARMFUL;
    }

    @Mod.EventBusSubscriber(modid = RelicsLMCompat.MOD_ID)
    public static class OvergrownCrownEvents {
        private static final Map<LivingEntity, Map<MobEffect, Long>> LAST_DEBUFF_HEAL_TICK = new WeakHashMap<>();

        @SubscribeEvent
        public static void onLivingHurt(LivingHurtEvent event) {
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

            for (var entry : RLMRelicHelper.findEquipped(attacker, RLMItems.OVERGROWN_CROWN.get(), ABILITY_ROOTED_BLOOM)) {
                if (!RLMRelicHelper.canHarm(attacker, victim)) {
                    continue;
                }
                double bonusRatio = debuffCount * entry.stat("damage_bonus");
                float bonusDamage = (float) RLMConfig.scaleDamage(event.getAmount() * bonusRatio);
                if (bonusDamage > 0.0F) {
                    event.setAmount(event.getAmount() + bonusDamage);
                    entry.addExperience(attacker, Math.min(8.0D, 0.5D + bonusDamage * 0.25D));
                }
                break;
            }
        }

        @SubscribeEvent(priority = EventPriority.LOW)
        public static void onLivingDamage(LivingDamageEvent event) {
            if (event.isCanceled() || event.getAmount() <= 0.0F) {
                return;
            }
            LivingEntity victim = event.getEntity();
            if (victim.level().isClientSide() || !victim.isAlive()) {
                return;
            }
            if (!(event.getSource().getEntity() instanceof LivingEntity attacker) || attacker == victim) {
                return;
            }

            for (var entry : RLMRelicHelper.findEquipped(attacker, RLMItems.OVERGROWN_CROWN.get(), ABILITY_ROOTED_BLOOM)) {
                if (!entry.rank(2) || !RLMRelicHelper.canHarm(attacker, victim)) {
                    continue;
                }

                List<MobEffectInstance> harmfulEffects = new ArrayList<>();
                for (MobEffectInstance inst : victim.getActiveEffects()) {
                    if (isHarmfulEffect(inst)) {
                        harmfulEffects.add(inst);
                    }
                }
                int totalDebuffs = harmfulEffects.size();
                double upgradeChance = RLMConfig.getDouble(RLMConfig.OVERGROWN_DEBUFF_UPGRADE_CHANCE, DEBUFF_UPGRADE_CHANCE);
                if (totalDebuffs <= 1 || attacker.getRandom().nextDouble() >= upgradeChance) {
                    break;
                }

                int maxAmplifier = Math.min(MAX_AMPLIFIER, totalDebuffs - 1);
                List<MobEffectInstance> upgradeable = new ArrayList<>();
                for (MobEffectInstance inst : harmfulEffects) {
                    if (!inst.getEffect().isInstantenous() && inst.getAmplifier() < maxAmplifier) {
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
                    entry.addExperience(attacker, 3.0D);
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

            for (var entry : RLMRelicHelper.findEquipped(entity, RLMItems.OVERGROWN_CROWN.get(), ABILITY_THORN_ECHO)) {
                // 1) 缩短非无限持续时间的负面效果持续时长
                if (!incoming.isInfiniteDuration() && incoming.getDuration() > 2) {
                    double maxDurReduction = RLMConfig.getDouble(RLMConfig.OVERGROWN_MAX_DURATION_REDUCTION, 0.80D);
                    double reduction = Math.max(0.0D, Math.min(maxDurReduction, entry.stat("duration_reduction")));
                    int reducedDuration = Math.max(1, (int) Math.round(incoming.getDuration() * (1.0D - reduction)));
                    int targetDuration = oldEffect != null && !oldEffect.isInfiniteDuration()
                            ? Math.max(oldEffect.getDuration(), reducedDuration)
                            : reducedDuration;
                    int savedTicks = Math.max(0, incoming.getDuration() - targetDuration);

                    if (savedTicks > 0) {
                        MobEffect effect = incoming.getEffect();
                        Entity effectSource = event.getEffectSource();
                        int scheduledDuration = Math.max(1, targetDuration - 1);
                        RLMServerScheduler.schedule(1, () -> {
                            if (!entity.isAlive() || entity.level() != level) {
                                return;
                            }
                            MobEffectInstance active = entity.getEffect(effect);
                            if (active == null || active.isInfiniteDuration() || active.getDuration() <= scheduledDuration) {
                                return;
                            }
                            MobEffectInstance shortened = new MobEffectInstance(
                                    effect,
                                    scheduledDuration,
                                    active.getAmplifier(),
                                    active.isAmbient(),
                                    active.isVisible(),
                                    active.showIcon()
                            );
                            entity.forceAddEffect(shortened, effectSource);
                        });

                        double savedSeconds = savedTicks / 20.0D;
                        entry.addExperience(entity, Math.min(6.0D, 0.5D + savedSeconds * 0.4D));
                    }
                }

                // 2) 品阶 4（8 级）：每次获得负面效果时恢复一定比例最大生命值
                if (entry.rank(4) && shouldTriggerDebuffHeal(entity, incoming, oldEffect, level.getGameTime())) {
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
            Map<MobEffect, Long> perEffect = LAST_DEBUFF_HEAL_TICK.computeIfAbsent(entity, k -> new HashMap<>());
            MobEffect effect = incoming.getEffect();
            Long last = perEffect.get(effect);
            long healCd = RLMConfig.scaleCooldownTicks(RLMConfig.getInt(RLMConfig.OVERGROWN_SAME_DEBUFF_HEAL_COOLDOWN_TICKS, (int) SAME_DEBUFF_HEAL_COOLDOWN_TICKS));
            if (last != null && now - last < healCd) {
                return false;
            }
            perEffect.put(effect, now);
            return true;
        }
    }
}
