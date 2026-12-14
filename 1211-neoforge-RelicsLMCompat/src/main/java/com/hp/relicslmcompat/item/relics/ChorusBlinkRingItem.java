package com.hp.relicslmcompat.item.relics;

import com.hp.relicslmcompat.RLMConfig;
import com.hp.relicslmcompat.RelicsLMCompat;
import com.hp.relicslmcompat.init.RLMDataComponents;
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
import it.hurts.sskirillss.relics.utils.TargetingUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import top.theillusivec4.curios.api.SlotContext;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * 紫颂折跃戒（紫颂遣使专属遗物，ring）。
 * 技能 1：紫颂追猎（记住最近攻击目标，主动瞬移至其背后并强化下次斩击附带紫颂侵染；Rank 2 残影回溯允许 3 秒内免费闪回原位）。
 * 技能 2：空间锚定（ID 保留 chorus_bloom）：阻止周围生物进行传送；品阶 4 起，每次有生物尝试传送将受到 20% 最大生命值的伤害。
 */
public class ChorusBlinkRingItem extends RLMRelicItem {
    public static final String ABILITY_CHORUS_BLINK = "chorus_blink";
    public static final String ABILITY_CHORUS_BLOOM = "chorus_bloom";

    private static final float RANK4_TELEPORT_PUNISH_RATIO = 0.20F;
    private static final long TELEPORT_PUNISH_COOLDOWN_TICKS = 20L;

    @Override
    public RelicTemplate constructDefaultRelicTemplate() {
        return RelicTemplate.builder()
                .abilities(AbilitiesTemplate.builder()
                        .ability(AbilityTemplate.builder(ABILITY_CHORUS_BLINK)
                                .active(AbilityActivationType.INSTANTANEOUS)
                                .rankModifier(2, "afterimage_return")
                                .targeting(AbilityTargetingTemplate.builder()
                                        .selector(SelectorType.HARMFUL)
                                        .build())
                                .stat(AbilityStatTemplate.builder("range")
                                        .stacking(StatStackingType.BEST)
                                        .initialValue(10.0D, 14.0D)
                                        .targetValue(RelicsScalingModels.LOGARITHMIC.get(), 24.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .stat(AbilityStatTemplate.builder("backstab_bonus")
                                        .stacking(StatStackingType.ADDITIVE)
                                        .initialValue(0.35D, 0.55D)
                                        .targetValue(RelicsScalingModels.LOGARITHMIC.get(), 1.15D)
                                        .formatValue(v -> (int) MathUtils.round(v * 100D, 0))
                                        .build())
                                .stat(AbilityStatTemplate.builder("cooldown")
                                        .stacking(StatStackingType.PARALLEL)
                                        .thresholdValue(1.5D, 25D)
                                        .initialValue(10D, 7.5D)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 3.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .experienceSources(ExperienceSourcesTemplate.builder()
                                        .source("chorus_blink")
                                        .source("backstab")
                                        .build())
                                .statistic(AbilityStatisticTemplate.builder()
                                        .metric(AbilityMetricTemplate.builder("blinks_used")
                                                .formatValue(v -> String.valueOf(v.intValue()))
                                                .build())
                                        .metric(AbilityMetricTemplate.builder("backstabs_landed")
                                                .formatValue(v -> String.valueOf(v.intValue()))
                                                .build())
                                        .build())
                                .research(ResearchTemplate.builder()
                                        .star(0, 4, 24).star(1, 9, 17).star(2, 13, 12).star(3, 18, 5)
                                        .star(4, 17, 17)
                                        .link(0, 1).link(1, 2).link(2, 3).link(2, 4)
                                        .build())
                                .build())
                        .ability(AbilityTemplate.builder(ABILITY_CHORUS_BLOOM)
                                .requiredLevel(3)
                                .rankModifier(4, "resonant_bloom")
                                .targeting(AbilityTargetingTemplate.builder()
                                        .selector(SelectorType.HARMFUL)
                                        .build())
                                .stat(AbilityStatTemplate.builder("radius")
                                        .stacking(StatStackingType.BEST)
                                        .initialValue(8.0D, 12.0D)
                                        .targetValue(RelicsScalingModels.LOGARITHMIC.get(), 20.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .experienceSources(ExperienceSourcesTemplate.builder()
                                        .source("chorus_bloom")
                                        .build())
                                .statistic(AbilityStatisticTemplate.builder()
                                        .metric(AbilityMetricTemplate.builder("blooms_triggered")
                                                .formatValue(v -> String.valueOf(v.intValue()))
                                                .build())
                                        .metric(AbilityMetricTemplate.builder("bloom_damage")
                                                .formatValue(v -> String.valueOf(MathUtils.round(v, 1)))
                                                .rankModifierVisibilityState("resonant_bloom", VisibilityState.OBFUSCATED)
                                                .build())
                                        .build())
                                .research(ResearchTemplate.builder()
                                        .star(0, 11, 15).star(1, 11, 4).star(2, 19, 11).star(3, 16, 24)
                                        .star(4, 6, 24).star(5, 3, 11)
                                        .link(0, 1).link(0, 2).link(0, 3).link(0, 4).link(0, 5)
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

        // 递减目标记忆有效期
        int markTimer = getTimer(stack);
        if (markTimer > 0) {
            if (markTimer == 1) {
                stack.remove(RLMDataComponents.TARGET_UUID.get());
            }
            setTimer(stack, markTimer - 1);
        }

        // 递减残影回溯窗口
        int returnTimer = getSecondaryTimer(stack);
        if (returnTimer > 0) {
            if (returnTimer == 1) {
                stack.remove(RLMDataComponents.RETURN_POS.get());
            }
            setSecondaryTimer(stack, returnTimer - 1);
        }
    }

    @Override
    public void activateAbility(AbilityActivationContext context) {
        if (!ABILITY_CHORUS_BLINK.equals(context.abilityData().getId()) || context.stage() != AbilityActivationStage.START) {
            return;
        }
        Player player = context.player();
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        ItemStack stack = context.stack();
        AbilityData ability = context.abilityData();

        // Rank 2 残影回溯：折跃后 3 秒内再次激活可免费闪回原位
        List<Double> returnPos = stack.get(RLMDataComponents.RETURN_POS.get());
        if (ability.getRankModifierData("afterimage_return").isEnabled() && getSecondaryTimer(stack) > 0 && returnPos != null && returnPos.size() == 3) {
            Vec3 origin = player.position();
            Vec3 back = new Vec3(returnPos.get(0), returnPos.get(1), returnPos.get(2));
            player.teleportTo(back.x, back.y, back.z);
            player.fallDistance = 0.0F;
            setSecondaryTimer(stack, 0);
            stack.remove(RLMDataComponents.RETURN_POS.get());
            setAbilityCooldownSeconds(ability, ability.getStatData("cooldown").getValue());
            RLMCompatEffects.spawnBeamParticles(level, origin.add(0, 1.0D, 0), back.add(0, 1.0D, 0), 14, ParticleTypes.REVERSE_PORTAL);
            level.playSound(null, player.blockPosition(), SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.PLAYERS, 0.9F, 1.35F);
            return;
        }

        double range = RLMConfig.scaleRadius(ability.getStatData("range").getValue());
        Vec3 startPos = player.position();
        Vec3 dest = null;
        LivingEntity trackedTarget = findTrackedTarget(level, stack);

        if (trackedTarget != null && trackedTarget.isAlive() && trackedTarget.distanceTo(player) <= range) {
            Vec3 targetLook = trackedTarget.getLookAngle();
            Vec3 behindOffset = new Vec3(-targetLook.x, 0.0D, -targetLook.z);
            if (behindOffset.lengthSqr() < 0.01D) {
                behindOffset = startPos.subtract(trackedTarget.position()).multiply(1.0D, 0.0D, 1.0D);
            }
            behindOffset = behindOffset.normalize().scale(1.6D);
            dest = findSafeStandPos(level, trackedTarget.position().add(behindOffset));
            // 激活下一次攻击必定强化背刺
            setFlag(stack, true);
        } else {
            // 无标记目标时沿视线方向短距穿墙闪烁
            double shortDist = Math.min(8.0D, range * 0.55D);
            Vec3 candidate = player.position().add(player.getLookAngle().normalize().scale(shortDist));
            dest = findSafeStandPos(level, candidate);
        }

        if (dest == null) {
            return;
        }

        // 若开启 Rank 2 残影回溯，记录原位并暂不进入完整冷却，窗口期后自动过期
        if (ability.getRankModifierData("afterimage_return").isEnabled()) {
            stack.set(RLMDataComponents.RETURN_POS.get(), List.of(startPos.x, startPos.y, startPos.z));
            int returnWindow = RLMConfig.scaleDurationTicks(RLMConfig.getInt(RLMConfig.CHORUS_RANK2_RETURN_WINDOW_TICKS, 60));
            setSecondaryTimer(stack, returnWindow);
            setAbilityCooldownSeconds(ability, 0.4D);
        } else {
            setAbilityCooldownSeconds(ability, ability.getStatData("cooldown").getValue());
        }

        player.teleportTo(dest.x, dest.y, dest.z);
        player.fallDistance = 0.0F;
        if (trackedTarget != null && trackedTarget.isAlive()) {
            // 折跃到背后时自动朝向目标方便衔接背刺
            Vec3 lookDir = trackedTarget.getEyePosition().subtract(player.getEyePosition()).normalize();
            float yaw = (float) (Math.atan2(lookDir.z, lookDir.x) * (180.0D / Math.PI)) - 90.0F;
            player.setYRot(yaw);
            player.setYHeadRot(yaw);
        }

        RLMCompatEffects.spawnBeamParticles(level, startPos.add(0, 1.0D, 0), dest.add(0, 1.0D, 0), 16, ParticleTypes.PORTAL);
        level.playSound(null, player.blockPosition(), SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.PLAYERS, 0.9F, 1.05F);
        ability.getStatisticData().getMetricData("blinks_used").addValue(1D);
        getRelicData(player, stack).getLevelingData().addExperience(ABILITY_CHORUS_BLINK, "chorus_blink", 2.5D);
    }

    private static LivingEntity findTrackedTarget(ServerLevel level, ItemStack stack) {
        String raw = stack.get(RLMDataComponents.TARGET_UUID.get());
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        try {
            Entity entity = level.getEntity(UUID.fromString(raw));
            return entity instanceof LivingEntity living ? living : null;
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private static Vec3 findSafeStandPos(ServerLevel level, Vec3 target) {
        BlockPos base = BlockPos.containing(target);
        for (int dy = 0; dy <= 3; dy++) {
            BlockPos feet = base.above(dy);
            if (!level.getBlockState(feet).blocksMotion() && !level.getBlockState(feet.above()).blocksMotion()) {
                return new Vec3(feet.getX() + 0.5D, feet.getY(), feet.getZ() + 0.5D);
            }
        }
        return target;
    }

    @EventBusSubscriber(modid = RelicsLMCompat.MOD_ID)
    public static class Events {
        // 按尝试传送的生物节流反噬伤害与统计，避免末影人受击后同刻循环尝试传送导致递归或瞬杀
        private static final Map<LivingEntity, Long> LAST_TELEPORT_PUNISH_TICK = new WeakHashMap<>();

        @SubscribeEvent
        public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
            LivingEntity target = event.getEntity();
            if (target.level().isClientSide() || event.getAmount() <= 0.0F) {
                return;
            }
            if (!(event.getSource().getEntity() instanceof LivingEntity attacker) || attacker == target) {
                return;
            }
            for (var entry : RelicStacks.of(attacker, RLMItems.CHORUS_BLINK_RING.get(), ABILITY_CHORUS_BLINK)) {
                ChorusBlinkRingItem relic = (ChorusBlinkRingItem) entry.relic();
                ItemStack stack = entry.stack();

                // 记住最近攻击目标
                stack.set(RLMDataComponents.TARGET_UUID.get(), target.getUUID().toString());
                relic.setTimer(stack, RLMConfig.scaleDurationTicks(RLMConfig.getInt(RLMConfig.CHORUS_TARGET_MARK_DURATION_TICKS, 200)));

                // 折跃后首次近战斩击必定暴击增伤并施加紫颂侵染
                if (relic.getFlag(stack)) {
                    relic.setFlag(stack, false);
                    float bonus = (float) entry.stackedStat("backstab_bonus");
                    float extra = (float) RLMConfig.scaleDamage(event.getAmount() * bonus);
                    event.setAmount(event.getAmount() + extra);
                    int infectionTicks = RLMConfig.scaleDurationTicks(RLMConfig.getInt(RLMConfig.CHORUS_BACKSTAB_INFECTION_TICKS, 140));
                    if (infectionTicks > 0) {
                        RLMCompatEffects.applyHarmfulEffect(target, RLMCompatEffects.CHORUS_INFECTION, infectionTicks, 0, attacker, stack, ABILITY_CHORUS_BLINK);
                    }

                    entry.addMetric("backstabs_landed", 1D);
                    entry.addExperience("backstab", 4D);
                    if (target.level() instanceof ServerLevel level) {
                        level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + 1.0D, target.getZ(), 14, 0.4D, 0.4D, 0.4D, 0.08D);
                    }
                }
                break;
            }
        }

        @SubscribeEvent
        public static void onEntityTeleport(EntityTeleportEvent event) {
            // 不拦截管理员 /tp 与 /spreadplayers 指令
            if (event instanceof EntityTeleportEvent.TeleportCommand
                    || event instanceof EntityTeleportEvent.SpreadPlayersCommand) {
                return;
            }
            if (!(event.getEntity() instanceof LivingEntity target)
                    || !(target.level() instanceof ServerLevel level)
                    || !target.isAlive()) {
                return;
            }

            for (ServerPlayer player : level.players()) {
                if (!player.isAlive() || player.isSpectator() || player == target) {
                    continue;
                }
                for (var entry : RelicStacks.of(player, RLMItems.CHORUS_BLINK_RING.get(), ABILITY_CHORUS_BLOOM)) {
                    double radius = RLMConfig.scaleRadius(entry.stat("radius"));
                    if (player.distanceToSqr(target) > radius * radius) {
                        continue;
                    }
                    if (!TargetingUtils.canHarm(player, target, entry.ability())) {
                        continue;
                    }

                    // 立即阻止本次传送
                    event.setCanceled(true);

                    long now = level.getGameTime();
                    long punishCd = RLMConfig.scaleCooldownTicks(RLMConfig.getInt(RLMConfig.CHORUS_TELEPORT_PUNISH_COOLDOWN_TICKS, (int) TELEPORT_PUNISH_COOLDOWN_TICKS));
                    Long last = LAST_TELEPORT_PUNISH_TICK.get(target);
                    if (last != null && now - last < punishCd) {
                        return;
                    }
                    // 在调用 hurt 之前先写入时间戳，防止末影人受伤瞬间再次尝试传送引发递归
                    LAST_TELEPORT_PUNISH_TICK.put(target, now);

                    entry.addMetric("blooms_triggered", 1.0D);
                    entry.addExperience("chorus_bloom", 4.0D);

                    // 品阶 4：尝试传送的生物受到最大生命比例伤害
                    if (entry.rank("resonant_bloom")) {
                        float punishRatio = (float) RLMConfig.getDouble(RLMConfig.CHORUS_RANK4_TELEPORT_PUNISH_RATIO, RANK4_TELEPORT_PUNISH_RATIO);
                        float punishDamage = (float) RLMConfig.scaleDamage(target.getMaxHealth() * punishRatio);
                        if (punishDamage > 0.0F && target.hurt(level.damageSources().indirectMagic(player, player), punishDamage)) {
                            entry.addMetric("bloom_damage", punishDamage);
                            entry.addExperience("chorus_bloom", Math.min(8.0D, punishDamage * 0.25D));
                        }
                    }

                    RLMCompatEffects.spawnRingParticles(level, target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D), 1.2D, 16, ParticleTypes.REVERSE_PORTAL);
                    level.playSound(null, target.blockPosition(), SoundEvents.ENDERMAN_STARE, SoundSource.PLAYERS, 0.55F, 1.4F);
                    return;
                }
            }
        }
    }
}
