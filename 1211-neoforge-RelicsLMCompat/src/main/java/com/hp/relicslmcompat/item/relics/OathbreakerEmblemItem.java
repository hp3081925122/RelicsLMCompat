package com.hp.relicslmcompat.item.relics;

import com.hp.relicslmcompat.RLMConfig;
import com.hp.relicslmcompat.RelicsLMCompat;
import com.hp.relicslmcompat.init.RLMItems;
import com.hp.relicslmcompat.item.base.RLMRelicItem;
import it.hurts.sskirillss.relics.api.relics.AbilityMetricTemplate;
import it.hurts.sskirillss.relics.api.relics.AbilityStatisticTemplate;
import it.hurts.sskirillss.relics.api.relics.RelicTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.AbilitiesTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.AbilityTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.ExperienceSourcesTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.stats.AbilityStatTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.stats.StatStackingType;
import it.hurts.sskirillss.relics.api.relics.abilities.targeting.AbilityTargetingTemplate;
import it.hurts.sskirillss.relics.api.relics.abilities.targeting.SelectorType;
import it.hurts.sskirillss.relics.init.RelicsScalingModels;
import it.hurts.sskirillss.relics.items.relics.base.data.leveling.LevelingTemplate;
import it.hurts.sskirillss.relics.items.relics.base.data.research.ResearchTemplate;
import it.hurts.sskirillss.relics.utils.MathUtils;
import it.hurts.sskirillss.relics.utils.RelicStacks;
import it.hurts.sskirillss.relics.utils.ServerScheduler;
import it.hurts.sskirillss.relics.utils.TargetingUtils;
import net.miauczel.legendary_monsters.Particle.custom.SoulSweepParticle;
import net.miauczel.legendary_monsters.Particle.custom.SoulSweepRedParticle;
import net.miauczel.legendary_monsters.damagetype.ModDamageTypes;
import net.miauczel.legendary_monsters.sound.ModSounds;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.SweepAttackEvent;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * 誓魂断剑徽（堕落圣骑专属遗物，body）。
 * 一技能（魂刃连斩，保留旧 ID phantom_daggers）：横扫命中时额外触发一段无视无敌帧的魂刃横扫；品阶 4 有 30% 概率追加一段无视无敌帧的竖劈斩击。
 * 二技能（断誓剑阵，原一技能 soul_parry 顺延为二技能）：横扫命中概率唤起赤色剑阵，地刺与落剑分两段打击并施加碎魂。
 */
public class OathbreakerEmblemItem extends RLMRelicItem {
    public static final String ABILITY_SOUL_SWEEP = "phantom_daggers";
    public static final String ABILITY_BLADE_ARRAY = "soul_parry";

    private static final double VERTICAL_SLASH_CHANCE = 0.30D;
    private static final float VERTICAL_SLASH_MULTIPLIER = 1.35F;

    // 旧招架窗口的成长范围为 0.6 至 1.3，按同一曲线换算成百分比。
    static int sweepChance(double value) {
        return (int) Math.max(0, Math.min(100, Math.round(value * 40)));
    }

    @Override
    public RelicTemplate constructDefaultRelicTemplate() {
        return RelicTemplate.builder()
                .abilities(AbilitiesTemplate.builder()
                        .ability(AbilityTemplate.builder(ABILITY_SOUL_SWEEP)
                                .rankModifier(4, "twin_daggers")
                                .targeting(AbilityTargetingTemplate.builder()
                                        .selector(SelectorType.HARMFUL)
                                        .build())
                                .stat(AbilityStatTemplate.builder("sweep_range")
                                        .stacking(StatStackingType.BEST)
                                        .initialValue(3.2D, 4.0D)
                                        .targetValue(RelicsScalingModels.LOGARITHMIC.get(), 5.5D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .stat(AbilityStatTemplate.builder("sweep_ratio")
                                        .stacking(StatStackingType.ADDITIVE)
                                        .initialValue(0.45D, 0.65D)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 1.20D)
                                        .formatValue(v -> (int) MathUtils.round(v * 100D, 0))
                                        .build())
                                .experienceSources(ExperienceSourcesTemplate.builder()
                                        .source("phantom_hit")
                                        .build())
                                .statistic(AbilityStatisticTemplate.builder()
                                        .metric(AbilityMetricTemplate.builder("daggers_struck")
                                                .formatValue(v -> String.valueOf(v.intValue()))
                                                .build())
                                        .build())
                                .research(ResearchTemplate.builder()
                                        .star(0, 5, 6).star(1, 17, 6).star(2, 8, 17).star(3, 14, 17).star(4, 11, 27)
                                        .link(0, 2).link(1, 3).link(2, 4).link(3, 4)
                                        .build())
                                .build())
                        .ability(AbilityTemplate.builder(ABILITY_BLADE_ARRAY)
                                .requiredLevel(3)
                                .rankModifier(2, "perfect_riposte")
                                .targeting(AbilityTargetingTemplate.builder()
                                        .selector(SelectorType.HARMFUL)
                                        .build())
                                .stat(AbilityStatTemplate.builder("window")
                                        .stacking(StatStackingType.BEST)
                                        .initialValue(0.6D, 0.9D)
                                        .targetValue(RelicsScalingModels.LOGARITHMIC.get(), 1.3D)
                                        .formatValue(v -> sweepChance(v))
                                        .build())
                                .stat(AbilityStatTemplate.builder("reflect_ratio")
                                        .stacking(StatStackingType.ADDITIVE)
                                        .initialValue(0.8D, 1.2D)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 2.2D)
                                        .formatValue(v -> (int) MathUtils.round(v * 100D, 0))
                                        .build())
                                .stat(AbilityStatTemplate.builder("cooldown")
                                        .stacking(StatStackingType.PARALLEL)
                                        .thresholdValue(2D, 25D)
                                        .initialValue(10D, 7.5D)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 3.5D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .experienceSources(ExperienceSourcesTemplate.builder()
                                        .source("soul_parry")
                                        .build())
                                .statistic(AbilityStatisticTemplate.builder()
                                        .metric(AbilityMetricTemplate.builder("parries_landed")
                                                .formatValue(v -> String.valueOf(v.intValue()))
                                                .build())
                                        .metric(AbilityMetricTemplate.builder("damage_reflected")
                                                .formatValue(v -> String.valueOf(MathUtils.round(v, 1)))
                                                .build())
                                        .build())
                                .research(ResearchTemplate.builder()
                                        .star(0, 11, 3).star(1, 11, 14).star(2, 5, 19).star(3, 17, 19)
                                        .star(4, 11, 20).star(5, 11, 27)
                                        .link(0, 1).link(1, 4).link(2, 4).link(3, 4).link(4, 5)
                                        .build())
                                .build())
                        .build())
                .leveling(LevelingTemplate.builder()
                        .initialCost(100)
                        .step(160)
                        .build())
                .build();
    }

    @EventBusSubscriber(modid = RelicsLMCompat.MOD_ID)
    public static class Events {
        // 横扫判定发生在主目标受伤之前，只在同刻的主目标实际受伤后消耗一次判定。
        private record Sweep(int targetId, long tick) {}
        private static final Map<Player, Sweep> SWEEPS = new WeakHashMap<>();

        @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
        public static void onSweep(SweepAttackEvent event) {
            Player player = event.getEntity();
            if (!(player.level() instanceof ServerLevel level)) {
                return;
            }
            if (event.isSweeping() && event.getTarget() instanceof LivingEntity target) {
                SWEEPS.put(player, new Sweep(target.getId(), level.getGameTime()));
            } else {
                SWEEPS.remove(player);
            }
        }

        private static boolean isStillEquipped(Player player, RelicStacks.Entry entry) {
            return entry.ability().canPlayerUse(player)
                    && CuriosApi.getCuriosInventory(player)
                            .map(handler -> handler.isEquipped(s -> s == entry.stack()))
                            .orElse(false);
        }

        /**
         * 触发一技能额外横扫，并在品阶 4 时以 30% 概率追加一段竖劈；两段伤害均无视无敌帧。
         */
        private static void triggerExtraSweeps(ServerLevel level, Player player, LivingEntity primaryTarget) {
            for (var entry : RelicStacks.of(player, RLMItems.OATHBREAKER_EMBLEM.get(), ABILITY_SOUL_SWEEP)) {
                double range = RLMConfig.scaleRadius(entry.stat("sweep_range"));
                float sweepDamage = (float) RLMConfig.scaleDamage(Math.max(1.0D, player.getAttributeValue(Attributes.ATTACK_DAMAGE) * entry.stackedStat("sweep_ratio")));
                double verticalChance = RLMConfig.getDouble(RLMConfig.OATHBREAKER_VERTICAL_SLASH_CHANCE, VERTICAL_SLASH_CHANCE);
                float verticalMult = (float) RLMConfig.getDouble(RLMConfig.OATHBREAKER_VERTICAL_SLASH_MULTIPLIER, VERTICAL_SLASH_MULTIPLIER);
                boolean canVertical = entry.rank("twin_daggers") && player.getRandom().nextDouble() < verticalChance;

                // 延迟 2 ticks 触发额外横扫，与原版横扫形成清晰的两段连斩节奏并穿透无敌帧
                ServerScheduler.schedule(2, () -> {
                    if (!player.isAlive() || player.isSpectator() || player.level() != level || !isStillEquipped(player, entry)) {
                        return;
                    }
                    performHorizontalSweep(level, player, primaryTarget, entry, range, sweepDamage);
                });

                // 品阶 4 概率触发额外竖劈，延迟 6 ticks 纵斩落下并无视无敌帧
                if (canVertical) {
                    float verticalDamage = sweepDamage * verticalMult;
                    ServerScheduler.schedule(6, () -> {
                        if (!player.isAlive() || player.isSpectator() || player.level() != level || !isStillEquipped(player, entry)) {
                            return;
                        }
                        performVerticalSlash(level, player, primaryTarget, entry, range + 1.0D, verticalDamage);
                    });
                }
                break;
            }
        }

        /**
         * 执行额外横扫：复刻附身圣骑士横扫特效并向前方扇形敌人造成无视无敌帧伤害。
         */
        private static void performHorizontalSweep(ServerLevel level, Player player, LivingEntity primaryTarget,
                                                   RelicStacks.Entry entry, double range, float damage) {
            boolean crimson = player.getHealth() < player.getMaxHealth() * 0.65F;
            float yRot = player.getYRot();
            float yaw = (float) Math.toRadians(-yRot + 180.0F);
            float pitch = (float) Math.atan2(3.0D, 1.0D);
            float scale = (float) Math.max(0.75D, Math.min(1.35D, range / 3.4D));

            Vec3 forward = Vec3.directionFromRotation(0.0F, yRot).normalize();
            Vec3 effectPos = player.position().add(forward.scale(0.8D)).add(0.0D, player.getBbHeight() * 0.55D, 0.0D);
            ParticleOptions sweepParticle = crimson
                    ? new SoulSweepRedParticle.SweepData(scale, yaw, pitch)
                    : new SoulSweepParticle.SweepData(scale, yaw, pitch);
            level.sendParticles(sweepParticle, effectPos.x, effectPos.y, effectPos.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            level.playSound(null, player.blockPosition(), ModSounds.POSSESSED_PALADIN_SWING.get(), SoundSource.PLAYERS, 0.85F, 1.15F);

            AABB area = player.getBoundingBox().inflate(range, 1.5D, range);
            int hits = 0;
            for (LivingEntity candidate : level.getEntitiesOfClass(LivingEntity.class, area)) {
                if (!canStrike(player, candidate, entry)) {
                    continue;
                }
                if (candidate != primaryTarget) {
                    Vec3 toTarget = candidate.position().subtract(player.position());
                    Vec3 horiz = new Vec3(toTarget.x, 0.0D, toTarget.z);
                    double dist = horiz.length();
                    if (dist > range + candidate.getBbWidth() * 0.5D) {
                        continue;
                    }
                    // 前方约 200 度宽幅横扫扇形
                    if (dist > 0.35D && horiz.normalize().dot(forward) < -0.2D) {
                        continue;
                    }
                } else if (candidate.distanceTo(player) > range + 1.5D) {
                    continue;
                }

                if (hurtIgnoreInvulnerable(player, candidate, damage)) {
                    hits++;
                }
            }

            if (hits > 0) {
                entry.addMetric("daggers_struck", hits);
                entry.addExperience("phantom_hit", Math.min(6.0D, hits * 2.0D));
            }
        }

        /**
         * 执行品阶 4 额外竖劈：复刻附身圣骑士竖劈特效并沿正前方纵斩敌人，无视无敌帧。
         */
        private static void performVerticalSlash(ServerLevel level, Player player, LivingEntity primaryTarget,
                                                 RelicStacks.Entry entry, double range, float damage) {
            boolean crimson = player.getHealth() < player.getMaxHealth() * 0.65F;
            float yRot = player.getYRot();
            float yaw = (float) Math.toRadians(-yRot + 90.0F);
            float pitch = (float) Math.toRadians(-player.getXRot() + 180.0F);
            float scale = (float) Math.max(0.85D, Math.min(1.45D, range / 3.4D));

            Vec3 forward = Vec3.directionFromRotation(0.0F, yRot).normalize();
            Vec3 right = new Vec3(-forward.z, 0.0D, forward.x);
            Vec3 effectPos = player.position().add(forward.scale(1.1D)).add(0.0D, player.getBbHeight() * 0.6D, 0.0D);
            ParticleOptions verticalParticle = crimson
                    ? new SoulSweepRedParticle.SweepData(scale, yaw, pitch)
                    : new SoulSweepParticle.SweepData(scale, yaw, pitch);
            level.sendParticles(verticalParticle, effectPos.x, effectPos.y, effectPos.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            level.playSound(null, player.blockPosition(), ModSounds.POSSESSED_PALADIN_SWING.get(), SoundSource.PLAYERS, 1.0F, 0.85F);

            AABB area = player.getBoundingBox().inflate(range, 2.2D, range);
            int hits = 0;
            for (LivingEntity candidate : level.getEntitiesOfClass(LivingEntity.class, area)) {
                if (!canStrike(player, candidate, entry)) {
                    continue;
                }
                if (candidate != primaryTarget) {
                    Vec3 delta = candidate.position().subtract(player.position());
                    double forwardDist = delta.x * forward.x + delta.z * forward.z;
                    double lateralDist = Math.abs(delta.x * right.x + delta.z * right.z);
                    double halfWidth = 1.4D + candidate.getBbWidth() * 0.5D;
                    if (forwardDist < -0.5D || forwardDist > range + 0.5D || lateralDist > halfWidth) {
                        continue;
                    }
                } else if (candidate.distanceTo(player) > range + 1.5D) {
                    continue;
                }

                if (hurtIgnoreInvulnerable(player, candidate, damage)) {
                    hits++;
                }
            }

            if (hits > 0) {
                entry.addMetric("daggers_struck", hits);
                entry.addExperience("phantom_hit", Math.min(8.0D, hits * 2.5D));
            }
        }

        private static boolean canStrike(Player player, LivingEntity candidate, RelicStacks.Entry entry) {
            return candidate != player
                    && candidate.isAlive()
                    && !player.isAlliedTo(candidate)
                    && (!(candidate instanceof Player other) || player.canHarmPlayer(other))
                    && TargetingUtils.canHarm(player, candidate, entry.ability());
        }

        /**
         * 清除目标无敌帧后施加魂斩伤害，保证连斩与竖劈不会被原版无敌帧吞掉。
         */
        private static boolean hurtIgnoreInvulnerable(Player player, LivingEntity target, float damage) {
            target.invulnerableTime = 0;
            return target.hurt(ModDamageTypes.causeGhostlyDamage(player, player), damage);
        }

        private static boolean tryArray(ServerLevel level, Player player, LivingEntity target) {
            for (var entry : RelicStacks.of(player, RLMItems.OATHBREAKER_EMBLEM.get(), ABILITY_BLADE_ARRAY)) {
                if (entry.ability().getActivationCooldown() > 0
                        || !TargetingUtils.canHarm(player, target, entry.ability())
                        || player.getRandom().nextDouble() * 100 >= sweepChance(entry.stat("window"))) {
                    return false;
                }
                if (!SoulBladeArray.cast(level, player, target, entry)) {
                    return false;
                }
                var relic = (OathbreakerEmblemItem) entry.relic();
                relic.setAbilityCooldownSeconds(entry.ability(), entry.stat("cooldown"));
                entry.addMetric("parries_landed", 1);
                entry.addExperience("soul_parry", 6);
                return true;
            }
            return false;
        }

        @SubscribeEvent
        public static void onLivingDamagePost(LivingDamageEvent.Post event) {
            LivingEntity target = event.getEntity();
            if (!event.getSource().is(DamageTypes.PLAYER_ATTACK)
                    || !(event.getSource().getEntity() instanceof Player player) || player == target
                    || event.getSource().getDirectEntity() != player || !(player.level() instanceof ServerLevel level)) {
                return;
            }
            Sweep sweep = SWEEPS.remove(player);
            if (event.getNewDamage() <= 0 || player.isAlliedTo(target)) {
                return;
            }
            if (sweep != null && sweep.targetId() == target.getId() && sweep.tick() == level.getGameTime()) {
                // 一技能：横扫命中时必触发额外魂刃横扫（品阶 4 概率追加竖劈）
                triggerExtraSweeps(level, player, target);
                // 二技能（原一技能）：横扫命中概率唤起断誓剑阵
                tryArray(level, player, target);
            }
        }
    }
}
