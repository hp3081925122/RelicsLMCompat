package com.hp.relicslmcompat.item.relics;

import com.hp.relicslmcompat.RLMConfig;
import com.hp.relicslmcompat.RelicsLMCompat;
import com.hp.relicslmcompat.init.RLMItems;
import com.hp.relicslmcompat.item.base.RLMRelicItem;
import com.hp.relicslmcompat.util.RLMRelicHelper;
import it.hurts.sskirillss.relics.items.relics.base.data.RelicData;
import it.hurts.sskirillss.relics.items.relics.base.data.leveling.AbilitiesData;
import it.hurts.sskirillss.relics.items.relics.base.data.leveling.AbilityData;
import it.hurts.sskirillss.relics.items.relics.base.data.leveling.LevelingData;
import it.hurts.sskirillss.relics.items.relics.base.data.leveling.StatData;
import it.hurts.sskirillss.relics.items.relics.base.data.leveling.misc.UpgradeOperation;
import it.hurts.sskirillss.relics.utils.MathUtils;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import top.theillusivec4.curios.api.SlotContext;

import java.util.UUID;

/**
 * 渊海铁锚坠（荒古守卫者专属遗物，necklace）。
 * 一技能（重锚沉击，ID 保留 anchor_slam）：增加攻击力、降低攻击速度；品阶 2（4 级）减少 50% 摔落伤害。
 * 二技能（沉渊铁壁，ID 保留 deep_poise）：增加护甲、降低移动速度；品阶 4（8 级）额外增加护甲韧性。
 */
public class AbyssalAnchorPendantItem extends RLMRelicItem {
    public static final String ABILITY_ANCHOR_SLAM = "anchor_slam";
    public static final String ABILITY_DEEP_POISE = "deep_poise";

    private static final UUID ATK_DAMAGE_UUID = RLMRelicHelper.uuidFor("abyssal_anchor/attack_damage");
    private static final UUID ATK_SPEED_UUID = RLMRelicHelper.uuidFor("abyssal_anchor/attack_speed");
    private static final UUID ARMOR_UUID = RLMRelicHelper.uuidFor("abyssal_anchor/armor");
    private static final UUID MOVE_SPEED_UUID = RLMRelicHelper.uuidFor("abyssal_anchor/move_speed");
    private static final UUID TOUGHNESS_UUID = RLMRelicHelper.uuidFor("abyssal_anchor/toughness");

    @Override
    public RelicData constructDefaultRelicData() {
        return RelicData.builder()
                .abilities(AbilitiesData.builder()
                        .ability(AbilityData.builder(ABILITY_ANCHOR_SLAM)
                                .maxLevel(10)
                                .stat(StatData.builder("attack_damage")
                                        .initialValue(2.0D, 3.5D)
                                        .upgradeModifier(UpgradeOperation.ADD, 0.5D)
                                        .thresholdValue(1.0D, 10.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .stat(StatData.builder("attack_speed_penalty")
                                        .initialValue(0.20D, 0.16D)
                                        .upgradeModifier(UpgradeOperation.ADD, -0.008D)
                                        .thresholdValue(0.05D, 0.40D)
                                        .formatValue(v -> (int) MathUtils.round(v * 100.0D, 0))
                                        .build())
                                .build())
                        .ability(AbilityData.builder(ABILITY_DEEP_POISE)
                                .requiredLevel(3)
                                .maxLevel(10)
                                .stat(StatData.builder("armor")
                                        .initialValue(3.0D, 5.0D)
                                        .upgradeModifier(UpgradeOperation.ADD, 0.6D)
                                        .thresholdValue(2.0D, 12.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .stat(StatData.builder("move_speed_penalty")
                                        .initialValue(0.18D, 0.14D)
                                        .upgradeModifier(UpgradeOperation.ADD, -0.008D)
                                        .thresholdValue(0.05D, 0.35D)
                                        .formatValue(v -> (int) MathUtils.round(v * 100.0D, 0))
                                        .build())
                                .stat(StatData.builder("toughness")
                                        .initialValue(2.0D, 3.5D)
                                        .upgradeModifier(UpgradeOperation.ADD, 0.3D)
                                        .thresholdValue(1.0D, 8.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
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
    public void curioTick(SlotContext slotContext, ItemStack stack) {
        super.curioTick(slotContext, stack);
        LivingEntity entity = slotContext.entity();
        if (entity == null || entity.level().isClientSide()) {
            return;
        }

        // 一技能：增加攻击力、降低攻击速度
        if (canUseAbility(stack, ABILITY_ANCHOR_SLAM)) {
            double atkBonus = Math.max(0.0D, getAbilityValue(stack, ABILITY_ANCHOR_SLAM, "attack_damage"));
            double maxAtkSpdPenalty = RLMConfig.getDouble(RLMConfig.ABYSSAL_MAX_ATTACK_SPEED_PENALTY, 0.40D);
            double spdPenalty = Math.max(0.0D, Math.min(maxAtkSpdPenalty, getAbilityValue(stack, ABILITY_ANCHOR_SLAM, "attack_speed_penalty")));
            RLMRelicHelper.setTransientModifier(entity, Attributes.ATTACK_DAMAGE, ATK_DAMAGE_UUID,
                    "relics_lm_compat:abyssal_anchor_atk", atkBonus, AttributeModifier.Operation.ADDITION);
            RLMRelicHelper.setTransientModifier(entity, Attributes.ATTACK_SPEED, ATK_SPEED_UUID,
                    "relics_lm_compat:abyssal_anchor_aspd", -spdPenalty, AttributeModifier.Operation.MULTIPLY_BASE);
        } else {
            RLMRelicHelper.removeModifier(entity, Attributes.ATTACK_DAMAGE, ATK_DAMAGE_UUID);
            RLMRelicHelper.removeModifier(entity, Attributes.ATTACK_SPEED, ATK_SPEED_UUID);
        }

        // 二技能：增加护甲、降低移动速度；品阶 4（8 级）额外增加护甲韧性
        if (canUseAbility(stack, ABILITY_DEEP_POISE)) {
            double armorBonus = Math.max(0.0D, getAbilityValue(stack, ABILITY_DEEP_POISE, "armor"));
            double maxMovePenalty = RLMConfig.getDouble(RLMConfig.ABYSSAL_MAX_MOVE_SPEED_PENALTY, 0.35D);
            double movePenalty = Math.max(0.0D, Math.min(maxMovePenalty, getAbilityValue(stack, ABILITY_DEEP_POISE, "move_speed_penalty")));
            RLMRelicHelper.setTransientModifier(entity, Attributes.ARMOR, ARMOR_UUID,
                    "relics_lm_compat:abyssal_anchor_armor", armorBonus, AttributeModifier.Operation.ADDITION);
            RLMRelicHelper.setTransientModifier(entity, Attributes.MOVEMENT_SPEED, MOVE_SPEED_UUID,
                    "relics_lm_compat:abyssal_anchor_speed", -movePenalty, AttributeModifier.Operation.MULTIPLY_BASE);
            if (isRankUnlocked(stack, ABILITY_DEEP_POISE, 4)) {
                double toughnessBonus = Math.max(0.0D, getAbilityValue(stack, ABILITY_DEEP_POISE, "toughness"));
                RLMRelicHelper.setTransientModifier(entity, Attributes.ARMOR_TOUGHNESS, TOUGHNESS_UUID,
                        "relics_lm_compat:abyssal_anchor_toughness", toughnessBonus, AttributeModifier.Operation.ADDITION);
            } else {
                RLMRelicHelper.removeModifier(entity, Attributes.ARMOR_TOUGHNESS, TOUGHNESS_UUID);
            }
        } else {
            RLMRelicHelper.removeModifier(entity, Attributes.ARMOR, ARMOR_UUID);
            RLMRelicHelper.removeModifier(entity, Attributes.MOVEMENT_SPEED, MOVE_SPEED_UUID);
            RLMRelicHelper.removeModifier(entity, Attributes.ARMOR_TOUGHNESS, TOUGHNESS_UUID);
        }
    }

    @Override
    public void onUnequip(SlotContext slotContext, ItemStack newStack, ItemStack stack) {
        super.onUnequip(slotContext, newStack, stack);
        LivingEntity entity = slotContext.entity();
        if (entity != null && !entity.level().isClientSide() && !ItemStack.isSameItem(stack, newStack)) {
            RLMRelicHelper.removeModifier(entity, Attributes.ATTACK_DAMAGE, ATK_DAMAGE_UUID);
            RLMRelicHelper.removeModifier(entity, Attributes.ATTACK_SPEED, ATK_SPEED_UUID);
            RLMRelicHelper.removeModifier(entity, Attributes.ARMOR, ARMOR_UUID);
            RLMRelicHelper.removeModifier(entity, Attributes.MOVEMENT_SPEED, MOVE_SPEED_UUID);
            RLMRelicHelper.removeModifier(entity, Attributes.ARMOR_TOUGHNESS, TOUGHNESS_UUID);
        }
    }

    @Mod.EventBusSubscriber(modid = RelicsLMCompat.MOD_ID)
    public static class AbyssalAnchorEvents {
        @SubscribeEvent
        public static void onLivingFall(LivingFallEvent event) {
            LivingEntity entity = event.getEntity();
            if (event.getDistance() <= 0.0F) {
                return;
            }
            for (var entry : RLMRelicHelper.findEquipped(entity, RLMItems.ABYSSAL_ANCHOR_PENDANT.get(), ABILITY_ANCHOR_SLAM)) {
                // 品阶 2（4 级）：按配置倍率降低摔落伤害
                if (entry.rank(2)) {
                    float fallMult = (float) RLMConfig.getDouble(RLMConfig.ABYSSAL_RANK2_FALL_DAMAGE_MULTIPLIER, 0.50D);
                    event.setDamageMultiplier(event.getDamageMultiplier() * fallMult);
                    if (!entity.level().isClientSide() && event.getDistance() > 3.0F) {
                        entry.addExperience(entity, Math.min(4.0D, event.getDistance() * 0.25D));
                    }
                    break;
                }
            }
        }

        @SubscribeEvent(priority = EventPriority.LOW)
        public static void onLivingDamage(LivingDamageEvent event) {
            if (event.isCanceled() || event.getAmount() <= 0.0F) {
                return;
            }
            LivingEntity victim = event.getEntity();
            if (victim.level().isClientSide()) {
                return;
            }

            if (event.getSource().getEntity() instanceof LivingEntity attacker && attacker != victim) {
                for (var entry : RLMRelicHelper.findEquipped(attacker, RLMItems.ABYSSAL_ANCHOR_PENDANT.get(), ABILITY_ANCHOR_SLAM)) {
                    entry.addExperience(attacker, Math.min(4.0D, 0.5D + event.getAmount() * 0.1D));
                    break;
                }
            }

            for (var entry : RLMRelicHelper.findEquipped(victim, RLMItems.ABYSSAL_ANCHOR_PENDANT.get(), ABILITY_DEEP_POISE)) {
                entry.addExperience(victim, Math.min(5.0D, 1.0D + event.getAmount() * 0.3D));
                break;
            }
        }
    }
}
