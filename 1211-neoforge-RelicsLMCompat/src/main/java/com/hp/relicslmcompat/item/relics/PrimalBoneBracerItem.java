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
import it.hurts.sskirillss.relics.utils.EntityUtils;
import it.hurts.sskirillss.relics.utils.MathUtils;
import it.hurts.sskirillss.relics.utils.RelicStacks;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import top.theillusivec4.curios.api.SlotContext;

/**
 * 洪荒龙骨护腕（骸骨巨龙专属遗物，hands）。
 * 技能 1：巨龙践踏（疾跑蓄势 2 秒进入狂奔势能，获得减伤并撞飞路径敌人、施加流血与碎甲；Rank 2 疾跑期间持续提高移动速度）。
 * 技能 2：远古骨盾（击杀积攒骨甲层数提供固定护甲，受到超 25% 最大生命重击时消耗层数直接减免一半伤害）。
 */
public class PrimalBoneBracerItem extends RLMRelicItem {
    public static final String ABILITY_SAURIAN_CHARGE = "saurian_charge";
    public static final String ABILITY_FOSSIL_PLATES = "fossil_plates";

    private static final ResourceLocation BONE_ARMOR_ATTR = RelicsLMCompat.id("primal_bone_bracer/bone_armor");
    private static final ResourceLocation BONE_TOUGH_ATTR = RelicsLMCompat.id("primal_bone_bracer/bone_toughness");
    private static final ResourceLocation SPRINT_SPEED_ATTR = RelicsLMCompat.id("primal_bone_bracer/sprint_speed");

    // 品阶 2 疾跑加速：每秒 +10% 移速，上限 +80%
    private static final float SPRINT_SPEED_PER_SECOND = 0.10F;
    private static final float MAX_SPRINT_SPEED_BONUS = 0.80F;

    @Override
    public RelicTemplate constructDefaultRelicTemplate() {
        return RelicTemplate.builder()
                .abilities(AbilitiesTemplate.builder()
                        .ability(AbilityTemplate.builder(ABILITY_SAURIAN_CHARGE)
                                .rankModifier(2, "bloodthirst_rush")
                                .targeting(AbilityTargetingTemplate.builder()
                                        .selector(SelectorType.HARMFUL)
                                        .build())
                                .stat(AbilityStatTemplate.builder("impact_damage")
                                        .stacking(StatStackingType.ADDITIVE)
                                        .initialValue(4.5D, 7.0D)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 18.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .stat(AbilityStatTemplate.builder("bleed_duration")
                                        .stacking(StatStackingType.BEST)
                                        .initialValue(3.0D, 4.5D)
                                        .targetValue(RelicsScalingModels.LOGARITHMIC.get(), 8.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .stat(AbilityStatTemplate.builder("charge_reduction")
                                        .stacking(StatStackingType.BEST)
                                        .thresholdValue(0.1D, 0.55D)
                                        .initialValue(0.15D, 0.25D)
                                        .targetValue(RelicsScalingModels.LOGARITHMIC.get(), 0.45D)
                                        .formatValue(v -> (int) MathUtils.round(v * 100D, 0))
                                        .build())
                                .experienceSources(ExperienceSourcesTemplate.builder()
                                        .source("charge_impact")
                                        .build())
                                .statistic(AbilityStatisticTemplate.builder()
                                        .metric(AbilityMetricTemplate.builder("targets_trampled")
                                                .formatValue(v -> String.valueOf(v.intValue()))
                                                .build())
                                        .metric(AbilityMetricTemplate.builder("charge_damage")
                                                .formatValue(v -> String.valueOf(MathUtils.round(v, 1)))
                                                .build())
                                        .build())
                                .research(ResearchTemplate.builder()
                                        .star(0, 3, 22).star(1, 7, 16).star(2, 11, 11).star(3, 16, 7)
                                        .star(4, 19, 13).star(5, 13, 21)
                                        .link(0, 1).link(1, 2).link(2, 3).link(3, 4).link(2, 5)
                                        .build())
                                .build())
                        .ability(AbilityTemplate.builder(ABILITY_FOSSIL_PLATES)
                                .requiredLevel(3)
                                .rankModifier(4, "primal_aegis")
                                .stat(AbilityStatTemplate.builder("max_plates")
                                        .stacking(StatStackingType.BEST)
                                        .initialValue(4D, 6D)
                                        .targetValue(RelicsScalingModels.ADDITIVE.get(), 10D)
                                        .rounding(Math::round)
                                        .build())
                                .stat(AbilityStatTemplate.builder("armor_per_plate")
                                        .stacking(StatStackingType.ADDITIVE)
                                        .initialValue(0.8D, 1.2D)
                                        .targetValue(RelicsScalingModels.LOGARITHMIC.get(), 2.5D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .experienceSources(ExperienceSourcesTemplate.builder()
                                        .source("plates_gained")
                                        .source("heavy_guard")
                                        .build())
                                .statistic(AbilityStatisticTemplate.builder()
                                        .metric(AbilityMetricTemplate.builder("plates_forged")
                                                .formatValue(v -> String.valueOf(v.intValue()))
                                                .build())
                                        .metric(AbilityMetricTemplate.builder("heavy_hits_halved")
                                                .formatValue(v -> String.valueOf(v.intValue()))
                                                .build())
                                        .build())
                                .research(ResearchTemplate.builder()
                                        .star(0, 11, 4).star(1, 4, 10).star(2, 18, 10).star(3, 5, 20)
                                        .star(4, 17, 20).star(5, 11, 27)
                                        .link(0, 1).link(0, 2).link(1, 3).link(2, 4).link(3, 5).link(4, 5)
                                        .build())
                                .build())
                        .build())
                .leveling(LevelingTemplate.builder()
                        .initialCost(100)
                        .step(150)
                        .build())
                .build();
    }

    /**
     * 击杀敌人时为佩戴者补充骨甲。
     */
    private static void grantBonePlate(LivingEntity entity, int amount) {
        for (var entry : RelicStacks.of(entity, RLMItems.PRIMAL_BONE_BRACER.get(), ABILITY_FOSSIL_PLATES)) {
            PrimalBoneBracerItem relic = (PrimalBoneBracerItem) entry.relic();
            ItemStack stack = entry.stack();
            int max = Math.max(1, (int) Math.round(entry.stat("max_plates")));
            int current = relic.getCharges(stack);
            if (current < max) {
                int added = Math.min(amount, max - current);
                relic.setCharges(stack, current + added);
                entry.addMetric("plates_forged", added);
                entry.addExperience("plates_gained", added);
            }
            break;
        }
    }

    @Override
    public void curioTick(SlotContext slotContext, ItemStack stack) {
        super.curioTick(slotContext, stack);
        LivingEntity entity = slotContext.entity();
        if (entity == null || entity.level().isClientSide()) {
            return;
        }

        // 更新远古骨盾护甲与韧性属性
        AbilityData platesAbility = getRelicData(entity, stack).getAbilitiesData().getAbilityData(ABILITY_FOSSIL_PLATES);
        int plates = getCharges(stack);
        if (platesAbility != null && platesAbility.isAvailable() && plates > 0) {
            int maxPlates = Math.max(1, (int) Math.round(platesAbility.getStatData("max_plates").getValue()));
            if (plates > maxPlates) {
                plates = maxPlates;
                setCharges(stack, plates);
            }
            float armor = (float) (plates * platesAbility.getStatData("armor_per_plate").getValue());
            float toughnessPerPlate = (float) RLMConfig.getDouble(RLMConfig.PRIMAL_TOUGHNESS_PER_PLATE, 0.5D);
            EntityUtils.resetAttribute(entity, Attributes.ARMOR, armor, AttributeModifier.Operation.ADD_VALUE, BONE_ARMOR_ATTR);
            EntityUtils.resetAttribute(entity, Attributes.ARMOR_TOUGHNESS, plates * toughnessPerPlate, AttributeModifier.Operation.ADD_VALUE, BONE_TOUGH_ATTR);
        } else {
            EntityUtils.removeAttribute(entity, Attributes.ARMOR, AttributeModifier.Operation.ADD_VALUE, BONE_ARMOR_ATTR);
            EntityUtils.removeAttribute(entity, Attributes.ARMOR_TOUGHNESS, AttributeModifier.Operation.ADD_VALUE, BONE_TOUGH_ATTR);
        }

        // 巨龙践踏：疾跑蓄势 2 秒进入狂奔势能
        AbilityData chargeAbility = getRelicData(entity, stack).getAbilitiesData().getAbilityData(ABILITY_SAURIAN_CHARGE);
        if (chargeAbility == null || !chargeAbility.isAvailable()) {
            setTimer(stack, 0);
            setFlag(stack, false);
            EntityUtils.removeAttribute(entity, Attributes.MOVEMENT_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, SPRINT_SPEED_ATTR);
            return;
        }

        if (entity.isSprinting()) {
            int sprintTicks = getTimer(stack) + 1;
            setTimer(stack, sprintTicks);

            // 品阶 2：奔跑过程中持续增加移动速度（停止奔跑后自动清零）
            if (chargeAbility.getRankModifierData("bloodthirst_rush").isEnabled()) {
                if (sprintTicks == 1 || sprintTicks % 4 == 0) {
                    float perSec = (float) RLMConfig.getDouble(RLMConfig.PRIMAL_SPRINT_SPEED_PER_SECOND, SPRINT_SPEED_PER_SECOND);
                    float maxBonus = (float) RLMConfig.getDouble(RLMConfig.PRIMAL_MAX_SPRINT_SPEED_BONUS, MAX_SPRINT_SPEED_BONUS);
                    float speedBonus = Math.min(maxBonus, (sprintTicks / 20.0F) * perSec);
                    EntityUtils.resetAttribute(entity, Attributes.MOVEMENT_SPEED, speedBonus, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, SPRINT_SPEED_ATTR);
                }
            } else {
                EntityUtils.removeAttribute(entity, Attributes.MOVEMENT_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, SPRINT_SPEED_ATTR);
            }

            int chargeThreshold = RLMConfig.getInt(RLMConfig.PRIMAL_SPRINT_CHARGE_TICKS, 40);
            if (sprintTicks >= chargeThreshold) {
                setFlag(stack, true);
                if (entity.level() instanceof ServerLevel level) {
                    if (sprintTicks % 4 == 0) {
                        level.sendParticles(ParticleTypes.CRIT, entity.getX(), entity.getY() + 0.5D, entity.getZ(), 3, 0.3D, 0.2D, 0.3D, 0.04D);
                    }
                    // 检测前方撞击路径上的敌人
                    if (sprintTicks % 6 == 0) {
                        Vec3 look = entity.getLookAngle();
                        Vec3 probe = entity.position().add(look.x * 1.2D, 0.5D, look.z * 1.2D);
                        float impactDmg = (float) RLMConfig.scaleDamage(chargeAbility.getStatData("impact_damage").getStackedValue());
                        int bleedTicks = RLMConfig.scaleDurationTicks(Math.max(20, (int) Math.round(chargeAbility.getStatData("bleed_duration").getValue() * 20.0D)));
                        double impactRadius = RLMConfig.scaleRadius(RLMConfig.getDouble(RLMConfig.PRIMAL_CHARGE_IMPACT_RADIUS, 1.9D));
                        int brokenArmorTicks = RLMConfig.scaleDurationTicks(RLMConfig.getInt(RLMConfig.PRIMAL_CHARGE_BROKEN_ARMOR_TICKS, 80));

                        int hitCount = 0;
                        for (LivingEntity target : RLMCompatEffects.findHarmableTargets(entity, probe, impactRadius, stack, ABILITY_SAURIAN_CHARGE)) {
                            if (target.hurt(entity.damageSources().mobAttack(entity), impactDmg)) {
                                hitCount++;
                                Vec3 push = new Vec3(look.x, 0.0D, look.z).normalize().scale(1.1D);
                                target.push(push.x, 0.38D, push.z);
                                target.hurtMarked = true;
                                RLMCompatEffects.applyHarmfulEffect(target, RLMCompatEffects.BLEEDING, bleedTicks, 0, entity, stack, ABILITY_SAURIAN_CHARGE);
                                if (brokenArmorTicks > 0) {
                                    RLMCompatEffects.applyHarmfulEffect(target, RLMCompatEffects.BROKEN_ARMOR, brokenArmorTicks, 0, entity, stack, ABILITY_SAURIAN_CHARGE);
                                }
                            }
                        }
                        if (hitCount > 0) {
                            chargeAbility.getStatisticData().getMetricData("targets_trampled").addValue(hitCount);
                            chargeAbility.getStatisticData().getMetricData("charge_damage").addValue(hitCount * impactDmg);
                            getRelicData(entity, stack).getLevelingData().addExperience(ABILITY_SAURIAN_CHARGE, "charge_impact", hitCount * 3.0D);
                            level.playSound(null, entity.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 0.55F, 1.25F);
                        }
                    }
                }
            }
        } else {
            if (getTimer(stack) > 0) {
                setTimer(stack, 0);
            }
            if (getFlag(stack)) {
                setFlag(stack, false);
            }
            EntityUtils.removeAttribute(entity, Attributes.MOVEMENT_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, SPRINT_SPEED_ATTR);
        }
    }

    @Override
    public void onUnequip(SlotContext slotContext, ItemStack newStack, ItemStack stack) {
        super.onUnequip(slotContext, newStack, stack);
        if (!ItemStack.isSameItem(stack, newStack) && slotContext.entity() != null) {
            EntityUtils.removeAttribute(slotContext.entity(), Attributes.ARMOR, AttributeModifier.Operation.ADD_VALUE, BONE_ARMOR_ATTR);
            EntityUtils.removeAttribute(slotContext.entity(), Attributes.ARMOR_TOUGHNESS, AttributeModifier.Operation.ADD_VALUE, BONE_TOUGH_ATTR);
            EntityUtils.removeAttribute(slotContext.entity(), Attributes.MOVEMENT_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, SPRINT_SPEED_ATTR);
        }
    }

    @EventBusSubscriber(modid = RelicsLMCompat.MOD_ID)
    public static class Events {
        @SubscribeEvent
        public static void onLivingDeath(LivingDeathEvent event) {
            LivingEntity dead = event.getEntity();
            if (dead.level().isClientSide()) {
                return;
            }
            if (event.getSource().getEntity() instanceof LivingEntity killer && killer != dead) {
                grantBonePlate(killer, 1);
            }
        }

        @SubscribeEvent
        public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
            LivingEntity victim = event.getEntity();
            if (victim.level().isClientSide() || event.getAmount() <= 0.0F) {
                return;
            }

            // 狂奔势能状态减伤
            for (var entry : RelicStacks.of(victim, RLMItems.PRIMAL_BONE_BRACER.get(), ABILITY_SAURIAN_CHARGE)) {
                PrimalBoneBracerItem relic = (PrimalBoneBracerItem) entry.relic();
                if (relic.getFlag(entry.stack())) {
                    double maxRed = RLMConfig.getDouble(RLMConfig.PRIMAL_MAX_CHARGE_REDUCTION, 0.60D);
                    float reduction = (float) Math.min(maxRed, entry.stat("charge_reduction"));
                    event.setAmount(event.getAmount() * (1.0F - reduction));
                }
                break;
            }

            // 远古骨盾：单次伤害超过最大生命阈值时消耗骨甲减免伤害
            float heavyThreshold = (float) RLMConfig.getDouble(RLMConfig.PRIMAL_HEAVY_HIT_THRESHOLD_RATIO, 0.25D);
            if (event.getAmount() >= victim.getMaxHealth() * heavyThreshold) {
                for (var entry : RelicStacks.of(victim, RLMItems.PRIMAL_BONE_BRACER.get(), ABILITY_FOSSIL_PLATES)) {
                    PrimalBoneBracerItem relic = (PrimalBoneBracerItem) entry.relic();
                    ItemStack stack = entry.stack();
                    int cost = entry.rank("primal_aegis")
                            ? RLMConfig.getInt(RLMConfig.PRIMAL_RANK4_HEAVY_HIT_PLATE_COST, 1)
                            : RLMConfig.getInt(RLMConfig.PRIMAL_HEAVY_HIT_PLATE_COST, 2);
                    int plates = relic.getCharges(stack);
                    if (plates >= cost) {
                        relic.setCharges(stack, plates - cost);
                        float heavyMult = (float) RLMConfig.getDouble(RLMConfig.PRIMAL_HEAVY_HIT_DAMAGE_MULTIPLIER, 0.50D);
                        event.setAmount(event.getAmount() * heavyMult);
                        entry.addMetric("heavy_hits_halved", 1D);
                        entry.addExperience("heavy_guard", 5D);
                        victim.level().playSound(null, victim.blockPosition(), SoundEvents.SKELETON_HURT, SoundSource.PLAYERS, 1.0F, 0.65F);
                    }
                    break;
                }
            }
        }
    }
}
