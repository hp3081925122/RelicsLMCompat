package com.hp.relicslmcompat.item.relics;

import com.hp.relicslmcompat.RLMConfig;
import com.hp.relicslmcompat.RelicsLMCompat;
import com.hp.relicslmcompat.init.RLMItems;
import com.hp.relicslmcompat.item.base.RLMRelicItem;
import com.hp.relicslmcompat.util.RLMCompatEffects;
import com.hp.relicslmcompat.util.RLMRelicHelper;
import it.hurts.sskirillss.relics.items.relics.base.data.RelicData;
import it.hurts.sskirillss.relics.items.relics.base.data.cast.CastData;
import it.hurts.sskirillss.relics.items.relics.base.data.cast.misc.CastStage;
import it.hurts.sskirillss.relics.items.relics.base.data.cast.misc.CastType;
import it.hurts.sskirillss.relics.items.relics.base.data.leveling.AbilitiesData;
import it.hurts.sskirillss.relics.items.relics.base.data.leveling.AbilityData;
import it.hurts.sskirillss.relics.items.relics.base.data.leveling.LevelingData;
import it.hurts.sskirillss.relics.items.relics.base.data.leveling.StatData;
import it.hurts.sskirillss.relics.items.relics.base.data.leveling.misc.UpgradeOperation;
import it.hurts.sskirillss.relics.utils.MathUtils;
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
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import top.theillusivec4.curios.api.SlotContext;

import java.util.List;

/**
 * 拟态潜影壳（潜影拟态者专属遗物，back）。
 * 技能 1（缩壳拟态，ID 保留 shell_guard）：潜行闭合潜影壳获得高额减伤与弹射物弹返；静止 2 秒清除远处怪物仇恨；品阶 2（4 级）受击释放重力反噬与漂浮。
 * 技能 2（失重召聚，ID 保留 levitation_volley）：主动瞬发将周围敌人传送至自身位置并施加漂浮；品阶 4（8 级）攻击漂浮目标额外提高 15% 易伤。
 */
public class MimicCarapaceItem extends RLMRelicItem {
    public static final String ABILITY_SHELL_GUARD = "shell_guard";
    public static final String ABILITY_LEVITATION_VOLLEY = "levitation_volley";

    @Override
    public RelicData constructDefaultRelicData() {
        return RelicData.builder()
                .abilities(AbilitiesData.builder()
                        .ability(AbilityData.builder(ABILITY_SHELL_GUARD)
                                .maxLevel(10)
                                .stat(StatData.builder("reduction")
                                        .initialValue(0.30D, 0.45D)
                                        .upgradeModifier(UpgradeOperation.ADD, 0.032D)
                                        .thresholdValue(0.15D, 0.78D)
                                        .formatValue(v -> (int) MathUtils.round(v * 100.0D, 0))
                                        .build())
                                .stat(StatData.builder("deflect_chance")
                                        .initialValue(0.35D, 0.55D)
                                        .upgradeModifier(UpgradeOperation.ADD, 0.045D)
                                        .thresholdValue(0.10D, 1.00D)
                                        .formatValue(v -> (int) MathUtils.round(v * 100.0D, 0))
                                        .build())
                                .build())
                        .ability(AbilityData.builder(ABILITY_LEVITATION_VOLLEY)
                                .requiredLevel(3)
                                .maxLevel(10)
                                .active(CastData.builder()
                                        .type(CastType.INSTANTANEOUS)
                                        .build())
                                .stat(StatData.builder("radius")
                                        .initialValue(6.0D, 9.0D)
                                        .upgradeModifier(UpgradeOperation.ADD, 0.85D)
                                        .thresholdValue(4.0D, 20.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .stat(StatData.builder("levitation_duration")
                                        .initialValue(3.0D, 4.5D)
                                        .upgradeModifier(UpgradeOperation.ADD, 0.4D)
                                        .thresholdValue(2.0D, 10.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .stat(StatData.builder("cooldown")
                                        .initialValue(14.0D, 10.0D)
                                        .upgradeModifier(UpgradeOperation.ADD, -0.75D)
                                        .thresholdValue(2.5D, 25.0D)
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

    @Override
    public void curioTick(SlotContext slotContext, ItemStack stack) {
        super.curioTick(slotContext, stack);
        LivingEntity entity = slotContext.entity();
        if (entity == null || entity.level().isClientSide()) {
            return;
        }
        if (!canUseAbility(stack, ABILITY_SHELL_GUARD)) {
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
    public void castActiveAbility(ItemStack stack, Player player, String ability, CastType type, CastStage stage) {
        if (!ABILITY_LEVITATION_VOLLEY.equals(ability) || stage != CastStage.START) {
            return;
        }
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        if (isAbilityOnCooldown(stack, ABILITY_LEVITATION_VOLLEY)) {
            return;
        }

        double radius = RLMConfig.scaleRadius(getAbilityValue(stack, ABILITY_LEVITATION_VOLLEY, "radius"));
        int levitationTicks = RLMConfig.scaleDurationTicks(Math.max(20, (int) Math.round(getAbilityValue(stack, ABILITY_LEVITATION_VOLLEY, "levitation_duration") * 20.0D)));

        List<LivingEntity> candidates = RLMCompatEffects.findHarmableTargets(player, player.position(), radius);
        if (candidates.isEmpty()) {
            return;
        }

        setAbilityCooldownSeconds(stack, ABILITY_LEVITATION_VOLLEY, getAbilityValue(stack, ABILITY_LEVITATION_VOLLEY, "cooldown"));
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
        addExperienceSafe(player, stack, Math.min(12.0D, candidates.size() * 2.5D));
    }

    @Mod.EventBusSubscriber(modid = RelicsLMCompat.MOD_ID)
    public static class MimicCarapaceEvents {
        @SubscribeEvent
        public static void onLivingAttack(LivingAttackEvent event) {
            LivingEntity victim = event.getEntity();
            if (victim.level().isClientSide() || event.getAmount() <= 0.0F) {
                return;
            }
            if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                return;
            }
            if (!(event.getSource().getDirectEntity() instanceof Projectile projectile)) {
                return;
            }
            for (var entry : RLMRelicHelper.findEquipped(victim, RLMItems.MIMIC_CARAPACE.get(), ABILITY_SHELL_GUARD)) {
                if (!entry.relic().getFlag(entry.stack())) {
                    continue;
                }
                if (victim.getRandom().nextDouble() <= entry.stat("deflect_chance")) {
                    event.setCanceled(true);
                    Vec3 vel = projectile.getDeltaMovement().scale(-1.1D);
                    projectile.setDeltaMovement(vel);
                    projectile.hurtMarked = true;
                    entry.addExperience(victim, 4.0D);
                    victim.level().playSound(null, victim.blockPosition(), SoundEvents.SHULKER_HURT_CLOSED, SoundSource.PLAYERS, 0.9F, 1.3F);
                }
                break;
            }
        }

        @SubscribeEvent
        public static void onLivingHurt(LivingHurtEvent event) {
            LivingEntity victim = event.getEntity();
            if (victim.level().isClientSide() || event.getAmount() <= 0.0F) {
                return;
            }

            // 技能 2 品阶 4（8 级）：攻击处于漂浮状态的敌人时额外提高易伤
            if (victim.hasEffect(MobEffects.LEVITATION) && event.getSource().getEntity() instanceof LivingEntity attacker && attacker != victim) {
                for (var entry : RLMRelicHelper.findEquipped(attacker, RLMItems.MIMIC_CARAPACE.get(), ABILITY_LEVITATION_VOLLEY)) {
                    if (entry.rank(4)) {
                        float bonusRatio = (float) RLMConfig.getDouble(RLMConfig.MIMIC_RANK4_LEVITATION_DAMAGE_BONUS, 0.15D);
                        float extra = (float) RLMConfig.scaleDamage(event.getAmount() * bonusRatio);
                        event.setAmount(event.getAmount() + extra);
                    }
                    break;
                }
            }

            // 技能 1：缩壳拟态减伤与品阶 2（4 级）重力反噬
            if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                return;
            }
            for (var entry : RLMRelicHelper.findEquipped(victim, RLMItems.MIMIC_CARAPACE.get(), ABILITY_SHELL_GUARD)) {
                if (!entry.relic().getFlag(entry.stack())) {
                    continue;
                }

                double maxShellRed = RLMConfig.getDouble(RLMConfig.MIMIC_MAX_SHELL_REDUCTION, 0.78D);
                float reduction = (float) Math.min(maxShellRed, entry.stat("reduction"));
                float mitigated = event.getAmount() * reduction;
                event.setAmount(Math.max(0.0F, event.getAmount() - mitigated));
                entry.addExperience(victim, Math.min(6.0D, 1.0D + mitigated * 0.4D));

                if (entry.rank(2) && event.getSource().getEntity() instanceof LivingEntity attacker && attacker != victim) {
                    Vec3 push = attacker.position().subtract(victim.position()).normalize().scale(0.85D);
                    attacker.push(push.x, 0.35D, push.z);
                    attacker.hurtMarked = true;
                    int gravityTicks = RLMConfig.scaleDurationTicks(RLMConfig.getInt(RLMConfig.MIMIC_RANK2_GRAVITY_PULL_TICKS, 50));
                    int levTicks = RLMConfig.scaleDurationTicks(RLMConfig.getInt(RLMConfig.MIMIC_RANK2_LEVITATION_TICKS, 35));
                    if (gravityTicks > 0) {
                        RLMCompatEffects.applyHarmfulEffect(attacker, RLMCompatEffects.GRAVITY_PULL, gravityTicks, 0, victim);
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
