package com.hp.relicslmcompat.item.relics;

import com.hp.relicslmcompat.RLMConfig;
import com.hp.relicslmcompat.RelicsLMCompat;
import com.hp.relicslmcompat.init.RLMItems;
import com.hp.relicslmcompat.item.base.RLMRelicItem;
import com.hp.relicslmcompat.util.RLMCompatEffects;
import it.hurts.sskirillss.relics.api.relics.AbilityMetricTemplate;
import it.hurts.sskirillss.relics.api.relics.AbilityStatisticTemplate;
import it.hurts.sskirillss.relics.api.relics.RelicTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.AbilitiesTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.AbilityTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.ExperienceSourcesTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.activation.AbilityActivationContext;
import it.hurts.sskirillss.relics.api.relics.abilities.activation.AbilityActivationStage;
import it.hurts.sskirillss.relics.api.relics.abilities.activation.AbilityActivationType;
import it.hurts.sskirillss.relics.api.relics.abilities.stats.AbilityStatTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.stats.StatStackingType;
import it.hurts.sskirillss.relics.api.relics.abilities.targeting.AbilityTargetingTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.targeting.SelectorType;
import it.hurts.sskirillss.relics.api.relics.data.AbilityData;
import it.hurts.sskirillss.relics.init.RelicsScalingModels;
import it.hurts.sskirillss.relics.items.relics.base.data.leveling.LevelingTemplate;
import it.hurts.sskirillss.relics.items.relics.base.data.research.ResearchTemplate;
import it.hurts.sskirillss.relics.utils.MathUtils;
import it.hurts.sskirillss.relics.utils.RelicStacks;
import it.hurts.sskirillss.relics.utils.TargetingUtils;
import net.miauczel.legendary_monsters.effect.ModEffects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import top.theillusivec4.curios.api.SlotContext;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * 永冻霜心（霜冻傀儡专属遗物，necklace）。
 * 一技能（永冻护体，ID 保留 glacial_buildup）：主动为自身施加 1 级冻结效果持续 30 秒；受击时每级冻结降低一定比例伤害并使冻结等级 +1；品阶 2 起可在细雪上行走（类似皮革靴子）。
 * 二技能（霜蚀凋零，ID 保留 frost_spikes）：攻击使目标最大生命值减少 1%（可叠加至上限），冷却 2 秒；品阶 4 起冷却缩减为 1 秒。
 */
public class PermafrostHeartItem extends RLMRelicItem {
    public static final String ABILITY_GLACIAL_BUILDUP = "glacial_buildup";
    public static final String ABILITY_FROST_SPIKES = "frost_spikes";

    private static final int FREEZE_BUFF_DURATION_TICKS = 600;
    private static final int MAX_FREEZE_AMPLIFIER = 9;
    private static final double MAX_DAMAGE_REDUCTION = 0.80D;

    private static final ResourceLocation MAX_HP_SHRED_ATTR = RelicsLMCompat.id("permafrost_heart/max_hp_shred");
    private static final double HP_SHRED_PER_HIT = 0.01D;
    private static final long BASE_SHRED_COOLDOWN_TICKS = 40L;
    private static final long RANK4_SHRED_COOLDOWN_TICKS = 20L;

    @Override
    public RelicTemplate constructDefaultRelicTemplate() {
        return RelicTemplate.builder()
                .abilities(AbilitiesTemplate.builder()
                        .ability(AbilityTemplate.builder(ABILITY_GLACIAL_BUILDUP)
                                .active(AbilityActivationType.INSTANTANEOUS)
                                .rankModifier(2, "brittle_armor")
                                .stat(AbilityStatTemplate.builder("reduction_per_level")
                                        .stacking(StatStackingType.BEST)
                                        .thresholdValue(0.02D, 0.25D)
                                        .initialValue(0.05D, 0.08D)
                                        .targetValue(RelicsScalingModels.LOGARITHMIC.get(), 0.12D)
                                        .formatValue(v -> (int) MathUtils.round(v * 100D, 0))
                                        .build())
                                .stat(AbilityStatTemplate.builder("cooldown")
                                        .stacking(StatStackingType.PARALLEL)
                                        .thresholdValue(10D, 90D)
                                        .initialValue(45.0D, 40.0D)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 30.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .experienceSources(ExperienceSourcesTemplate.builder()
                                        .source("chill_hit")
                                        .source("glacial_shatter")
                                        .build())
                                .statistic(AbilityStatisticTemplate.builder()
                                        .metric(AbilityMetricTemplate.builder("enemies_frozen")
                                                .formatValue(v -> String.valueOf(v.intValue()))
                                                .build())
                                        .metric(AbilityMetricTemplate.builder("shatter_damage")
                                                .formatValue(v -> String.valueOf(MathUtils.round(v, 1)))
                                                .build())
                                        .build())
                                .research(ResearchTemplate.builder()
                                        .star(0, 11, 3).star(1, 11, 15).star(2, 11, 27)
                                        .star(3, 3, 9).star(4, 19, 9).star(5, 3, 21).star(6, 19, 21)
                                        .link(0, 1).link(1, 2).link(3, 1).link(4, 1).link(5, 1).link(6, 1)
                                        .build())
                                .build())
                        .ability(AbilityTemplate.builder(ABILITY_FROST_SPIKES)
                                .requiredLevel(3)
                                .rankModifier(4, "frost_nova")
                                .targeting(AbilityTargetingTemplate.builder()
                                        .selector(SelectorType.HARMFUL)
                                        .build())
                                .stat(AbilityStatTemplate.builder("max_reduction")
                                        .stacking(StatStackingType.BEST)
                                        .thresholdValue(0.05D, 0.60D)
                                        .initialValue(0.15D, 0.25D)
                                        .targetValue(RelicsScalingModels.LOGARITHMIC.get(), 0.50D)
                                        .formatValue(v -> (int) MathUtils.round(v * 100D, 0))
                                        .build())
                                .experienceSources(ExperienceSourcesTemplate.builder()
                                        .source("spike_retaliate")
                                        .build())
                                .statistic(AbilityStatisticTemplate.builder()
                                        .metric(AbilityMetricTemplate.builder("damage_blocked")
                                                .formatValue(v -> String.valueOf(MathUtils.round(v, 1)))
                                                .build())
                                        .metric(AbilityMetricTemplate.builder("spikes_fired")
                                                .formatValue(v -> String.valueOf(v.intValue()))
                                                .build())
                                        .build())
                                .research(ResearchTemplate.builder()
                                        .star(0, 11, 4).star(1, 18, 11).star(2, 18, 20).star(3, 11, 27)
                                        .star(4, 4, 20).star(5, 4, 11)
                                        .link(0, 1).link(1, 2).link(2, 3).link(3, 4).link(4, 5).link(5, 0)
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
    public boolean canWalkOnPowderedSnow(SlotContext slotContext, ItemStack stack) {
        LivingEntity entity = slotContext.entity();
        if (entity == null) {
            return false;
        }
        AbilityData ability = getRelicData(entity, stack).getAbilitiesData().getAbilityData(ABILITY_GLACIAL_BUILDUP);
        return ability != null
                && ability.isAvailable()
                && ability.getRankModifierData("brittle_armor").isEnabled();
    }

    @Override
    public void activateAbility(AbilityActivationContext context) {
        if (!ABILITY_GLACIAL_BUILDUP.equals(context.abilityData().getId()) || context.stage() != AbilityActivationStage.START) {
            return;
        }
        Player player = context.player();
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        AbilityData ability = context.abilityData();
        setAbilityCooldownSeconds(ability, ability.getStatData("cooldown").getValue());

        // 为佩戴者施加 1 级（amplifier = 0）冰冻 buff，时长读取配置
        int freezeDuration = RLMConfig.scaleDurationTicks(RLMConfig.getInt(RLMConfig.PERMAFROST_FREEZE_DURATION_TICKS, FREEZE_BUFF_DURATION_TICKS));
        player.addEffect(new MobEffectInstance(ModEffects.FREEZE, freezeDuration, 0, false, true, true));
        RLMCompatEffects.spawnRingParticles(level, player.position().add(0.0D, 0.8D, 0.0D), 1.2D, 18, ParticleTypes.SNOWFLAKE);
        level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 0.85F, 1.2F);
        getRelicData(player, context.stack()).getLevelingData().addExperience(ABILITY_GLACIAL_BUILDUP, "glacial_shatter", 4.0D);
    }

    @EventBusSubscriber(modid = RelicsLMCompat.MOD_ID)
    public static class Events {
        private static final Map<LivingEntity, Long> LAST_SHRED_TICK = new WeakHashMap<>();

        @SubscribeEvent
        public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
            LivingEntity victim = event.getEntity();
            if (victim.level().isClientSide()
                    || event.getAmount() <= 0.0F
                    || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                return;
            }

            MobEffectInstance freeze = victim.getEffect(ModEffects.FREEZE);
            if (freeze == null) {
                return;
            }

            for (var entry : RelicStacks.of(victim, RLMItems.PERMAFROST_HEART.get(), ABILITY_GLACIAL_BUILDUP)) {
                int freezeLevel = freeze.getAmplifier() + 1;
                double perLevel = entry.stat("reduction_per_level");
                double maxReduction = RLMConfig.getDouble(RLMConfig.PERMAFROST_MAX_DAMAGE_REDUCTION, MAX_DAMAGE_REDUCTION);
                int maxAmp = RLMConfig.getInt(RLMConfig.PERMAFROST_MAX_FREEZE_AMPLIFIER, MAX_FREEZE_AMPLIFIER);
                double totalReduction = Math.min(maxReduction, freezeLevel * perLevel);
                float blocked = (float) (event.getAmount() * totalReduction);
                if (blocked > 0.0F) {
                    event.setAmount(Math.max(0.0F, event.getAmount() - blocked));
                    entry.addMetric("shatter_damage", blocked);
                }
                entry.addMetric("enemies_frozen", 1.0D);
                entry.addExperience("chill_hit", Math.min(6.0D, 1.0D + blocked * 0.4D));

                // 排除无来源的环境冻伤以防自触发无限叠层；其余受击均使冰冻等级 +1（保留原剩余时长）
                boolean selfEnvFreeze = event.getSource().is(DamageTypeTags.IS_FREEZING) && event.getSource().getEntity() == null;
                if (!selfEnvFreeze && freeze.getAmplifier() < maxAmp) {
                    MobEffectInstance upgraded = new MobEffectInstance(
                            ModEffects.FREEZE,
                            freeze.getDuration(),
                            freeze.getAmplifier() + 1,
                            freeze.isAmbient(),
                            freeze.isVisible(),
                            freeze.showIcon()
                    );
                    victim.addEffect(upgraded);
                }
                break;
            }
        }

        @SubscribeEvent
        public static void onLivingDamagePost(LivingDamageEvent.Post event) {
            LivingEntity target = event.getEntity();
            if (!(target.level() instanceof ServerLevel level)
                    || event.getNewDamage() <= 0.0F
                    || !target.isAlive()) {
                return;
            }
            if (!(event.getSource().getEntity() instanceof LivingEntity attacker) || attacker == target) {
                return;
            }

            for (var entry : RelicStacks.of(attacker, RLMItems.PERMAFROST_HEART.get(), ABILITY_FROST_SPIKES)) {
                if (!TargetingUtils.canHarm(attacker, target, entry.ability())) {
                    continue;
                }

                long now = level.getGameTime();
                long baseCd = entry.rank("frost_nova")
                        ? RLMConfig.getInt(RLMConfig.PERMAFROST_RANK4_SHRED_COOLDOWN_TICKS, (int) RANK4_SHRED_COOLDOWN_TICKS)
                        : RLMConfig.getInt(RLMConfig.PERMAFROST_BASE_SHRED_COOLDOWN_TICKS, (int) BASE_SHRED_COOLDOWN_TICKS);
                long cdTicks = RLMConfig.scaleCooldownTicks(baseCd);
                Long last = LAST_SHRED_TICK.get(attacker);
                if (last != null && now - last < cdTicks) {
                    break;
                }

                AttributeInstance maxHpAttr = target.getAttribute(Attributes.MAX_HEALTH);
                if (maxHpAttr == null) {
                    break;
                }

                double hardCap = RLMConfig.getDouble(RLMConfig.PERMAFROST_MAX_HP_SHRED_CAP, 0.60D);
                double shredPerHit = RLMConfig.getDouble(RLMConfig.PERMAFROST_HP_SHRED_PER_HIT, HP_SHRED_PER_HIT);
                double maxCap = Math.max(0.05D, Math.min(hardCap, entry.stat("max_reduction")));
                AttributeModifier existing = maxHpAttr.getModifier(MAX_HP_SHRED_ATTR);
                double currentShred = existing == null ? 0.0D : Math.max(0.0D, -existing.amount());
                double nextShred = Math.min(maxCap, currentShred + shredPerHit);
                if (nextShred <= currentShred + 1.0E-6D) {
                    break;
                }

                float beforeMax = target.getMaxHealth();
                maxHpAttr.addOrReplacePermanentModifier(new AttributeModifier(
                        MAX_HP_SHRED_ATTR,
                        -nextShred,
                        AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
                ));
                float afterMax = target.getMaxHealth();
                if (target.getHealth() > afterMax) {
                    target.setHealth(afterMax);
                }

                LAST_SHRED_TICK.put(attacker, now);
                double lostMax = Math.max(0.0D, beforeMax - afterMax);
                entry.addMetric("spikes_fired", 1.0D);
                if (lostMax > 0.0D) {
                    entry.addMetric("damage_blocked", lostMax);
                }
                entry.addExperience("spike_retaliate", 3.0D);
                level.sendParticles(ParticleTypes.SNOWFLAKE, target.getX(), target.getY() + target.getBbHeight() * 0.6D, target.getZ(), 6, 0.3D, 0.3D, 0.3D, 0.02D);
                break;
            }
        }
    }
}
