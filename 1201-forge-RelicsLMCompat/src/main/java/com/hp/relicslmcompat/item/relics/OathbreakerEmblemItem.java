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
import net.miauczel.legendary_monsters.Particle.custom.SoulSweepParticle;
import net.miauczel.legendary_monsters.Particle.custom.SoulSweepRedParticle;
import net.miauczel.legendary_monsters.damagetype.ModDamageTypes;
import net.miauczel.legendary_monsters.sound.ModSounds;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ToolActions;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * 断剑勋章（堕落圣骑专属遗物，body）。
 * 一技能（魂刃连斩，ID 保留 phantom_daggers）：横扫命中时额外触发一段无视无敌帧的魂刃横扫；品阶 4（8 级）起有 30% 概率追加一段无视无敌帧的竖劈斩击。
 * 二技能（断誓剑阵，ID 保留 soul_parry）：横扫命中概率唤起赤色剑阵，地刺与落剑分两段打击并施加碎魂；品阶 2（4 级）命中附带 1 秒眩晕。
 */
public class OathbreakerEmblemItem extends RLMRelicItem {
    public static final String ABILITY_SOUL_SWEEP = "phantom_daggers";
    public static final String ABILITY_BLADE_ARRAY = "soul_parry";

    private static final double VERTICAL_SLASH_CHANCE = 0.30D;
    private static final float VERTICAL_SLASH_MULTIPLIER = 1.35F;

    static int sweepChance(double value) {
        return (int) Math.max(0, Math.min(100, Math.round(value * 40.0D)));
    }

    @Override
    public RelicData constructDefaultRelicData() {
        return RelicData.builder()
                .abilities(AbilitiesData.builder()
                        .ability(AbilityData.builder(ABILITY_SOUL_SWEEP)
                                .maxLevel(10)
                                .stat(StatData.builder("sweep_range")
                                        .initialValue(3.2D, 4.0D)
                                        .upgradeModifier(UpgradeOperation.ADD, 0.18D)
                                        .thresholdValue(3.0D, 6.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .stat(StatData.builder("sweep_ratio")
                                        .initialValue(0.45D, 0.65D)
                                        .upgradeModifier(UpgradeOperation.ADD, 0.06D)
                                        .thresholdValue(0.30D, 1.50D)
                                        .formatValue(v -> (int) MathUtils.round(v * 100.0D, 0))
                                        .build())
                                .build())
                        .ability(AbilityData.builder(ABILITY_BLADE_ARRAY)
                                .requiredLevel(3)
                                .maxLevel(10)
                                .stat(StatData.builder("window")
                                        .initialValue(0.6D, 0.9D)
                                        .upgradeModifier(UpgradeOperation.ADD, 0.05D)
                                        .thresholdValue(0.5D, 2.0D)
                                        .formatValue(OathbreakerEmblemItem::sweepChance)
                                        .build())
                                .stat(StatData.builder("reflect_ratio")
                                        .initialValue(0.8D, 1.2D)
                                        .upgradeModifier(UpgradeOperation.ADD, 0.11D)
                                        .thresholdValue(0.5D, 3.0D)
                                        .formatValue(v -> (int) MathUtils.round(v * 100.0D, 0))
                                        .build())
                                .stat(StatData.builder("cooldown")
                                        .initialValue(10.0D, 7.5D)
                                        .upgradeModifier(UpgradeOperation.ADD, -0.45D)
                                        .thresholdValue(2.0D, 25.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .build())
                        .build())
                .leveling(LevelingData.builder()
                        .initialCost(100)
                        .maxLevel(20)
                        .step(160)
                        .build())
                .build();
    }

    @Mod.EventBusSubscriber(modid = RelicsLMCompat.MOD_ID)
    public static class OathbreakerEmblemEvents {
        // 1.20.1 Forge 无 SweepAttackEvent，在 AttackEntityEvent 精确还原原版 Player.attack 横扫条件并记录同刻命中目标
        private record Sweep(int targetId, long tick) {}
        private static final Map<Player, Sweep> SWEEPS = new WeakHashMap<>();

        @SubscribeEvent(priority = EventPriority.LOWEST)
        public static void onAttackEntity(AttackEntityEvent event) {
            if (event.isCanceled()) {
                return;
            }
            Player player = event.getEntity();
            if (!(player.level() instanceof ServerLevel level)) {
                return;
            }
            if (!(event.getTarget() instanceof LivingEntity target)) {
                SWEEPS.remove(player);
                return;
            }
            if (isVanillaSwordSweep(player, target)) {
                SWEEPS.put(player, new Sweep(target.getId(), level.getGameTime()));
            } else {
                SWEEPS.remove(player);
            }
        }

        /**
         * 精确复现原版 Player.attack 中的剑类横扫判定条件。
         */
        private static boolean isVanillaSwordSweep(Player player, LivingEntity target) {
            float strength = player.getAttackStrengthScale(0.5F);
            if (strength <= 0.9F) {
                return false;
            }
            ItemStack mainHand = player.getMainHandItem();
            if (!mainHand.canPerformAction(ToolActions.SWORD_SWEEP)) {
                return false;
            }
            boolean isSprinting = player.isSprinting();
            boolean isCrit = player.fallDistance > 0.0F
                    && !player.onGround()
                    && !player.onClimbable()
                    && !player.isInWater()
                    && !player.hasEffect(MobEffects.BLINDNESS)
                    && !player.isPassenger()
                    && !isSprinting;
            double walkDelta = player.walkDist - player.walkDistO;
            return !isCrit && !isSprinting && player.onGround() && walkDelta < (double) player.getSpeed();
        }

        private static boolean isStillEquipped(Player player, RLMRelicHelper.EquippedRelic<OathbreakerEmblemItem> entry) {
            return entry.relic().canUseAbility(entry.stack(), entry.abilityId())
                    && RLMRelicHelper.isStackStillEquipped(player, entry.stack());
        }

        private static void triggerExtraSweeps(ServerLevel level, Player player, LivingEntity primaryTarget) {
            for (var entry : RLMRelicHelper.findEquipped(player, RLMItems.OATHBREAKER_EMBLEM.get(), ABILITY_SOUL_SWEEP)) {
                double range = RLMConfig.scaleRadius(entry.stat("sweep_range"));
                float sweepDamage = (float) RLMConfig.scaleDamage(Math.max(1.0D, player.getAttributeValue(Attributes.ATTACK_DAMAGE) * entry.stat("sweep_ratio")));
                double verticalChance = RLMConfig.getDouble(RLMConfig.OATHBREAKER_VERTICAL_SLASH_CHANCE, VERTICAL_SLASH_CHANCE);
                float verticalMult = (float) RLMConfig.getDouble(RLMConfig.OATHBREAKER_VERTICAL_SLASH_MULTIPLIER, VERTICAL_SLASH_MULTIPLIER);
                boolean canVertical = entry.rank(4) && player.getRandom().nextDouble() < verticalChance;

                // 延迟 2 ticks 触发额外横扫，与原版横扫形成清晰两段连斩节奏并无视无敌帧
                RLMServerScheduler.schedule(2, () -> {
                    if (!player.isAlive() || player.isSpectator() || player.level() != level || !isStillEquipped(player, entry)) {
                        return;
                    }
                    performHorizontalSweep(level, player, primaryTarget, entry, range, sweepDamage);
                });

                // 品阶 4（8 级）概率触发额外竖劈，延迟 6 ticks 纵斩落下并无视无敌帧
                if (canVertical) {
                    float verticalDamage = sweepDamage * verticalMult;
                    RLMServerScheduler.schedule(6, () -> {
                        if (!player.isAlive() || player.isSpectator() || player.level() != level || !isStillEquipped(player, entry)) {
                            return;
                        }
                        performVerticalSlash(level, player, primaryTarget, entry, range + 1.0D, verticalDamage);
                    });
                }
                break;
            }
        }

        private static void performHorizontalSweep(ServerLevel level, Player player, LivingEntity primaryTarget,
                                                   RLMRelicHelper.EquippedRelic<OathbreakerEmblemItem> entry,
                                                   double range, float damage) {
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
                if (!RLMRelicHelper.canHarm(player, candidate)) {
                    continue;
                }
                if (candidate != primaryTarget) {
                    Vec3 toTarget = candidate.position().subtract(player.position());
                    Vec3 horiz = new Vec3(toTarget.x, 0.0D, toTarget.z);
                    double dist = horiz.length();
                    if (dist > range + candidate.getBbWidth() * 0.5D) {
                        continue;
                    }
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
                entry.addExperience(player, Math.min(6.0D, hits * 2.0D));
            }
        }

        private static void performVerticalSlash(ServerLevel level, Player player, LivingEntity primaryTarget,
                                                 RLMRelicHelper.EquippedRelic<OathbreakerEmblemItem> entry,
                                                 double range, float damage) {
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
                if (!RLMRelicHelper.canHarm(player, candidate)) {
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
                entry.addExperience(player, Math.min(8.0D, hits * 2.5D));
            }
        }

        private static boolean hurtIgnoreInvulnerable(Player player, LivingEntity target, float damage) {
            target.invulnerableTime = 0;
            return target.hurt(ModDamageTypes.causeGhostlyDamage(player, player), damage);
        }

        private static boolean tryArray(ServerLevel level, Player player, LivingEntity target) {
            for (var entry : RLMRelicHelper.findEquipped(player, RLMItems.OATHBREAKER_EMBLEM.get(), ABILITY_BLADE_ARRAY)) {
                if (entry.relic().isAbilityOnCooldown(entry.stack(), ABILITY_BLADE_ARRAY)
                        || !RLMRelicHelper.canHarm(player, target)
                        || player.getRandom().nextDouble() * 100.0D >= sweepChance(entry.stat("window"))) {
                    return false;
                }
                if (!SoulBladeArray.cast(level, player, target, entry)) {
                    return false;
                }
                entry.relic().setAbilityCooldownSeconds(entry.stack(), ABILITY_BLADE_ARRAY, entry.stat("cooldown"));
                entry.addExperience(player, 6.0D);
                return true;
            }
            return false;
        }

        @SubscribeEvent(priority = EventPriority.LOW)
        public static void onLivingDamage(LivingDamageEvent event) {
            if (event.isCanceled() || event.getAmount() <= 0.0F) {
                return;
            }
            LivingEntity target = event.getEntity();
            if (!event.getSource().is(DamageTypes.PLAYER_ATTACK)
                    || !(event.getSource().getEntity() instanceof Player player) || player == target
                    || event.getSource().getDirectEntity() != player || !(player.level() instanceof ServerLevel level)) {
                return;
            }
            Sweep sweep = SWEEPS.remove(player);
            if (player.isAlliedTo(target)) {
                return;
            }
            if (sweep != null && sweep.targetId() == target.getId() && sweep.tick() == level.getGameTime()) {
                triggerExtraSweeps(level, player, target);
                tryArray(level, player, target);
            }
        }
    }
}
