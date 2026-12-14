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
import it.hurts.sskirillss.relics.utils.NBTUtils;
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
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import top.theillusivec4.curios.api.SlotContext;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * 紫颂折跃戒（紫颂遣使专属遗物，ring）。
 * 技能 1（紫颂追猎，ID 保留 chorus_blink）：记住最近攻击目标 10 秒，主动瞬移至其背后并强化下次斩击附带紫颂侵染；品阶 2（4 级）3 秒内免费闪回原位。
 * 技能 2（空间锚定，ID 保留 chorus_bloom）：阻止周围生物进行传送；品阶 4（8 级）每次有生物尝试传送造成 20% 最大生命伤害。
 */
public class ChorusBlinkRingItem extends RLMRelicItem {
    public static final String ABILITY_CHORUS_BLINK = "chorus_blink";
    public static final String ABILITY_CHORUS_BLOOM = "chorus_bloom";

    private static final String NBT_TARGET_UUID = "rlm_target_uuid";
    private static final String NBT_RETURN_POS = "rlm_return_pos";
    private static final float RANK4_TELEPORT_PUNISH_RATIO = 0.20F;
    private static final long TELEPORT_PUNISH_COOLDOWN_TICKS = 20L;

    @Override
    public RelicData constructDefaultRelicData() {
        return RelicData.builder()
                .abilities(AbilitiesData.builder()
                        .ability(AbilityData.builder(ABILITY_CHORUS_BLINK)
                                .maxLevel(10)
                                .active(CastData.builder()
                                        .type(CastType.INSTANTANEOUS)
                                        .build())
                                .stat(StatData.builder("range")
                                        .initialValue(10.0D, 14.0D)
                                        .upgradeModifier(UpgradeOperation.ADD, 1.2D)
                                        .thresholdValue(8.0D, 28.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .stat(StatData.builder("backstab_bonus")
                                        .initialValue(0.35D, 0.55D)
                                        .upgradeModifier(UpgradeOperation.ADD, 0.07D)
                                        .thresholdValue(0.20D, 1.50D)
                                        .formatValue(v -> (int) MathUtils.round(v * 100.0D, 0))
                                        .build())
                                .stat(StatData.builder("cooldown")
                                        .initialValue(10.0D, 7.5D)
                                        .upgradeModifier(UpgradeOperation.ADD, -0.55D)
                                        .thresholdValue(1.5D, 25.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .build())
                        .ability(AbilityData.builder(ABILITY_CHORUS_BLOOM)
                                .requiredLevel(3)
                                .maxLevel(10)
                                .stat(StatData.builder("radius")
                                        .initialValue(8.0D, 12.0D)
                                        .upgradeModifier(UpgradeOperation.ADD, 1.0D)
                                        .thresholdValue(6.0D, 24.0D)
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

        int markTimer = getTimer(stack);
        if (markTimer > 0) {
            if (markTimer == 1) {
                NBTUtils.clearTag(stack, NBT_TARGET_UUID);
            }
            setTimer(stack, markTimer - 1);
        }

        int returnTimer = getSecondaryTimer(stack);
        if (returnTimer > 0) {
            if (returnTimer == 1) {
                NBTUtils.clearTag(stack, NBT_RETURN_POS);
            }
            setSecondaryTimer(stack, returnTimer - 1);
        }
    }

    @Override
    public void castActiveAbility(ItemStack stack, Player player, String ability, CastType type, CastStage stage) {
        if (!ABILITY_CHORUS_BLINK.equals(ability) || stage != CastStage.START) {
            return;
        }
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        if (isAbilityOnCooldown(stack, ABILITY_CHORUS_BLINK)) {
            return;
        }

        // 品阶 2（4 级）残影回溯：折跃后 3 秒内再次激活可免费闪回原位
        String rawReturnPos = NBTUtils.getString(stack, NBT_RETURN_POS, "");
        if (isRankUnlocked(stack, ABILITY_CHORUS_BLINK, 2) && getSecondaryTimer(stack) > 0 && !rawReturnPos.isEmpty()) {
            Vec3 back = NBTUtils.parsePosition(rawReturnPos);
            if (back != null) {
                Vec3 origin = player.position();
                player.teleportTo(back.x, back.y, back.z);
                player.fallDistance = 0.0F;
                setSecondaryTimer(stack, 0);
                NBTUtils.clearTag(stack, NBT_RETURN_POS);
                setAbilityCooldownSeconds(stack, ABILITY_CHORUS_BLINK, getAbilityValue(stack, ABILITY_CHORUS_BLINK, "cooldown"));
                RLMCompatEffects.spawnBeamParticles(level, origin.add(0, 1.0D, 0), back.add(0, 1.0D, 0), 14, ParticleTypes.REVERSE_PORTAL);
                level.playSound(null, player.blockPosition(), SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.PLAYERS, 0.9F, 1.35F);
                return;
            }
        }

        double range = RLMConfig.scaleRadius(getAbilityValue(stack, ABILITY_CHORUS_BLINK, "range"));
        Vec3 startPos = player.position();
        Vec3 dest;
        LivingEntity trackedTarget = findTrackedTarget(level, stack);

        if (trackedTarget != null && trackedTarget.isAlive() && trackedTarget.distanceTo(player) <= range) {
            Vec3 targetLook = trackedTarget.getLookAngle();
            Vec3 behindOffset = new Vec3(-targetLook.x, 0.0D, -targetLook.z);
            if (behindOffset.lengthSqr() < 0.01D) {
                behindOffset = startPos.subtract(trackedTarget.position()).multiply(1.0D, 0.0D, 1.0D);
            }
            behindOffset = behindOffset.normalize().scale(1.6D);
            dest = findSafeStandPos(level, trackedTarget.position().add(behindOffset));
            setFlag(stack, true);
        } else {
            double shortDist = Math.min(8.0D, range * 0.55D);
            Vec3 candidate = player.position().add(player.getLookAngle().normalize().scale(shortDist));
            dest = findSafeStandPos(level, candidate);
        }

        if (dest == null) {
            return;
        }

        if (isRankUnlocked(stack, ABILITY_CHORUS_BLINK, 2)) {
            NBTUtils.setString(stack, NBT_RETURN_POS, NBTUtils.writePosition(startPos));
            int returnWindow = RLMConfig.scaleDurationTicks(RLMConfig.getInt(RLMConfig.CHORUS_RANK2_RETURN_WINDOW_TICKS, 60));
            setSecondaryTimer(stack, returnWindow);
            setAbilityCooldownSeconds(stack, ABILITY_CHORUS_BLINK, 0.4D);
        } else {
            setAbilityCooldownSeconds(stack, ABILITY_CHORUS_BLINK, getAbilityValue(stack, ABILITY_CHORUS_BLINK, "cooldown"));
        }

        player.teleportTo(dest.x, dest.y, dest.z);
        player.fallDistance = 0.0F;
        if (trackedTarget != null && trackedTarget.isAlive()) {
            Vec3 lookDir = trackedTarget.getEyePosition().subtract(player.getEyePosition()).normalize();
            float yaw = (float) (Math.atan2(lookDir.z, lookDir.x) * (180.0D / Math.PI)) - 90.0F;
            player.setYRot(yaw);
            player.setYHeadRot(yaw);
        }

        RLMCompatEffects.spawnBeamParticles(level, startPos.add(0, 1.0D, 0), dest.add(0, 1.0D, 0), 16, ParticleTypes.PORTAL);
        level.playSound(null, player.blockPosition(), SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.PLAYERS, 0.9F, 1.05F);
        addExperienceSafe(player, stack, 2.5D);
    }

    private static LivingEntity findTrackedTarget(ServerLevel level, ItemStack stack) {
        String raw = NBTUtils.getString(stack, NBT_TARGET_UUID, "");
        if (raw.isEmpty()) {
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

    @Mod.EventBusSubscriber(modid = RelicsLMCompat.MOD_ID)
    public static class ChorusBlinkEvents {
        private static final Map<LivingEntity, Long> LAST_TELEPORT_PUNISH_TICK = new WeakHashMap<>();

        @SubscribeEvent
        public static void onLivingHurt(LivingHurtEvent event) {
            LivingEntity target = event.getEntity();
            if (target.level().isClientSide() || event.getAmount() <= 0.0F) {
                return;
            }
            if (!(event.getSource().getEntity() instanceof LivingEntity attacker) || attacker == target) {
                return;
            }
            for (var entry : RLMRelicHelper.findEquipped(attacker, RLMItems.CHORUS_BLINK_RING.get(), ABILITY_CHORUS_BLINK)) {
                ChorusBlinkRingItem relic = entry.relic();
                ItemStack stack = entry.stack();

                // 记住最近攻击目标
                NBTUtils.setString(stack, NBT_TARGET_UUID, target.getUUID().toString());
                relic.setTimer(stack, RLMConfig.scaleDurationTicks(RLMConfig.getInt(RLMConfig.CHORUS_TARGET_MARK_DURATION_TICKS, 200)));

                // 折跃后首次近战斩击必定暴击增伤并施加紫颂侵染
                if (relic.getFlag(stack)) {
                    relic.setFlag(stack, false);
                    float bonus = (float) entry.stat("backstab_bonus");
                    float extra = (float) RLMConfig.scaleDamage(event.getAmount() * bonus);
                    event.setAmount(event.getAmount() + extra);
                    int infectionTicks = RLMConfig.scaleDurationTicks(RLMConfig.getInt(RLMConfig.CHORUS_BACKSTAB_INFECTION_TICKS, 140));
                    if (infectionTicks > 0) {
                        RLMCompatEffects.applyHarmfulEffect(target, RLMCompatEffects.CHORUS_INFECTION, infectionTicks, 0, attacker);
                    }

                    entry.addExperience(attacker, 4.0D);
                    if (target.level() instanceof ServerLevel level) {
                        level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + 1.0D, target.getZ(), 14, 0.4D, 0.4D, 0.4D, 0.08D);
                    }
                }
                break;
            }
        }

        @SubscribeEvent
        public static void onEntityTeleport(EntityTeleportEvent event) {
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
                for (var entry : RLMRelicHelper.findEquipped(player, RLMItems.CHORUS_BLINK_RING.get(), ABILITY_CHORUS_BLOOM)) {
                    double radius = RLMConfig.scaleRadius(entry.stat("radius"));
                    if (player.distanceToSqr(target) > radius * radius) {
                        continue;
                    }
                    if (!RLMRelicHelper.canHarm(player, target)) {
                        continue;
                    }

                    event.setCanceled(true);

                    long now = level.getGameTime();
                    long punishCd = RLMConfig.scaleCooldownTicks(RLMConfig.getInt(RLMConfig.CHORUS_TELEPORT_PUNISH_COOLDOWN_TICKS, (int) TELEPORT_PUNISH_COOLDOWN_TICKS));
                    Long last = LAST_TELEPORT_PUNISH_TICK.get(target);
                    if (last != null && now - last < punishCd) {
                        return;
                    }
                    LAST_TELEPORT_PUNISH_TICK.put(target, now);

                    entry.addExperience(player, 4.0D);

                    // 品阶 4（8 级）：尝试传送的生物受到最大生命比例伤害
                    if (entry.rank(4)) {
                        float punishRatio = (float) RLMConfig.getDouble(RLMConfig.CHORUS_RANK4_TELEPORT_PUNISH_RATIO, RANK4_TELEPORT_PUNISH_RATIO);
                        float punishDamage = (float) RLMConfig.scaleDamage(target.getMaxHealth() * punishRatio);
                        if (punishDamage > 0.0F && target.hurt(level.damageSources().indirectMagic(player, player), punishDamage)) {
                            entry.addExperience(player, Math.min(8.0D, punishDamage * 0.25D));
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
