package com.hp.relicslmcompat.item.relics;

import com.hp.relicslmcompat.RLMConfig;
import com.hp.relicslmcompat.RelicsLMCompat;
import com.hp.relicslmcompat.init.RLMItems;
import com.hp.relicslmcompat.item.base.RLMRelicItem;
import com.hp.relicslmcompat.util.RLMCompatEffects;
import it.hurts.sskirillss.relics.api.relics.AbilityMetricTemplate;
import it.hurts.sskirillss.relics.api.relics.AbilityStatisticTemplate;
import it.hurts.sskirillss.relics.api.relics.RelicTemplate;
import it.hurts.sskirillss.relics.api.relics.VisibilityState;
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
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import top.theillusivec4.curios.api.SlotContext;

import java.util.List;

/**
 * 拟态潜影壳（潜影拟态者专属遗物，back）。
 * 技能 1：缩壳拟态（潜行闭合潜影壳获得高额减伤与弹射物弹返；静止 2 秒降低怪物仇恨；Rank 2 受击释放重力反噬脉冲）。
 * 技能 2：失重召聚（主动瞬发将周围生物传送至自身位置并施加漂浮效果；Rank 4 攻击漂浮目标额外提高 15% 易伤）。
 */
public class MimicCarapaceItem extends RLMRelicItem {
    public static final String ABILITY_SHELL_GUARD = "shell_guard";
    public static final String ABILITY_LEVITATION_VOLLEY = "levitation_volley";

    @Override
    public RelicTemplate constructDefaultRelicTemplate() {
        return RelicTemplate.builder()
                .abilities(AbilitiesTemplate.builder()
                        .ability(AbilityTemplate.builder(ABILITY_SHELL_GUARD)
                                .rankModifier(2, "gravity_repulse")
                                .targeting(AbilityTargetingTemplate.builder()
                                        .selector(SelectorType.HARMFUL)
                                        .build())
                                .stat(AbilityStatTemplate.builder("reduction")
                                        .stacking(StatStackingType.BEST)
                                        .thresholdValue(0.15D, 0.78D)
                                        .initialValue(0.30D, 0.45D)
                                        .targetValue(RelicsScalingModels.LOGARITHMIC.get(), 0.70D)
                                        .formatValue(v -> (int) MathUtils.round(v * 100D, 0))
                                        .build())
                                .stat(AbilityStatTemplate.builder("deflect_chance")
                                        .stacking(StatStackingType.BEST)
                                        .thresholdValue(0.1D, 1.0D)
                                        .initialValue(0.35D, 0.55D)
                                        .targetValue(RelicsScalingModels.LOGARITHMIC.get(), 0.90D)
                                        .formatValue(v -> (int) MathUtils.round(v * 100D, 0))
                                        .build())
                                .experienceSources(ExperienceSourcesTemplate.builder()
                                        .source("shell_block")
                                        .build())
                                .statistic(AbilityStatisticTemplate.builder()
                                        .metric(AbilityMetricTemplate.builder("damage_mitigated")
                                                .formatValue(v -> String.valueOf(MathUtils.round(v, 1)))
                                                .build())
                                        .metric(AbilityMetricTemplate.builder("projectiles_deflected")
                                                .formatValue(v -> String.valueOf(v.intValue()))
                                                .build())
                                        .build())
                                .research(ResearchTemplate.builder()
                                        .star(0, 4, 8).star(1, 18, 8).star(2, 4, 22).star(3, 18, 22)
                                        .star(4, 11, 15)
                                        .link(0, 1).link(1, 3).link(3, 2).link(2, 0).link(0, 4).link(1, 4).link(2, 4).link(3, 4)
                                        .build())
                                .build())
                        .ability(AbilityTemplate.builder(ABILITY_LEVITATION_VOLLEY)
                                .requiredLevel(3)
                                .active(AbilityActivationType.INSTANTANEOUS)
                                .rankModifier(4, "weightless_shatter")
                                .targeting(AbilityTargetingTemplate.builder()
                                        .selector(SelectorType.HARMFUL)
                                        .build())
                                .stat(AbilityStatTemplate.builder("radius")
                                        .stacking(StatStackingType.BEST)
                                        .initialValue(6.0D, 9.0D)
                                        .targetValue(RelicsScalingModels.LOGARITHMIC.get(), 16.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .stat(AbilityStatTemplate.builder("levitation_duration")
                                        .stacking(StatStackingType.BEST)
                                        .initialValue(3.0D, 4.5D)
                                        .targetValue(RelicsScalingModels.LOGARITHMIC.get(), 8.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .stat(AbilityStatTemplate.builder("cooldown")
                                        .stacking(StatStackingType.PARALLEL)
                                        .thresholdValue(2.5D, 25D)
                                        .initialValue(14D, 10D)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 4.5D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .experienceSources(ExperienceSourcesTemplate.builder()
                                        .source("volley_hit")
                                        .build())
                                .statistic(AbilityStatisticTemplate.builder()
                                        .metric(AbilityMetricTemplate.builder("bolts_fired")
                                                .formatValue(v -> String.valueOf(v.intValue()))
                                                .build())
                                        .metric(AbilityMetricTemplate.builder("volley_damage")
                                                .formatValue(v -> String.valueOf(MathUtils.round(v, 1)))
                                                .rankModifierVisibilityState("weightless_shatter", VisibilityState.OBFUSCATED)
                                                .build())
                                        .build())
                                .research(ResearchTemplate.builder()
                                        .star(0, 11, 25).star(1, 5, 16).star(2, 17, 16).star(3, 4, 6)
                                        .star(4, 11, 4).star(5, 18, 6)
                                        .link(0, 1).link(0, 2).link(1, 3).link(1, 4).link(2, 4).link(2, 5)
                                        .build())
                                .build())
                        .build())
                .leveling(LevelingTemplate.builder()
                        .initialCost(100)
                        .step(160)
                        .build())
                .build();
    }

    @Override
    public void curioTick(SlotContext slotContext, ItemStack stack) {
        super.curioTick(slotContext, stack);
        LivingEntity entity = slotContext.entity();
        if (entity == null || entity.level().isClientSide()) {
            return;
        }
        AbilityData shell = getRelicData(entity, stack).getAbilitiesData().getAbilityData(ABILITY_SHELL_GUARD);
        if (shell == null || !shell.isAvailable()) {
            setFlag(stack, false);
            setTimer(stack, 0);
            return;
        }

        if (entity.isShiftKeyDown() && !entity.swinging) {
            setFlag(stack, true);
            double dx = entity.getX() - entity.xOld;
            double dz = entity.getZ() - entity.zOld;
            if (dx * dx + dz * dz < 0.0025D) {
                int sneakTicks = getTimer(stack) + 1;
                setTimer(stack, sneakTicks);
                // 静止潜行达到配置时长：大幅降低周围怪物对自身的仇恨探测半径
                int aggroDelay = RLMConfig.getInt(RLMConfig.MIMIC_AGGRO_DROP_DELAY_TICKS, 40);
                if (sneakTicks >= aggroDelay && sneakTicks % 15 == 0) {
                    double aggroRadius = RLMConfig.scaleRadius(RLMConfig.getDouble(RLMConfig.MIMIC_AGGRO_DROP_RADIUS, 18.0D));
                    double minDist = RLMConfig.getDouble(RLMConfig.MIMIC_AGGRO_DROP_MIN_DISTANCE, 6.0D);
                    double minDistSqr = minDist * minDist;
                    AABB box = entity.getBoundingBox().inflate(aggroRadius);
                    for (Mob mob : entity.level().getEntitiesOfClass(Mob.class, box)) {
                        if (mob.getTarget() == entity && mob.distanceToSqr(entity) > minDistSqr) {
                            mob.setTarget(null);
                        }
                    }
                    if (entity.level() instanceof ServerLevel level) {
                        level.sendParticles(ParticleTypes.PORTAL, entity.getX(), entity.getY() + 0.5D, entity.getZ(), 4, 0.35D, 0.3D, 0.35D, 0.02D);
                    }
                }
            } else {
                setTimer(stack, 0);
            }
        } else {
            if (getFlag(stack)) {
                setFlag(stack, false);
            }
            if (getTimer(stack) > 0) {
                setTimer(stack, 0);
            }
        }
    }

    @Override
    public void activateAbility(AbilityActivationContext context) {
        if (!ABILITY_LEVITATION_VOLLEY.equals(context.abilityData().getId()) || context.stage() != AbilityActivationStage.START) {
            return;
        }
        Player player = context.player();
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        ItemStack stack = context.stack();
        AbilityData ability = context.abilityData();

        double radius = RLMConfig.scaleRadius(ability.getStatData("radius").getValue());
        int levitationTicks = RLMConfig.scaleDurationTicks(Math.max(20, (int) Math.round(ability.getStatData("levitation_duration").getValue() * 20.0D)));

        List<LivingEntity> candidates = RLMCompatEffects.findHarmableTargets(player, player.position(), radius, stack, ABILITY_LEVITATION_VOLLEY);
        if (candidates.isEmpty()) {
            return;
        }

        setAbilityCooldownSeconds(ability, ability.getStatData("cooldown").getValue());
        double destX = player.getX();
        double destY = player.getY();
        double destZ = player.getZ();

        for (LivingEntity target : candidates) {
            Vec3 origin = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
            target.teleportTo(destX, destY, destZ);
            target.fallDistance = 0.0F;
            target.addEffect(new MobEffectInstance(MobEffects.LEVITATION, levitationTicks, 0));
            RLMCompatEffects.spawnBeamParticles(level, origin, player.getEyePosition(), 12, ParticleTypes.PORTAL);
        }

        RLMCompatEffects.spawnRingParticles(level, player.position().add(0.0D, 0.6D, 0.0D), 2.0D, 24, ParticleTypes.PORTAL);
        level.playSound(null, player.blockPosition(), SoundEvents.SHULKER_TELEPORT, SoundSource.PLAYERS, 0.95F, 1.05F);

        ability.getStatisticData().getMetricData("bolts_fired").addValue(candidates.size());
        getRelicData(player, stack).getLevelingData().addExperience(ABILITY_LEVITATION_VOLLEY, "volley_hit", Math.min(12.0D, candidates.size() * 2.5D));
    }

    @EventBusSubscriber(modid = RelicsLMCompat.MOD_ID)
    public static class Events {
        @SubscribeEvent
        public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
            LivingEntity victim = event.getEntity();
            if (victim.level().isClientSide() || event.getAmount() <= 0.0F) {
                return;
            }

            // 技能 2 品阶 4：攻击处于漂浮状态的敌人时额外提高易伤
            if (victim.hasEffect(MobEffects.LEVITATION) && event.getSource().getEntity() instanceof LivingEntity attacker && attacker != victim) {
                for (var entry : RelicStacks.of(attacker, RLMItems.MIMIC_CARAPACE.get(), ABILITY_LEVITATION_VOLLEY)) {
                    if (entry.rank("weightless_shatter")) {
                        float bonusRatio = (float) RLMConfig.getDouble(RLMConfig.MIMIC_RANK4_LEVITATION_DAMAGE_BONUS, 0.15D);
                        float extra = (float) RLMConfig.scaleDamage(event.getAmount() * bonusRatio);
                        event.setAmount(event.getAmount() + extra);
                        entry.addMetric("volley_damage", extra);
                    }
                    break;
                }
            }

            // 技能 1：缩壳拟态减伤与弹射物弹返
            if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                return;
            }
            for (var entry : RelicStacks.of(victim, RLMItems.MIMIC_CARAPACE.get(), ABILITY_SHELL_GUARD)) {
                MimicCarapaceItem relic = (MimicCarapaceItem) entry.relic();
                ItemStack stack = entry.stack();
                if (!relic.getFlag(stack)) {
                    continue;
                }

                // 弹射物弹返判定
                if (event.getSource().getDirectEntity() instanceof Projectile projectile) {
                    if (victim.getRandom().nextDouble() <= entry.stat("deflect_chance")) {
                        event.setCanceled(true);
                        Vec3 vel = projectile.getDeltaMovement().scale(-1.1D);
                        projectile.setDeltaMovement(vel);
                        projectile.hurtMarked = true;
                        entry.addMetric("projectiles_deflected", 1D);
                        entry.addExperience("shell_block", 4D);
                        victim.level().playSound(null, victim.blockPosition(), SoundEvents.SHULKER_HURT_CLOSED, SoundSource.PLAYERS, 0.9F, 1.3F);
                        break;
                    }
                }

                double maxShellRed = RLMConfig.getDouble(RLMConfig.MIMIC_MAX_SHELL_REDUCTION, 0.78D);
                float reduction = (float) Math.min(maxShellRed, entry.stat("reduction"));
                float mitigated = event.getAmount() * reduction;
                event.setAmount(Math.max(0.0F, event.getAmount() - mitigated));
                entry.addMetric("damage_mitigated", mitigated);
                entry.addExperience("shell_block", Math.min(6.0D, 1.0D + mitigated * 0.4D));

                // Rank 2 重力反噬：缩壳期间受击释放重力脉冲
                if (entry.rank("gravity_repulse") && event.getSource().getEntity() instanceof LivingEntity attacker && attacker != victim) {
                    Vec3 push = attacker.position().subtract(victim.position()).normalize().scale(0.85D);
                    attacker.push(push.x, 0.35D, push.z);
                    attacker.hurtMarked = true;
                    int gravityTicks = RLMConfig.scaleDurationTicks(RLMConfig.getInt(RLMConfig.MIMIC_RANK2_GRAVITY_PULL_TICKS, 50));
                    int levTicks = RLMConfig.scaleDurationTicks(RLMConfig.getInt(RLMConfig.MIMIC_RANK2_LEVITATION_TICKS, 35));
                    if (gravityTicks > 0) {
                        RLMCompatEffects.applyHarmfulEffect(attacker, RLMCompatEffects.GRAVITY_PULL, gravityTicks, 0, victim, stack, ABILITY_SHELL_GUARD);
                    }
                    if (levTicks > 0) {
                        attacker.addEffect(new MobEffectInstance(MobEffects.LEVITATION, levTicks, 0));
                    }
                    if (victim.level() instanceof ServerLevel level) {
                        RLMCompatEffects.spawnRingParticles(level, victim.position().add(0, 0.8D, 0), 2.5D, 18, ParticleTypes.PORTAL);
                    }
                }
                break;
            }
        }
    }
}
