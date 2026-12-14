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
import it.hurts.sskirillss.relics.api.relics.data.AbilityData;
import it.hurts.sskirillss.relics.init.RelicsScalingModels;
import it.hurts.sskirillss.relics.items.relics.base.data.RelicAttributeModifier;
import it.hurts.sskirillss.relics.items.relics.base.data.leveling.LevelingTemplate;
import it.hurts.sskirillss.relics.items.relics.base.data.research.ResearchTemplate;
import it.hurts.sskirillss.relics.utils.EntityUtils;
import it.hurts.sskirillss.relics.utils.MathUtils;
import it.hurts.sskirillss.relics.utils.RelicStacks;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import top.theillusivec4.curios.api.SlotContext;

/**
 * 渊海铁锚坠（荒古守卫者专属遗物，necklace）。
 * 一技能（重锚沉击，ID 保留 anchor_slam）：增加攻击力、降低攻击速度；品阶 2 起减少 50% 摔落伤害。
 * 二技能（沉渊铁壁，ID 保留 deep_poise）：增加护甲、降低移动速度；品阶 4 起额外增加护甲韧性。
 */
public class AbyssalAnchorPendantItem extends RLMRelicItem {
    public static final String ABILITY_ANCHOR_SLAM = "anchor_slam";
    public static final String ABILITY_DEEP_POISE = "deep_poise";

    // 旧版雨天韧性修饰符，用于穿脱时清理历史存档残留属性
    private static final ResourceLocation LEGACY_TOUGHNESS_ATTR = RelicsLMCompat.id("abyssal_anchor/toughness");

    @Override
    public RelicTemplate constructDefaultRelicTemplate() {
        return RelicTemplate.builder()
                .abilities(AbilitiesTemplate.builder()
                        .ability(AbilityTemplate.builder(ABILITY_ANCHOR_SLAM)
                                .rankModifier(2, "tidal_aftershock")
                                .stat(AbilityStatTemplate.builder("attack_damage")
                                        .stacking(StatStackingType.ADDITIVE)
                                        .initialValue(2.0D, 3.5D)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 8.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .stat(AbilityStatTemplate.builder("attack_speed_penalty")
                                        .stacking(StatStackingType.BEST)
                                        .thresholdValue(0.05D, 0.40D)
                                        .initialValue(0.20D, 0.16D)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 0.10D)
                                        .formatValue(v -> (int) MathUtils.round(v * 100D, 0))
                                        .build())
                                .experienceSources(ExperienceSourcesTemplate.builder()
                                        .source("anchor_slam")
                                        .build())
                                .statistic(AbilityStatisticTemplate.builder()
                                        .metric(AbilityMetricTemplate.builder("slams_performed")
                                                .formatValue(v -> String.valueOf(v.intValue()))
                                                .build())
                                        .metric(AbilityMetricTemplate.builder("slam_damage")
                                                .formatValue(v -> String.valueOf(MathUtils.round(v, 1)))
                                                .build())
                                        .build())
                                .research(ResearchTemplate.builder()
                                        .star(0, 11, 3).star(1, 11, 11).star(2, 5, 11).star(3, 17, 11)
                                        .star(4, 11, 23).star(5, 4, 21).star(6, 18, 21)
                                        .link(0, 1).link(2, 1).link(3, 1).link(1, 4).link(4, 5).link(4, 6)
                                        .build())
                                .build())
                        .ability(AbilityTemplate.builder(ABILITY_DEEP_POISE)
                                .requiredLevel(3)
                                .rankModifier(4, "abyssal_toughness")
                                .stat(AbilityStatTemplate.builder("armor")
                                        .stacking(StatStackingType.ADDITIVE)
                                        .initialValue(3.0D, 5.0D)
                                        .targetValue(RelicsScalingModels.LOGARITHMIC.get(), 10.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .stat(AbilityStatTemplate.builder("move_speed_penalty")
                                        .stacking(StatStackingType.BEST)
                                        .thresholdValue(0.05D, 0.35D)
                                        .initialValue(0.18D, 0.14D)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 0.08D)
                                        .formatValue(v -> (int) MathUtils.round(v * 100D, 0))
                                        .build())
                                .stat(AbilityStatTemplate.builder("toughness")
                                        .stacking(StatStackingType.ADDITIVE)
                                        .initialValue(2.0D, 3.5D)
                                        .targetValue(RelicsScalingModels.LOGARITHMIC.get(), 6.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .experienceSources(ExperienceSourcesTemplate.builder()
                                        .source("aquatic_combat")
                                        .build())
                                .statistic(AbilityStatisticTemplate.builder()
                                        .metric(AbilityMetricTemplate.builder("aquatic_hits")
                                                .formatValue(v -> String.valueOf(v.intValue()))
                                                .build())
                                        .build())
                                .research(ResearchTemplate.builder()
                                        .star(0, 11, 5).star(1, 5, 14).star(2, 17, 14).star(3, 11, 25)
                                        .link(0, 1).link(0, 2).link(1, 3).link(2, 3).link(1, 2)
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
    public RelicAttributeModifier getRelicAttributeModifiers(LivingEntity entity, ItemStack stack) {
        if (entity == null) {
            return super.getRelicAttributeModifiers(null, stack);
        }
        var abilities = getRelicData(entity, stack).getAbilitiesData();
        var builder = RelicAttributeModifier.builder();

        // 一技能：增加攻击力、降低攻击速度（使用 canPlayerUse 而非 isAvailable，确保 Curios 摘下移除属性时仍能返回完整修饰符列表）
        AbilityData heavyStrike = abilities.getAbilityData(ABILITY_ANCHOR_SLAM);
        if (heavyStrike != null && heavyStrike.canPlayerUse(entity)) {
            float atkBonus = (float) Math.max(0.0D, heavyStrike.getStatData("attack_damage").getValue());
            double maxAtkSpdPenalty = RLMConfig.getDouble(RLMConfig.ABYSSAL_MAX_ATTACK_SPEED_PENALTY, 0.40D);
            float spdPenalty = (float) Math.max(0.0D, Math.min(maxAtkSpdPenalty, heavyStrike.getStatData("attack_speed_penalty").getValue()));
            if (atkBonus > 0.0F) {
                builder.attribute(new RelicAttributeModifier.Modifier(Attributes.ATTACK_DAMAGE, atkBonus, AttributeModifier.Operation.ADD_VALUE));
            }
            if (spdPenalty > 0.0F) {
                builder.attribute(new RelicAttributeModifier.Modifier(Attributes.ATTACK_SPEED, -spdPenalty, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            }
        }

        // 二技能：增加护甲、降低移动速度；品阶 4 额外增加护甲韧性
        AbilityData ironWall = abilities.getAbilityData(ABILITY_DEEP_POISE);
        if (ironWall != null && ironWall.canPlayerUse(entity)) {
            float armorBonus = (float) Math.max(0.0D, ironWall.getStatData("armor").getValue());
            double maxMovePenalty = RLMConfig.getDouble(RLMConfig.ABYSSAL_MAX_MOVE_SPEED_PENALTY, 0.35D);
            float movePenalty = (float) Math.max(0.0D, Math.min(maxMovePenalty, ironWall.getStatData("move_speed_penalty").getValue()));
            if (armorBonus > 0.0F) {
                builder.attribute(new RelicAttributeModifier.Modifier(Attributes.ARMOR, armorBonus, AttributeModifier.Operation.ADD_VALUE));
            }
            if (movePenalty > 0.0F) {
                builder.attribute(new RelicAttributeModifier.Modifier(Attributes.MOVEMENT_SPEED, -movePenalty, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            }
            if (ironWall.getRankModifierData("abyssal_toughness").isEnabled()) {
                float toughnessBonus = (float) Math.max(0.0D, ironWall.getStatData("toughness").getValue());
                if (toughnessBonus > 0.0F) {
                    builder.attribute(new RelicAttributeModifier.Modifier(Attributes.ARMOR_TOUGHNESS, toughnessBonus, AttributeModifier.Operation.ADD_VALUE));
                }
            }
        }

        return builder.build();
    }

    @Override
    public void onEquip(SlotContext slotContext, ItemStack prevStack, ItemStack stack) {
        super.onEquip(slotContext, prevStack, stack);
        if (slotContext.entity() != null && !slotContext.entity().level().isClientSide()) {
            EntityUtils.removeAttribute(slotContext.entity(), Attributes.ARMOR_TOUGHNESS, AttributeModifier.Operation.ADD_VALUE, LEGACY_TOUGHNESS_ATTR);
        }
    }

    @Override
    public void onUnequip(SlotContext slotContext, ItemStack newStack, ItemStack stack) {
        super.onUnequip(slotContext, newStack, stack);
        LivingEntity entity = slotContext.entity();
        if (entity != null && !entity.level().isClientSide()) {
            EntityUtils.removeAttribute(entity, Attributes.ARMOR_TOUGHNESS, AttributeModifier.Operation.ADD_VALUE, LEGACY_TOUGHNESS_ATTR);
            if (!ItemStack.isSameItem(stack, newStack)) {
                EntityUtils.removeAttribute(entity, Attributes.ATTACK_DAMAGE, AttributeModifier.Operation.ADD_VALUE,
                        EntityUtils.getAttributeId(slotContext, stack, Attributes.ATTACK_DAMAGE.value()));
                EntityUtils.removeAttribute(entity, Attributes.ATTACK_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_BASE,
                        EntityUtils.getAttributeId(slotContext, stack, Attributes.ATTACK_SPEED.value()));
                EntityUtils.removeAttribute(entity, Attributes.ARMOR, AttributeModifier.Operation.ADD_VALUE,
                        EntityUtils.getAttributeId(slotContext, stack, Attributes.ARMOR.value()));
                EntityUtils.removeAttribute(entity, Attributes.MOVEMENT_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_BASE,
                        EntityUtils.getAttributeId(slotContext, stack, Attributes.MOVEMENT_SPEED.value()));
                EntityUtils.removeAttribute(entity, Attributes.ARMOR_TOUGHNESS, AttributeModifier.Operation.ADD_VALUE,
                        EntityUtils.getAttributeId(slotContext, stack, Attributes.ARMOR_TOUGHNESS.value()));
            }
        }
    }

    @EventBusSubscriber(modid = RelicsLMCompat.MOD_ID)
    public static class Events {
        @SubscribeEvent
        public static void onLivingFall(LivingFallEvent event) {
            LivingEntity entity = event.getEntity();
            if (event.getDistance() <= 0.0F) {
                return;
            }
            for (var entry : RelicStacks.of(entity, RLMItems.ABYSSAL_ANCHOR_PENDANT.get(), ABILITY_ANCHOR_SLAM)) {
                // 品阶 2：按配置倍率降低摔落伤害
                if (entry.rank("tidal_aftershock")) {
                    float fallMult = (float) RLMConfig.getDouble(RLMConfig.ABYSSAL_RANK2_FALL_DAMAGE_MULTIPLIER, 0.50D);
                    event.setDamageMultiplier(event.getDamageMultiplier() * fallMult);
                    if (!entity.level().isClientSide() && event.getDistance() > 3.0F) {
                        entry.addExperience("anchor_slam", Math.min(4.0D, event.getDistance() * 0.25D));
                    }
                    break;
                }
            }
        }

        @SubscribeEvent
        public static void onLivingDamagePost(LivingDamageEvent.Post event) {
            LivingEntity victim = event.getEntity();
            if (victim.level().isClientSide() || event.getNewDamage() <= 0.0F) {
                return;
            }

            // 一技能经验与统计：佩戴者攻击敌人造成伤害
            if (event.getSource().getEntity() instanceof LivingEntity attacker && attacker != victim) {
                for (var entry : RelicStacks.of(attacker, RLMItems.ABYSSAL_ANCHOR_PENDANT.get(), ABILITY_ANCHOR_SLAM)) {
                    float dealt = event.getNewDamage();
                    entry.addMetric("slams_performed", 1.0D);
                    entry.addMetric("slam_damage", dealt);
                    entry.addExperience("anchor_slam", Math.min(4.0D, 0.5D + dealt * 0.1D));
                    break;
                }
            }

            // 二技能经验与统计：佩戴者承受伤害
            for (var entry : RelicStacks.of(victim, RLMItems.ABYSSAL_ANCHOR_PENDANT.get(), ABILITY_DEEP_POISE)) {
                entry.addMetric("aquatic_hits", 1.0D);
                entry.addExperience("aquatic_combat", Math.min(5.0D, 1.0D + event.getNewDamage() * 0.3D));
                break;
            }
        }
    }
}
