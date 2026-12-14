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
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import top.theillusivec4.curios.api.SlotContext;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * 怨骨肋笼（凋零恶煞专属遗物，back）。
 * 一技能（凋零引爆，ID 保留 death_ward）：攻击为敌人施加凋零并每次提升 1 级凋零等级；蹲下攻击引爆凋零造成 2×凋零等级 的真实伤害。品阶 2 每次攻击延长 1 秒凋零持续时间；品阶 5 引爆伤害大于目标 50% 最大生命值时直接斩杀。
 * 二技能（凋零汲取，ID 保留 wither_siphon）：每 2 秒使周围带有凋零的敌人凋零等级 +1，并按每名敌人「凋零等级 / 5」回复佩戴者生命值；品阶 4 每 2 秒额外延长 1 秒凋零持续时间。
 */
public class WitheredRibcageItem extends RLMRelicItem {
    public static final String ABILITY_DEATH_WARD = "death_ward";
    public static final String ABILITY_WITHER_SIPHON = "wither_siphon";

    // 上限 120 防止药水等级在网络同步的 byte 字段中溢出变负
    private static final int MAX_WITHER_AMPLIFIER = 120;
    private static final int EXTEND_DURATION_TICKS = 20;
    private static final int SIPHON_INTERVAL_TICKS = 40;

    @Override
    public RelicTemplate constructDefaultRelicTemplate() {
        return RelicTemplate.builder()
                .abilities(AbilitiesTemplate.builder()
                        .ability(AbilityTemplate.builder(ABILITY_DEATH_WARD)
                                .rankModifier(2, "undead_dominion")
                                .rankModifier(5, "wither_execute")
                                .targeting(AbilityTargetingTemplate.builder()
                                        .selector(SelectorType.HARMFUL)
                                        .build())
                                .stat(AbilityStatTemplate.builder("base_duration")
                                        .stacking(StatStackingType.BEST)
                                        .initialValue(4.0D, 6.0D)
                                        .targetValue(RelicsScalingModels.LOGARITHMIC.get(), 10.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .experienceSources(ExperienceSourcesTemplate.builder()
                                        .source("death_defied")
                                        .build())
                                .statistic(AbilityStatisticTemplate.builder()
                                        .metric(AbilityMetricTemplate.builder("deaths_prevented")
                                                .formatValue(v -> String.valueOf(v.intValue()))
                                                .build())
                                        .build())
                                .research(ResearchTemplate.builder()
                                        .star(0, 11, 4).star(1, 11, 13).star(2, 11, 24)
                                        .star(3, 4, 10).star(4, 18, 10).star(5, 4, 19).star(6, 18, 19)
                                        .link(0, 1).link(1, 2).link(1, 3).link(1, 4).link(2, 5).link(2, 6)
                                        .build())
                                .build())
                        .ability(AbilityTemplate.builder(ABILITY_WITHER_SIPHON)
                                .requiredLevel(3)
                                .rankModifier(4, "wither_aura")
                                .targeting(AbilityTargetingTemplate.builder()
                                        .selector(SelectorType.HARMFUL)
                                        .build())
                                .stat(AbilityStatTemplate.builder("radius")
                                        .stacking(StatStackingType.BEST)
                                        .initialValue(5.0D, 6.5D)
                                        .targetValue(RelicsScalingModels.LOGARITHMIC.get(), 10.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .experienceSources(ExperienceSourcesTemplate.builder()
                                        .source("siphon_tick")
                                        .build())
                                .statistic(AbilityStatisticTemplate.builder()
                                        .metric(AbilityMetricTemplate.builder("life_siphoned")
                                                .formatValue(v -> String.valueOf(MathUtils.round(v, 1)))
                                                .build())
                                        .build())
                                .research(ResearchTemplate.builder()
                                        .star(0, 11, 5).star(1, 4, 15).star(2, 18, 15).star(3, 11, 25).star(4, 11, 15)
                                        .link(0, 4).link(1, 4).link(2, 4).link(3, 4)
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
        if (entity == null || !(entity.level() instanceof ServerLevel level)) {
            return;
        }

        AbilityData siphon = getRelicData(entity, stack).getAbilitiesData().getAbilityData(ABILITY_WITHER_SIPHON);
        if (siphon == null || !siphon.isAvailable()) {
            return;
        }

        // 按配置间隔使周围带有凋零的敌对生物凋零等级 +1，并按凋零等级 / 除数为佩戴者回血；品阶 4 额外延长凋零持续时间
        int siphonInterval = Math.max(5, (int) RLMConfig.scaleCooldownTicks(RLMConfig.getInt(RLMConfig.WITHERED_SIPHON_INTERVAL_TICKS, SIPHON_INTERVAL_TICKS)));
        if (entity.tickCount % siphonInterval == 0) {
            double radius = RLMConfig.scaleRadius(siphon.getStatData("radius").getValue());
            boolean rank4Extend = siphon.getRankModifierData("wither_aura").isEnabled();
            int maxWitherAmp = RLMConfig.getInt(RLMConfig.WITHERED_MAX_WITHER_AMPLIFIER, MAX_WITHER_AMPLIFIER);
            int extendTicks = RLMConfig.scaleDurationTicks(RLMConfig.getInt(RLMConfig.WITHERED_RANK4_SIPHON_EXTEND_TICKS, EXTEND_DURATION_TICKS));
            float healDivisor = (float) Math.max(0.1D, RLMConfig.getDouble(RLMConfig.WITHERED_SIPHON_HEAL_DIVISOR, 5.0D));
            float totalHeal = 0.0F;
            int affectedCount = 0;

            for (LivingEntity target : RLMCompatEffects.findHarmableTargets(entity, entity.position(), radius, stack, ABILITY_WITHER_SIPHON)) {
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
                    siphon.getStatisticData().getMetricData("life_siphoned").addValue(totalHeal);
                }
                getRelicData(entity, stack).getLevelingData().addExperience(ABILITY_WITHER_SIPHON, "siphon_tick", Math.min(6.0D, affectedCount * 1.5D));
            }
        }
    }

    @EventBusSubscriber(modid = RelicsLMCompat.MOD_ID)
    public static class Events {
        // 锁定本次凋零引爆的真实伤害数值，绕过护甲、抗性与保护附魔，同时防止递归触发
        private static final Map<LivingEntity, Float> PENDING_TRUE_DAMAGE = new WeakHashMap<>();

        @SubscribeEvent(priority = EventPriority.LOWEST)
        public static void onLivingDamagePre(LivingDamageEvent.Pre event) {
            Float exact = PENDING_TRUE_DAMAGE.get(event.getEntity());
            if (exact != null) {
                event.setNewDamage(exact);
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
            if (PENDING_TRUE_DAMAGE.containsKey(target) || event.getSource().is(DamageTypes.WITHER)) {
                return;
            }
            if (!(event.getSource().getEntity() instanceof LivingEntity attacker) || attacker == target) {
                return;
            }

            for (var entry : RelicStacks.of(attacker, RLMItems.WITHERED_RIBCAGE.get(), ABILITY_DEATH_WARD)) {
                if (!TargetingUtils.canHarm(attacker, target, entry.ability())) {
                    continue;
                }

                MobEffectInstance existing = target.getEffect(MobEffects.WITHER);

                // 蹲下攻击且目标已有凋零：引爆凋零造成每级真实伤害；品阶 5 超过目标最大生命阈值时直接斩杀
                if (attacker.isShiftKeyDown() && existing != null) {
                    int witherLevel = existing.getAmplifier() + 1;
                    double perLevelDmg = RLMConfig.getDouble(RLMConfig.WITHERED_DETONATE_DAMAGE_PER_LEVEL, 2.0D);
                    float detonateDamage = (float) RLMConfig.scaleDamage(perLevelDmg * witherLevel);
                    float executeRatio = (float) RLMConfig.getDouble(RLMConfig.WITHERED_RANK5_EXECUTE_THRESHOLD_RATIO, 0.50D);
                    boolean execute = entry.rank("wither_execute") && detonateDamage > target.getMaxHealth() * executeRatio;

                    target.removeEffect(MobEffects.WITHER);
                    applyWitherDetonation(level, attacker, target, detonateDamage, execute);

                    level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(), 24, 0.45D, 0.55D, 0.45D, 0.08D);
                    level.sendParticles(ParticleTypes.SMOKE, target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(), 18, 0.4D, 0.5D, 0.4D, 0.05D);
                    level.playSound(null, target.blockPosition(), execute ? SoundEvents.WITHER_DEATH : SoundEvents.WITHER_SHOOT, SoundSource.PLAYERS, 0.85F, execute ? 1.15F : 0.9F);

                    entry.addMetric("deaths_prevented", 1.0D);
                    entry.addExperience("death_defied", Math.min(12.0D, 3.0D + detonateDamage * 0.25D));
                    break;
                }

                // 普通攻击：首次附加凋零 I，已有凋零则等级 +1；品阶 2 每次攻击额外延长持续时间
                int baseTicks = RLMConfig.scaleDurationTicks(Math.max(40, (int) Math.round(entry.stat("base_duration") * 20.0D)));
                boolean extendRank2 = entry.rank("undead_dominion");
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

                entry.addExperience("death_defied", 1.5D);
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
