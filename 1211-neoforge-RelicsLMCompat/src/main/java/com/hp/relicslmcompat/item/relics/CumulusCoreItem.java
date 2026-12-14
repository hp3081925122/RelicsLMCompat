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
import it.hurts.sskirillss.relics.api.relics.abilities.ExperienceSourceTemplate;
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
import it.hurts.sskirillss.relics.utils.ServerScheduler;
import net.miauczel.legendary_monsters.entity.AnimatedMonster.Projectile.EnergyBeamEntity;
import net.miauczel.legendary_monsters.entity.ModEntities;
import net.miauczel.legendary_monsters.sound.ModSounds;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import top.theillusivec4.curios.api.SlotContext;

/**
 * 积云风核（云筑魔像专属遗物，charm）。
 * 一技能（引雷蓄势，ID 保留 cloud_stride）：每 30 秒在佩戴者身上召唤仅视觉效果的雷霆并赋予力量增益，同时对周围敌人造成自定义雷电伤害；品阶 2 起每次落雷递增雷电伤害与力量等级，摘下遗物后重置。
 * 二技能（云核射线，ID 保留 storm_rebound）：主动释放云筑魔像 Boss 同款能量激光（EnergyBeamEntity）；品阶 4 起激光额外附带佩戴者一定比例攻击力的伤害。
 */
public class CumulusCoreItem extends RLMRelicItem {
    public static final String ABILITY_CLOUD_STRIDE = "cloud_stride";
    public static final String ABILITY_STORM_REBOUND = "storm_rebound";

    private static final int LIGHTNING_INTERVAL_TICKS = 600;
    private static final double LIGHTNING_RADIUS = 4.5D;
    private static final int MAX_DAMAGE_STACKS = 10;
    private static final int MAX_STRENGTH_AMPLIFIER = 4;
    private static final double DAMAGE_PER_STACK = 0.25D;
    private static final int BOSS_BEAM_DURATION = 75;

    @Override
    public RelicTemplate constructDefaultRelicTemplate() {
        return RelicTemplate.builder()
                .abilities(AbilitiesTemplate.builder()
                        .ability(AbilityTemplate.builder(ABILITY_CLOUD_STRIDE)
                                .rankModifier(2, "lightning_descent")
                                .targeting(AbilityTargetingTemplate.builder()
                                        .selector(SelectorType.HARMFUL)
                                        .build())
                                .stat(AbilityStatTemplate.builder("blast_damage")
                                        .stacking(StatStackingType.ADDITIVE)
                                        .initialValue(6.0D, 9.0D)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 16.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .stat(AbilityStatTemplate.builder("buff_duration")
                                        .stacking(StatStackingType.BEST)
                                        .initialValue(12.0D, 18.0D)
                                        .targetValue(RelicsScalingModels.LOGARITHMIC.get(), 30.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .experienceSources(ExperienceSourcesTemplate.builder()
                                        .source("gliding")
                                        .source(ExperienceSourceTemplate.builder("lightning_blast")
                                                .rankModifierVisibilityState("lightning_descent", VisibilityState.OBFUSCATED)
                                                .build())
                                        .build())
                                .statistic(AbilityStatisticTemplate.builder()
                                        .metric(AbilityMetricTemplate.builder("glide_time")
                                                .formatValue(v -> String.valueOf(v.intValue()))
                                                .build())
                                        .metric(AbilityMetricTemplate.builder("blast_damage")
                                                .formatValue(v -> String.valueOf(MathUtils.round(v, 1)))
                                                .build())
                                        .build())
                                .research(ResearchTemplate.builder()
                                        .star(0, 11, 4).star(1, 5, 10).star(2, 17, 10).star(3, 3, 18)
                                        .star(4, 11, 16).star(5, 19, 18).star(6, 11, 26)
                                        .link(0, 1).link(0, 2).link(1, 3).link(2, 5).link(1, 4).link(2, 4).link(4, 6)
                                        .build())
                                .build())
                        .ability(AbilityTemplate.builder(ABILITY_STORM_REBOUND)
                                .requiredLevel(3)
                                .active(AbilityActivationType.INSTANTANEOUS)
                                .rankModifier(4, "storm_surge")
                                .targeting(AbilityTargetingTemplate.builder()
                                        .selector(SelectorType.HARMFUL)
                                        .build())
                                .stat(AbilityStatTemplate.builder("beam_damage")
                                        .stacking(StatStackingType.ADDITIVE)
                                        .initialValue(3.0D, 4.5D)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 8.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .stat(AbilityStatTemplate.builder("cooldown")
                                        .stacking(StatStackingType.PARALLEL)
                                        .thresholdValue(2D, 30D)
                                        .initialValue(16.0D, 12.0D)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 6.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .stat(AbilityStatTemplate.builder("attack_ratio")
                                        .stacking(StatStackingType.ADDITIVE)
                                        .initialValue(0.25D, 0.40D)
                                        .targetValue(RelicsScalingModels.LOGARITHMIC.get(), 0.80D)
                                        .formatValue(v -> (int) MathUtils.round(v * 100D, 0))
                                        .build())
                                .experienceSources(ExperienceSourcesTemplate.builder()
                                        .source("rebound")
                                        .build())
                                .statistic(AbilityStatisticTemplate.builder()
                                        .metric(AbilityMetricTemplate.builder("rebounds")
                                                .formatValue(v -> String.valueOf(MathUtils.round(v, 1)))
                                                .build())
                                        .build())
                                .research(ResearchTemplate.builder()
                                        .star(0, 11, 5).star(1, 4, 13).star(2, 18, 13).star(3, 8, 22).star(4, 14, 22)
                                        .link(0, 1).link(0, 2).link(1, 3).link(2, 4).link(3, 4)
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
    public void curioTick(SlotContext slotContext, ItemStack stack) {
        super.curioTick(slotContext, stack);
        LivingEntity entity = slotContext.entity();
        if (entity == null || !(entity.level() instanceof ServerLevel level)) {
            return;
        }

        AbilityData strike = getRelicData(entity, stack).getAbilitiesData().getAbilityData(ABILITY_CLOUD_STRIDE);
        if (strike == null || !strike.isAvailable()) {
            return;
        }

        int ticks = getTimer(stack) + 1;
        long lightningInterval = RLMConfig.scaleCooldownTicks(RLMConfig.getInt(RLMConfig.CUMULUS_LIGHTNING_INTERVAL_TICKS, LIGHTNING_INTERVAL_TICKS));
        if (ticks >= lightningInterval) {
            setTimer(stack, 0);
            triggerPeriodicLightning(level, entity, stack, strike);
        } else {
            setTimer(stack, ticks);
        }
    }

    @Override
    public void onEquip(SlotContext slotContext, ItemStack prevStack, ItemStack stack) {
        super.onEquip(slotContext, prevStack, stack);
        // 重新佩戴新遗物时从零开始累计雷霆叠层，防止经由鼠标或容器快捷换装保留旧层数
        if (!ItemStack.isSameItem(prevStack, stack)) {
            resetStormEscalation(stack);
        }
    }

    @Override
    public void onUnequip(SlotContext slotContext, ItemStack newStack, ItemStack stack) {
        super.onUnequip(slotContext, newStack, stack);
        // 仅在真正摘下或替换成其他物品时重置雷霆叠层与计时，避免同槽位数据更新误清
        if (!ItemStack.isSameItem(stack, newStack)) {
            resetStormEscalation(stack);
        }
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
        super.inventoryTick(stack, level, entity, slotId, isSelected);
        // 遗物处于普通背包槽位（slotId >= 0）说明未佩戴在饰品栏，确保叠层与计时已重置
        if (!level.isClientSide() && slotId >= 0) {
            resetStormEscalation(stack);
        }
    }

    private void resetStormEscalation(ItemStack stack) {
        if (getCharges(stack) > 0) {
            setCharges(stack, 0);
        }
        if (getTimer(stack) > 0) {
            setTimer(stack, 0);
        }
    }

    /**
     * 每 30 秒在佩戴者身上降下仅视觉效果的雷霆，赋予力量增益并对周围敌对目标造成雷电伤害。
     */
    private void triggerPeriodicLightning(ServerLevel level, LivingEntity wearer, ItemStack stack, AbilityData strike) {
        boolean rank2 = strike.getRankModifierData("lightning_descent").isEnabled();
        int maxStacks = RLMConfig.getInt(RLMConfig.CUMULUS_MAX_DAMAGE_STACKS, MAX_DAMAGE_STACKS);
        int maxStrengthAmp = RLMConfig.getInt(RLMConfig.CUMULUS_MAX_STRENGTH_AMPLIFIER, MAX_STRENGTH_AMPLIFIER);
        double damagePerStack = RLMConfig.getDouble(RLMConfig.CUMULUS_DAMAGE_PER_STACK, DAMAGE_PER_STACK);
        double lightningRadius = RLMConfig.scaleRadius(RLMConfig.getDouble(RLMConfig.CUMULUS_LIGHTNING_RADIUS, LIGHTNING_RADIUS));
        int stackLevel = rank2 ? Math.min(maxStacks, getCharges(stack)) : 0;

        // 1) 召唤仅视觉效果的雷霆实体，不会点燃方块或销毁掉落物
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt != null) {
            bolt.moveTo(wearer.getX(), wearer.getY(), wearer.getZ());
            bolt.setVisualOnly(true);
            if (wearer instanceof ServerPlayer serverPlayer) {
                bolt.setCause(serverPlayer);
            }
            level.addFreshEntity(bolt);
        }

        // 2) 赋予力量增益：基础力量 I，品阶 2 起随累计落雷次数逐级提升
        int strengthAmplifier = rank2 ? Math.min(maxStrengthAmp, stackLevel) : 0;
        int buffTicks = RLMConfig.scaleDurationTicks(Math.max(40, (int) Math.round(strike.getStatData("buff_duration").getValue() * 20.0D)));
        wearer.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, buffTicks, strengthAmplifier, false, true));

        // 3) 独立结算周围敌人的雷电伤害：品阶 2 起按配置比例逐层递增
        double baseDamage = strike.getStatData("blast_damage").getStackedValue();
        float finalDamage = (float) RLMConfig.scaleDamage(baseDamage * (1.0D + stackLevel * damagePerStack));
        DamageSource lightningSource = new DamageSource(
                level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.LIGHTNING_BOLT),
                wearer
        );

        float totalDealt = 0.0F;
        for (LivingEntity target : RLMCompatEffects.findHarmableTargets(wearer, wearer.position(), lightningRadius, stack, ABILITY_CLOUD_STRIDE)) {
            if (target.hurt(lightningSource, finalDamage)) {
                totalDealt += finalDamage;
            }
        }

        // 品阶 2 递增叠层（摘下遗物即重置）
        if (rank2) {
            setCharges(stack, Math.min(maxStacks, stackLevel + 1));
        }

        strike.getStatisticData().getMetricData("glide_time").addValue(1.0D);
        getRelicData(wearer, stack).getLevelingData().addExperience(ABILITY_CLOUD_STRIDE, "gliding", 4.0D);
        if (totalDealt > 0.0F) {
            strike.getStatisticData().getMetricData("blast_damage").addValue(totalDealt);
            if (rank2) {
                getRelicData(wearer, stack).getLevelingData().addExperience(ABILITY_CLOUD_STRIDE, "lightning_blast", Math.min(12.0D, totalDealt * 0.25D));
            }
        }
    }

    @Override
    public void activateAbility(AbilityActivationContext context) {
        if (!ABILITY_STORM_REBOUND.equals(context.abilityData().getId()) || context.stage() != AbilityActivationStage.START) {
            return;
        }
        Player player = context.player();
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        AbilityData ability = context.abilityData();
        setAbilityCooldownSeconds(ability, ability.getStatData("cooldown").getValue());

        double beamDamage = ability.getStatData("beam_damage").getStackedValue();
        // 品阶 4：激光伤害额外增加佩戴者一定比例的攻击力
        if (ability.getRankModifierData("storm_surge").isEnabled()) {
            double atkRatio = ability.getStatData("attack_ratio").getStackedValue();
            beamDamage += player.getAttributeValue(Attributes.ATTACK_DAMAGE) * atkRatio;
        }
        beamDamage = RLMConfig.scaleDamage(beamDamage);
        int beamDuration = RLMConfig.scaleDurationTicks(RLMConfig.getInt(RLMConfig.CUMULUS_BEAM_DURATION_TICKS, BOSS_BEAM_DURATION));

        float yawRad = (float) ((player.yHeadRot + 90.0F) * Math.PI / 180.0D);
        float pitchRad = (float) (-player.getXRot() * Math.PI / 180.0D);
        EnergyBeamEntity beam = new EnergyBeamEntity(
                ModEntities.ENERGY_BEAM.get(),
                level,
                player,
                player.getX(),
                player.getY() + 1.0D,
                player.getZ(),
                yawRad,
                pitchRad,
                beamDuration,
                (float) Math.max(0.0D, beamDamage),
                0.0F
        );
        level.addFreshEntity(beam);
        level.playSound(null, player.blockPosition(), ModSounds.BEAM_CHARGE.get(), SoundSource.PLAYERS, 1.2F, 1.0F);

        // EnergyBeamEntity 前 20 tick 为蓄力阶段，第 20 tick 正式射出光束时补齐 Boss 发射音效
        ServerScheduler.schedule(20, () -> {
            if (player.isAlive() && beam.isAlive() && player.level() == level) {
                level.playSound(null, player.blockPosition(), ModSounds.BEAM_GO.get(), SoundSource.PLAYERS, 1.2F, 1.0F);
            }
        });
    }

    @EventBusSubscriber(modid = RelicsLMCompat.MOD_ID)
    public static class Events {
        @SubscribeEvent
        public static void onLivingDamagePost(LivingDamageEvent.Post event) {
            if (!(event.getSource().getDirectEntity() instanceof EnergyBeamEntity)
                    || !(event.getSource().getEntity() instanceof Player player)
                    || event.getEntity() == player
                    || event.getNewDamage() <= 0.0F
                    || player.level().isClientSide()) {
                return;
            }
            for (var entry : RelicStacks.of(player, RLMItems.CUMULUS_CORE.get(), ABILITY_STORM_REBOUND)) {
                float dealt = event.getNewDamage();
                entry.addMetric("rebounds", dealt);
                entry.addExperience("rebound", Math.min(4.0D, 0.5D + dealt * 0.15D));
                break;
            }
        }
    }
}
