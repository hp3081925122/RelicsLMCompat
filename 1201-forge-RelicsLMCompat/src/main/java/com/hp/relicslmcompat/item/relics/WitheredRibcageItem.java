package com.hp.relicslmcompat.item.relics;

import com.hp.relicslmcompat.RLMConfig;
import com.hp.relicslmcompat.RelicsLMCompat;
import com.hp.relicslmcompat.init.RLMItems;
import com.hp.relicslmcompat.item.base.RLMRelicItem;
import com.hp.relicslmcompat.util.RLMCompatEffects;
import com.hp.relicslmcompat.util.RLMRelicHelper;
import it.hurts.sskirillss.relics.items.relics.base.data.RelicData;
import it.hurts.sskirillss.relics.items.relics.base.data.leveling.AbilitiesData;
import it.hurts.sskirillss.relics.items.relics.base.data.leveling.AbilityData;
import it.hurts.sskirillss.relics.items.relics.base.data.leveling.LevelingData;
import it.hurts.sskirillss.relics.items.relics.base.data.leveling.StatData;
import it.hurts.sskirillss.relics.items.relics.base.data.leveling.misc.UpgradeOperation;
import it.hurts.sskirillss.relics.utils.MathUtils;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import top.theillusivec4.curios.api.SlotContext;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * 怨骨肋笼（凋零恶煞专属遗物，back）。
 * 一技能（凋零引爆，ID 保留 death_ward）：攻击叠加凋零等级；蹲下攻击引爆凋零造成 2×凋零等级 真实伤害；品阶 2（4 级）每次攻击延长 1 秒凋零；品阶 5（10 级）引爆伤害超目标 50% 最大生命直接斩杀。
 * 二技能（凋零汲取，ID 保留 wither_siphon）：每 2 秒使周围带凋零敌人等级 +1 并按「凋零等级 / 5」回复生命；品阶 4（8 级）同时延长 1 秒持续时间。
 */
public class WitheredRibcageItem extends RLMRelicItem {
    public static final String ABILITY_DEATH_WARD = "death_ward";
    public static final String ABILITY_WITHER_SIPHON = "wither_siphon";

    private static final int MAX_WITHER_AMPLIFIER = 120;
    private static final int EXTEND_DURATION_TICKS = 20;
    private static final int SIPHON_INTERVAL_TICKS = 40;

    @Override
    public RelicData constructDefaultRelicData() {
        return RelicData.builder()
                .abilities(AbilitiesData.builder()
                        .ability(AbilityData.builder(ABILITY_DEATH_WARD)
                                .maxLevel(10)
                                .stat(StatData.builder("base_duration")
                                        .initialValue(4.0D, 6.0D)
                                        .upgradeModifier(UpgradeOperation.ADD, 0.5D)
                                        .thresholdValue(3.0D, 12.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .build())
                        .ability(AbilityData.builder(ABILITY_WITHER_SIPHON)
                                .requiredLevel(3)
                                .maxLevel(10)
                                .stat(StatData.builder("radius")
                                        .initialValue(5.0D, 6.5D)
                                        .upgradeModifier(UpgradeOperation.ADD, 0.45D)
                                        .thresholdValue(4.0D, 12.0D)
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
        if (entity == null || !(entity.level() instanceof ServerLevel level)) {
            return;
        }
        if (!canUseAbility(stack, ABILITY_WITHER_SIPHON)) {
            return;
        }

        int siphonInterval = Math.max(5, (int) RLMConfig.scaleCooldownTicks(RLMConfig.getInt(RLMConfig.WITHERED_SIPHON_INTERVAL_TICKS, SIPHON_INTERVAL_TICKS)));
        if (entity.tickCount % siphonInterval == 0) {
            double radius = RLMConfig.scaleRadius(getAbilityValue(stack, ABILITY_WITHER_SIPHON, "radius"));
            boolean rank4Extend = isRankUnlocked(stack, ABILITY_WITHER_SIPHON, 4);
            int maxWitherAmp = RLMConfig.getInt(RLMConfig.WITHERED_MAX_WITHER_AMPLIFIER, MAX_WITHER_AMPLIFIER);
            int extendTicks = RLMConfig.scaleDurationTicks(RLMConfig.getInt(RLMConfig.WITHERED_RANK4_SIPHON_EXTEND_TICKS, EXTEND_DURATION_TICKS));
            float healDivisor = (float) Math.max(0.1D, RLMConfig.getDouble(RLMConfig.WITHERED_SIPHON_HEAL_DIVISOR, 5.0D));
            float totalHeal = 0.0F;
            int affectedCount = 0;

            for (LivingEntity target : RLMCompatEffects.findHarmableTargets(entity, entity.position(), radius)) {
                MobEffectInstance wither = target.getEffect(MobEffects.WITHER);
                if (wither == null) {
                    continue;
                }
                int nextAmp = Math.min(maxWitherAmp, wither.getAmplifier() + 1);
                int nextDuration = wither.isInfiniteDuration()
                        ? MobEffectInstance.INFINITE_DURATION
                        : wither.getDuration() + (rank4Extend ? extendTicks : 0);

                target.addEffect(new MobEffectInstance(
                        MobEffects.WITHER,
                        nextDuration,
                        nextAmp,
                        wither.isAmbient(),
                        wither.isVisible(),
                        wither.showIcon()
                ), entity);

                int newWitherLevel = nextAmp + 1;
                totalHeal += newWitherLevel / healDivisor;
                affectedCount++;
                RLMCompatEffects.spawnBeamParticles(level, target.getEyePosition(), entity.getEyePosition(), 8, ParticleTypes.SMOKE);
            }

            if (affectedCount > 0) {
                if (totalHeal > 0.0F) {
                    entity.heal(totalHeal);
                }
                addExperienceSafe(entity, stack, Math.min(6.0D, affectedCount * 1.5D));
            }
        }
    }

    @Mod.EventBusSubscriber(modid = RelicsLMCompat.MOD_ID)
    public static class WitheredRibcageEvents {
        private static final Map<LivingEntity, Float> PENDING_TRUE_DAMAGE = new WeakHashMap<>();

        @SubscribeEvent(priority = EventPriority.LOWEST)
        public static void onLivingDamageTrueLock(LivingDamageEvent event) {
            Float exact = PENDING_TRUE_DAMAGE.get(event.getEntity());
            if (exact != null) {
                event.setAmount(exact);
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
            if (PENDING_TRUE_DAMAGE.containsKey(target) || event.getSource().is(DamageTypes.WITHER)) {
                return;
            }
            if (!(event.getSource().getEntity() instanceof LivingEntity attacker) || attacker == target) {
                return;
            }

            for (var entry : RLMRelicHelper.findEquipped(attacker, RLMItems.WITHERED_RIBCAGE.get(), ABILITY_DEATH_WARD)) {
                if (!RLMRelicHelper.canHarm(attacker, target)) {
                    continue;
                }

                MobEffectInstance existing = target.getEffect(MobEffects.WITHER);

                // 蹲下攻击且目标已有凋零：引爆凋零造成每级真实伤害；品阶 5（10 级）超过目标最大生命阈值直接斩杀
                if (attacker.isShiftKeyDown() && existing != null) {
                    int witherLevel = existing.getAmplifier() + 1;
                    double perLevelDmg = RLMConfig.getDouble(RLMConfig.WITHERED_DETONATE_DAMAGE_PER_LEVEL, 2.0D);
                    float detonateDamage = (float) RLMConfig.scaleDamage(perLevelDmg * witherLevel);
                    float executeRatio = (float) RLMConfig.getDouble(RLMConfig.WITHERED_RANK5_EXECUTE_THRESHOLD_RATIO, 0.50D);
                    boolean execute = entry.rank(5) && detonateDamage > target.getMaxHealth() * executeRatio;

                    target.removeEffect(MobEffects.WITHER);
                    applyWitherDetonation(level, attacker, target, detonateDamage, execute);

                    level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(), 24, 0.45D, 0.55D, 0.45D, 0.08D);
                    level.sendParticles(ParticleTypes.SMOKE, target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(), 18, 0.4D, 0.5D, 0.4D, 0.05D);
                    level.playSound(null, target.blockPosition(), execute ? SoundEvents.WITHER_DEATH : SoundEvents.WITHER_SHOOT, SoundSource.PLAYERS, 0.85F, execute ? 1.15F : 0.9F);

                    entry.addExperience(attacker, Math.min(12.0D, 3.0D + detonateDamage * 0.25D));
                    break;
                }

                // 普通攻击：首次附加凋零 I，已有凋零则等级 +1；品阶 2（4 级）每次攻击延长持续时间
                int baseTicks = RLMConfig.scaleDurationTicks(Math.max(40, (int) Math.round(entry.stat("base_duration") * 20.0D)));
                boolean extendRank2 = entry.rank(2);
                int maxWitherAmp = RLMConfig.getInt(RLMConfig.WITHERED_MAX_WITHER_AMPLIFIER, MAX_WITHER_AMPLIFIER);
                int extendTicks = RLMConfig.scaleDurationTicks(RLMConfig.getInt(RLMConfig.WITHERED_RANK2_EXTEND_TICKS, EXTEND_DURATION_TICKS));

                if (existing == null) {
                    int duration = baseTicks + (extendRank2 ? extendTicks : 0);
                    target.addEffect(new MobEffectInstance(MobEffects.WITHER, duration, 0, false, true, true), attacker);
                } else {
                    int nextAmp = Math.min(maxWitherAmp, existing.getAmplifier() + 1);
                    int nextDuration = existing.isInfiniteDuration()
                            ? MobEffectInstance.INFINITE_DURATION
                            : existing.getDuration() + (extendRank2 ? extendTicks : 0);
                    target.addEffect(new MobEffectInstance(
                            MobEffects.WITHER,
                            nextDuration,
                            nextAmp,
                            existing.isAmbient(),
                            existing.isVisible(),
                            existing.showIcon()
                    ), attacker);
                }

                entry.addExperience(attacker, 1.5D);
                break;
            }
        }

        private static void applyWitherDetonation(ServerLevel level, LivingEntity attacker, LivingEntity target,
                                                  float detonateDamage, boolean execute) {
            if (target instanceof Player player && (player.isCreative() || player.isSpectator())) {
                return;
            }
            DamageSource trueSource = new DamageSource(
                    level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.GENERIC_KILL),
                    attacker
            );
            float applied = execute
                    ? Math.max(detonateDamage, target.getHealth() + target.getAbsorptionAmount() + 1000.0F)
                    : detonateDamage;

            PENDING_TRUE_DAMAGE.put(target, applied);
            try {
                target.invulnerableTime = 0;
                target.hurt(trueSource, applied);
                if (execute && target.isAlive()) {
                    target.setHealth(0.0F);
                    target.die(trueSource);
                }
            } finally {
                PENDING_TRUE_DAMAGE.remove(target);
            }
        }
    }
}
