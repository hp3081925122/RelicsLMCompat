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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import top.theillusivec4.curios.api.SlotContext;

import java.util.UUID;

/**
 * 龙骨护腕（骸骨巨龙专属遗物，hands）。
 * 技能 1（巨龙践踏，ID 保留 saurian_charge）：疾跑蓄势 2 秒进入狂奔势能，获得减伤并撞飞路径敌人、施加流血与碎甲；品阶 2（4 级）疾跑期间持续提高移动速度（+10%/秒，上限 +80%）。
 * 技能 2（远古骨盾，ID 保留 fossil_plates）：击杀积攒骨甲层数提供护甲与韧性，受到超 25% 最大生命重击时消耗 2 层（品阶 4 降为 1 层）减半伤害。
 */
public class PrimalBoneBracerItem extends RLMRelicItem {
    public static final String ABILITY_SAURIAN_CHARGE = "saurian_charge";
    public static final String ABILITY_FOSSIL_PLATES = "fossil_plates";

    private static final UUID BONE_ARMOR_UUID = RLMRelicHelper.uuidFor("primal_bone_bracer/bone_armor");
    private static final UUID BONE_TOUGH_UUID = RLMRelicHelper.uuidFor("primal_bone_bracer/bone_toughness");
    private static final UUID SPRINT_SPEED_UUID = RLMRelicHelper.uuidFor("primal_bone_bracer/sprint_speed");

    private static final float SPRINT_SPEED_PER_SECOND = 0.10F;
    private static final float MAX_SPRINT_SPEED_BONUS = 0.80F;

    @Override
    public RelicData constructDefaultRelicData() {
        return RelicData.builder()
                .abilities(AbilitiesData.builder()
                        .ability(AbilityData.builder(ABILITY_SAURIAN_CHARGE)
                                .maxLevel(10)
                                .stat(StatData.builder("impact_damage")
                                        .initialValue(4.5D, 7.0D)
                                        .upgradeModifier(UpgradeOperation.ADD, 1.2D)
                                        .thresholdValue(3.0D, 22.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .stat(StatData.builder("bleed_duration")
                                        .initialValue(3.0D, 4.5D)
                                        .upgradeModifier(UpgradeOperation.ADD, 0.4D)
                                        .thresholdValue(2.0D, 10.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .stat(StatData.builder("charge_reduction")
                                        .initialValue(0.15D, 0.25D)
                                        .upgradeModifier(UpgradeOperation.ADD, 0.025D)
                                        .thresholdValue(0.10D, 0.55D)
                                        .formatValue(v -> (int) MathUtils.round(v * 100.0D, 0))
                                        .build())
                                .build())
                        .ability(AbilityData.builder(ABILITY_FOSSIL_PLATES)
                                .requiredLevel(3)
                                .maxLevel(10)
                                .stat(StatData.builder("max_plates")
                                        .initialValue(4.0D, 6.0D)
                                        .upgradeModifier(UpgradeOperation.ADD, 0.5D)
                                        .thresholdValue(3.0D, 12.0D)
                                        .formatValue(v -> (int) MathUtils.round(v, 0))
                                        .build())
                                .stat(StatData.builder("armor_per_plate")
                                        .initialValue(0.8D, 1.2D)
                                        .upgradeModifier(UpgradeOperation.ADD, 0.15D)
                                        .thresholdValue(0.5D, 3.0D)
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

    /**
     * 为持有者增加骨甲层数。
     */
    public static void grantBonePlate(LivingEntity entity, int amount) {
        for (var entry : RLMRelicHelper.findEquipped(entity, RLMItems.PRIMAL_BONE_BRACER.get(), ABILITY_FOSSIL_PLATES)) {
            PrimalBoneBracerItem relic = entry.relic();
            ItemStack stack = entry.stack();
            int maxPlates = Math.max(1, (int) Math.round(entry.stat("max_plates")));
            int current = relic.getCharges(stack);
            int next = Math.min(maxPlates, current + amount);
            if (next > current) {
                relic.setCharges(stack, next);
                entry.addExperience(entity, next - current);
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
        int plates = getCharges(stack);
        if (canUseAbility(stack, ABILITY_FOSSIL_PLATES) && plates > 0) {
            int maxPlates = Math.max(1, (int) Math.round(getAbilityValue(stack, ABILITY_FOSSIL_PLATES, "max_plates")));
            if (plates > maxPlates) {
                plates = maxPlates;
                setCharges(stack, plates);
            }
            double armor = plates * getAbilityValue(stack, ABILITY_FOSSIL_PLATES, "armor_per_plate");
            double toughnessPerPlate = RLMConfig.getDouble(RLMConfig.PRIMAL_TOUGHNESS_PER_PLATE, 0.5D);
            RLMRelicHelper.setTransientModifier(entity, Attributes.ARMOR, BONE_ARMOR_UUID,
                    "relics_lm_compat:bone_armor", armor, AttributeModifier.Operation.ADDITION);
            RLMRelicHelper.setTransientModifier(entity, Attributes.ARMOR_TOUGHNESS, BONE_TOUGH_UUID,
                    "relics_lm_compat:bone_toughness", plates * toughnessPerPlate, AttributeModifier.Operation.ADDITION);
        } else {
            RLMRelicHelper.removeModifier(entity, Attributes.ARMOR, BONE_ARMOR_UUID);
            RLMRelicHelper.removeModifier(entity, Attributes.ARMOR_TOUGHNESS, BONE_TOUGH_UUID);
        }

        // 巨龙践踏：疾跑蓄势 2 秒进入狂奔势能
        if (!canUseAbility(stack, ABILITY_SAURIAN_CHARGE)) {
            setTimer(stack, 0);
            setFlag(stack, false);
            RLMRelicHelper.removeModifier(entity, Attributes.MOVEMENT_SPEED, SPRINT_SPEED_UUID);
            return;
        }

        if (entity.isSprinting()) {
            int sprintTicks = getTimer(stack) + 1;
            setTimer(stack, sprintTicks);

            // 品阶 2（4 级）：奔跑过程中持续增加移动速度（停止奔跑后自动清零）
            if (isRankUnlocked(stack, ABILITY_SAURIAN_CHARGE, 2)) {
                if (sprintTicks == 1 || sprintTicks % 4 == 0) {
                    float perSec = (float) RLMConfig.getDouble(RLMConfig.PRIMAL_SPRINT_SPEED_PER_SECOND, SPRINT_SPEED_PER_SECOND);
                    float maxBonus = (float) RLMConfig.getDouble(RLMConfig.PRIMAL_MAX_SPRINT_SPEED_BONUS, MAX_SPRINT_SPEED_BONUS);
                    float speedBonus = Math.min(maxBonus, (sprintTicks / 20.0F) * perSec);
                    RLMRelicHelper.setTransientModifier(entity, Attributes.MOVEMENT_SPEED, SPRINT_SPEED_UUID,
                            "relics_lm_compat:bracer_sprint_speed", speedBonus, AttributeModifier.Operation.MULTIPLY_BASE);
                }
            } else {
                RLMRelicHelper.removeModifier(entity, Attributes.MOVEMENT_SPEED, SPRINT_SPEED_UUID);
            }

            int chargeThreshold = RLMConfig.getInt(RLMConfig.PRIMAL_SPRINT_CHARGE_TICKS, 40);
            if (sprintTicks >= chargeThreshold) {
                setFlag(stack, true);
                if (entity.level() instanceof ServerLevel level) {
                    if (sprintTicks % 4 == 0) {
                        level.sendParticles(ParticleTypes.CRIT, entity.getX(), entity.getY() + 0.5D, entity.getZ(), 3, 0.3D, 0.2D, 0.3D, 0.04D);
                    }
                    if (sprintTicks % 6 == 0) {
                        Vec3 look = entity.getLookAngle();
                        Vec3 probe = entity.position().add(look.x * 1.2D, 0.5D, look.z * 1.2D);
                        float impactDmg = (float) RLMConfig.scaleDamage(getAbilityValue(stack, ABILITY_SAURIAN_CHARGE, "impact_damage"));
                        int bleedTicks = RLMConfig.scaleDurationTicks(Math.max(20, (int) Math.round(getAbilityValue(stack, ABILITY_SAURIAN_CHARGE, "bleed_duration") * 20.0D)));
                        double impactRadius = RLMConfig.scaleRadius(RLMConfig.getDouble(RLMConfig.PRIMAL_CHARGE_IMPACT_RADIUS, 1.9D));
                        int brokenArmorTicks = RLMConfig.scaleDurationTicks(RLMConfig.getInt(RLMConfig.PRIMAL_CHARGE_BROKEN_ARMOR_TICKS, 80));

                        int hitCount = 0;
                        for (LivingEntity target : RLMCompatEffects.findHarmableTargets(entity, probe, impactRadius)) {
                            if (target.hurt(entity.damageSources().mobAttack(entity), impactDmg)) {
                                hitCount++;
                                Vec3 push = new Vec3(look.x, 0.0D, look.z).normalize().scale(1.1D);
                                target.push(push.x, 0.38D, push.z);
                                target.hurtMarked = true;
                                RLMCompatEffects.applyHarmfulEffect(target, RLMCompatEffects.BLEEDING, bleedTicks, 0, entity);
                                if (brokenArmorTicks > 0) {
                                    RLMCompatEffects.applyHarmfulEffect(target, RLMCompatEffects.BROKEN_ARMOR, brokenArmorTicks, 0, entity);
                                }
                            }
                        }
                        if (hitCount > 0) {
                            addExperienceSafe(entity, stack, hitCount * 3.0D);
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
            RLMRelicHelper.removeModifier(entity, Attributes.MOVEMENT_SPEED, SPRINT_SPEED_UUID);
        }
    }

    @Override
    public void onUnequip(SlotContext slotContext, ItemStack newStack, ItemStack stack) {
        super.onUnequip(slotContext, newStack, stack);
        if (!ItemStack.isSameItem(stack, newStack) && slotContext.entity() != null && !slotContext.entity().level().isClientSide()) {
            RLMRelicHelper.removeModifier(slotContext.entity(), Attributes.ARMOR, BONE_ARMOR_UUID);
            RLMRelicHelper.removeModifier(slotContext.entity(), Attributes.ARMOR_TOUGHNESS, BONE_TOUGH_UUID);
            RLMRelicHelper.removeModifier(slotContext.entity(), Attributes.MOVEMENT_SPEED, SPRINT_SPEED_UUID);
        }
    }

    @Mod.EventBusSubscriber(modid = RelicsLMCompat.MOD_ID)
    public static class PrimalBoneBracerEvents {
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
        public static void onLivingHurt(LivingHurtEvent event) {
            LivingEntity victim = event.getEntity();
            if (victim.level().isClientSide() || event.getAmount() <= 0.0F) {
                return;
            }

            // 狂奔势能状态减伤
            for (var entry : RLMRelicHelper.findEquipped(victim, RLMItems.PRIMAL_BONE_BRACER.get(), ABILITY_SAURIAN_CHARGE)) {
                if (entry.relic().getFlag(entry.stack())) {
                    double maxRed = RLMConfig.getDouble(RLMConfig.PRIMAL_MAX_CHARGE_REDUCTION, 0.60D);
                    float reduction = (float) Math.min(maxRed, entry.stat("charge_reduction"));
                    event.setAmount(event.getAmount() * (1.0F - reduction));
                }
                break;
            }

            // 远古骨盾：单次伤害超过最大生命阈值时消耗骨甲减免伤害
            float heavyThreshold = (float) RLMConfig.getDouble(RLMConfig.PRIMAL_HEAVY_HIT_THRESHOLD_RATIO, 0.25D);
            if (event.getAmount() >= victim.getMaxHealth() * heavyThreshold) {
                for (var entry : RLMRelicHelper.findEquipped(victim, RLMItems.PRIMAL_BONE_BRACER.get(), ABILITY_FOSSIL_PLATES)) {
                    PrimalBoneBracerItem relic = entry.relic();
                    ItemStack stack = entry.stack();
                    int cost = entry.rank(4)
                            ? RLMConfig.getInt(RLMConfig.PRIMAL_RANK4_HEAVY_HIT_PLATE_COST, 1)
                            : RLMConfig.getInt(RLMConfig.PRIMAL_HEAVY_HIT_PLATE_COST, 2);
                    int plates = relic.getCharges(stack);
                    if (plates >= cost) {
                        relic.setCharges(stack, plates - cost);
                        float heavyMult = (float) RLMConfig.getDouble(RLMConfig.PRIMAL_HEAVY_HIT_DAMAGE_MULTIPLIER, 0.50D);
                        event.setAmount(event.getAmount() * heavyMult);
                        entry.addExperience(victim, 5.0D);
                        victim.level().playSound(null, victim.blockPosition(), SoundEvents.SKELETON_HURT, SoundSource.PLAYERS, 1.0F, 0.65F);
                    }
                    break;
                }
            }
        }
    }
}
