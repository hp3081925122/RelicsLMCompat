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
import net.miauczel.legendary_monsters.effect.ModEffects;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import top.theillusivec4.curios.api.SlotContext;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * 永冻霜心（霜冻傀儡专属遗物，necklace）。
 * 一技能（永冻护体，ID 保留 glacial_buildup）：主动为自身施加 1 级冻结效果持续 30 秒；受击时每级冻结降低一定比例伤害并使冻结等级 +1；品阶 2（4 级）可在细雪上行走。
 * 二技能（永冻霜蚀，ID 保留 frost_spikes）：攻击使目标最大生命值减少 1%（可叠加至上限），冷却 2 秒；品阶 4（8 级）冷却缩减为 1 秒。
 */
public class PermafrostHeartItem extends RLMRelicItem {
    public static final String ABILITY_GLACIAL_BUILDUP = "glacial_buildup";
    public static final String ABILITY_FROST_SPIKES = "frost_spikes";

    private static final int FREEZE_BUFF_DURATION_TICKS = 600;
    private static final int MAX_FREEZE_AMPLIFIER = 9;
    private static final double MAX_DAMAGE_REDUCTION = 0.80D;

    private static final UUID MAX_HP_SHRED_UUID = RLMRelicHelper.uuidFor("permafrost_heart/max_hp_shred");
    private static final double HP_SHRED_PER_HIT = 0.01D;
    private static final long BASE_SHRED_COOLDOWN_TICKS = 40L;
    private static final long RANK4_SHRED_COOLDOWN_TICKS = 20L;

    @Override
    public RelicData constructDefaultRelicData() {
        return RelicData.builder()
                .abilities(AbilitiesData.builder()
                        .ability(AbilityData.builder(ABILITY_GLACIAL_BUILDUP)
                                .maxLevel(10)
                                .active(CastData.builder()
                                        .type(CastType.INSTANTANEOUS)
                                        .build())
                                .stat(StatData.builder("reduction_per_level")
                                        .initialValue(0.05D, 0.08D)
                                        .upgradeModifier(UpgradeOperation.ADD, 0.005D)
                                        .thresholdValue(0.02D, 0.25D)
                                        .formatValue(v -> (int) MathUtils.round(v * 100.0D, 0))
                                        .build())
                                .stat(StatData.builder("cooldown")
                                        .initialValue(45.0D, 40.0D)
                                        .upgradeModifier(UpgradeOperation.ADD, -1.25D)
                                        .thresholdValue(10.0D, 90.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .build())
                        .ability(AbilityData.builder(ABILITY_FROST_SPIKES)
                                .requiredLevel(3)
                                .maxLevel(10)
                                .stat(StatData.builder("max_reduction")
                                        .initialValue(0.15D, 0.25D)
                                        .upgradeModifier(UpgradeOperation.ADD, 0.03D)
                                        .thresholdValue(0.05D, 0.60D)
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

    @Override
    public boolean canWalkOnPowderedSnow(SlotContext slotContext, ItemStack stack) {
        return slotContext.entity() != null && isRankUnlocked(stack, ABILITY_GLACIAL_BUILDUP, 2);
    }

    @Override
    public void castActiveAbility(ItemStack stack, Player player, String ability, CastType type, CastStage stage) {
        if (!ABILITY_GLACIAL_BUILDUP.equals(ability) || stage != CastStage.START) {
            return;
        }
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        if (isAbilityOnCooldown(stack, ABILITY_GLACIAL_BUILDUP)) {
            return;
        }

        setAbilityCooldownSeconds(stack, ABILITY_GLACIAL_BUILDUP, getAbilityValue(stack, ABILITY_GLACIAL_BUILDUP, "cooldown"));

        // 为佩戴者施加 1 级（amplifier = 0）冰冻 buff，时长读取配置
        int freezeDuration = RLMConfig.scaleDurationTicks(RLMConfig.getInt(RLMConfig.PERMAFROST_FREEZE_DURATION_TICKS, FREEZE_BUFF_DURATION_TICKS));
        player.addEffect(new MobEffectInstance(ModEffects.FREEZE.get(), freezeDuration, 0, false, true, true));
        RLMCompatEffects.spawnRingParticles(level, player.position().add(0.0D, 0.8D, 0.0D), 1.2D, 18, ParticleTypes.SNOWFLAKE);
        level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 0.85F, 1.2F);
        addExperienceSafe(player, stack, 4.0D);
    }

    @Mod.EventBusSubscriber(modid = RelicsLMCompat.MOD_ID)
    public static class PermafrostHeartEvents {
        private static final Map<LivingEntity, Long> LAST_SHRED_TICK = new WeakHashMap<>();

        @SubscribeEvent
        public static void onLivingHurt(LivingHurtEvent event) {
            LivingEntity victim = event.getEntity();
            if (victim.level().isClientSide()
                    || event.getAmount() <= 0.0F
                    || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                return;
            }

            MobEffectInstance freeze = victim.getEffect(ModEffects.FREEZE.get());
            if (freeze == null) {
                return;
            }

            for (var entry : RLMRelicHelper.findEquipped(victim, RLMItems.PERMAFROST_HEART.get(), ABILITY_GLACIAL_BUILDUP)) {
                int freezeLevel = freeze.getAmplifier() + 1;
                double perLevel = entry.stat("reduction_per_level");
                double maxReduction = RLMConfig.getDouble(RLMConfig.PERMAFROST_MAX_DAMAGE_REDUCTION, MAX_DAMAGE_REDUCTION);
                int maxAmp = RLMConfig.getInt(RLMConfig.PERMAFROST_MAX_FREEZE_AMPLIFIER, MAX_FREEZE_AMPLIFIER);
                double totalReduction = Math.min(maxReduction, freezeLevel * perLevel);
                float blocked = (float) (event.getAmount() * totalReduction);
                if (blocked > 0.0F) {
                    event.setAmount(Math.max(0.0F, event.getAmount() - blocked));
                }
                entry.addExperience(victim, Math.min(6.0D, 1.0D + blocked * 0.4D));

                // 排除无来源的环境冻伤防止自触发无限叠层；其余受击均使冰冻等级 +1（保留原剩余时长）
                boolean selfEnvFreeze = event.getSource().is(DamageTypeTags.IS_FREEZING) && event.getSource().getEntity() == null;
                if (!selfEnvFreeze && freeze.getAmplifier() < maxAmp) {
                    MobEffectInstance upgraded = new MobEffectInstance(
                            ModEffects.FREEZE.get(),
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

        @SubscribeEvent(priority = EventPriority.LOW)
        public static void onLivingDamage(LivingDamageEvent event) {
            if (event.isCanceled() || event.getAmount() <= 0.0F) {
                return;
            }
            LivingEntity target = event.getEntity();
            if (!(target.level() instanceof ServerLevel level) || !target.isAlive()) {
                return;
            }
            if (!(event.getSource().getEntity() instanceof LivingEntity attacker) || attacker == target) {
                return;
            }

            for (var entry : RLMRelicHelper.findEquipped(attacker, RLMItems.PERMAFROST_HEART.get(), ABILITY_FROST_SPIKES)) {
                if (!RLMRelicHelper.canHarm(attacker, target)) {
                    continue;
                }

                long now = level.getGameTime();
                long baseCd = entry.rank(4)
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
                AttributeModifier existing = maxHpAttr.getModifier(MAX_HP_SHRED_UUID);
                double currentShred = existing == null ? 0.0D : Math.max(0.0D, -existing.getAmount());
                double nextShred = Math.min(maxCap, currentShred + shredPerHit);
                if (nextShred <= currentShred + 1.0E-6D) {
                    break;
                }

                RLMRelicHelper.setPermanentModifier(target, Attributes.MAX_HEALTH, MAX_HP_SHRED_UUID,
                        "relics_lm_compat:permafrost_max_hp_shred", -nextShred, AttributeModifier.Operation.MULTIPLY_TOTAL);
                float afterMax = target.getMaxHealth();
                if (target.getHealth() > afterMax) {
                    target.setHealth(afterMax);
                }

                LAST_SHRED_TICK.put(attacker, now);
                entry.addExperience(attacker, 3.0D);
                level.sendParticles(ParticleTypes.SNOWFLAKE, target.getX(), target.getY() + target.getBbHeight() * 0.6D, target.getZ(), 6, 0.3D, 0.3D, 0.3D, 0.02D);
                break;
            }
        }
    }
}
