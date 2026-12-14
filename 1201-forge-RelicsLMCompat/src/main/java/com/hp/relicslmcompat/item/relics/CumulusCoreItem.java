package com.hp.relicslmcompat.item.relics;

import com.hp.relicslmcompat.RLMConfig;
import com.hp.relicslmcompat.RelicsLMCompat;
import com.hp.relicslmcompat.init.RLMItems;
import com.hp.relicslmcompat.item.base.RLMRelicItem;
import com.hp.relicslmcompat.util.RLMCompatEffects;
import com.hp.relicslmcompat.util.RLMRelicHelper;
import com.hp.relicslmcompat.util.RLMServerScheduler;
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
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import top.theillusivec4.curios.api.SlotContext;

/**
 * 积云风核（云筑魔像专属遗物，charm）。
 * 一技能（引雷蓄势，ID 保留 cloud_stride）：每 30 秒在佩戴者身上召唤仅视觉效果的雷霆并赋予力量，自行结算范围雷电伤害；品阶 2（4 级）雷霆伤害与力量等级逐次递增，摘下重置。
 * 二技能（云核射线，ID 保留 storm_rebound）：主动释放云筑魔像 Boss 同款能量激光（EnergyBeamEntity）；品阶 4（8 级）额外附加佩戴者一定比例攻击力的伤害。
 */
public class CumulusCoreItem extends RLMRelicItem {
    public static final String ABILITY_CLOUD_STRIDE = "cloud_stride";
    public static final String ABILITY_STORM_REBOUND = "storm_rebound";

    private static final int LIGHTNING_INTERVAL_TICKS = 600;
    private static final double LIGHTNING_RADIUS = 4.5D;
    private static final int MAX_DAMAGE_STACKS = 10;
    private static final double DAMAGE_PER_STACK = 0.25D;
    private static final int MAX_STRENGTH_AMPLIFIER = 4;
    private static final int BOSS_BEAM_DURATION = 55;

    @Override
    public RelicData constructDefaultRelicData() {
        return RelicData.builder()
                .abilities(AbilitiesData.builder()
                        .ability(AbilityData.builder(ABILITY_CLOUD_STRIDE)
                                .maxLevel(10)
                                .stat(StatData.builder("blast_damage")
                                        .initialValue(4.0D, 6.0D)
                                        .upgradeModifier(UpgradeOperation.ADD, 1.1D)
                                        .thresholdValue(3.0D, 20.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .stat(StatData.builder("buff_duration")
                                        .initialValue(12.0D, 16.0D)
                                        .upgradeModifier(UpgradeOperation.ADD, 1.5D)
                                        .thresholdValue(10.0D, 35.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .build())
                        .ability(AbilityData.builder(ABILITY_STORM_REBOUND)
                                .requiredLevel(3)
                                .maxLevel(10)
                                .active(CastData.builder()
                                        .type(CastType.INSTANTANEOUS)
                                        .build())
                                .stat(StatData.builder("beam_damage")
                                        .initialValue(3.0D, 4.5D)
                                        .upgradeModifier(UpgradeOperation.ADD, 0.4D)
                                        .thresholdValue(2.0D, 12.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .stat(StatData.builder("cooldown")
                                        .initialValue(14.0D, 11.0D)
                                        .upgradeModifier(UpgradeOperation.ADD, -0.55D)
                                        .thresholdValue(3.0D, 30.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .stat(StatData.builder("attack_ratio")
                                        .initialValue(0.30D, 0.45D)
                                        .upgradeModifier(UpgradeOperation.ADD, 0.04D)
                                        .thresholdValue(0.20D, 1.00D)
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
    public void curioTick(SlotContext slotContext, ItemStack stack) {
        super.curioTick(slotContext, stack);
        LivingEntity entity = slotContext.entity();
        if (entity == null || !(entity.level() instanceof ServerLevel level)) {
            return;
        }
        if (!canUseAbility(stack, ABILITY_CLOUD_STRIDE)) {
            return;
        }

        int ticks = getTimer(stack) + 1;
        long lightningInterval = RLMConfig.scaleCooldownTicks(RLMConfig.getInt(RLMConfig.CUMULUS_LIGHTNING_INTERVAL_TICKS, LIGHTNING_INTERVAL_TICKS));
        if (ticks >= lightningInterval) {
            setTimer(stack, 0);
            triggerPeriodicLightning(level, entity, stack);
        } else {
            setTimer(stack, ticks);
        }
    }

    @Override
    public void onEquip(SlotContext slotContext, ItemStack prevStack, ItemStack stack) {
        super.onEquip(slotContext, prevStack, stack);
        if (!ItemStack.isSameItem(prevStack, stack)) {
            resetStormEscalation(stack);
        }
    }

    @Override
    public void onUnequip(SlotContext slotContext, ItemStack newStack, ItemStack stack) {
        super.onUnequip(slotContext, newStack, stack);
        if (!ItemStack.isSameItem(stack, newStack)) {
            resetStormEscalation(stack);
        }
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
        super.inventoryTick(stack, level, entity, slotId, isSelected);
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

    private void triggerPeriodicLightning(ServerLevel level, LivingEntity wearer, ItemStack stack) {
        boolean rank2 = isRankUnlocked(stack, ABILITY_CLOUD_STRIDE, 2);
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

        // 2) 赋予力量增益：基础力量 I，品阶 2（4 级）起随累计落雷次数逐级提升
        int strengthAmplifier = rank2 ? Math.min(maxStrengthAmp, stackLevel) : 0;
        int buffTicks = RLMConfig.scaleDurationTicks(Math.max(40, (int) Math.round(getAbilityValue(stack, ABILITY_CLOUD_STRIDE, "buff_duration") * 20.0D)));
        wearer.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, buffTicks, strengthAmplifier, false, true));

        // 3) 独立结算周围敌人的雷电伤害：品阶 2（4 级）起按配置比例逐层递增
        double baseDamage = getAbilityValue(stack, ABILITY_CLOUD_STRIDE, "blast_damage");
        float finalDamage = (float) RLMConfig.scaleDamage(baseDamage * (1.0D + stackLevel * damagePerStack));
        DamageSource lightningSource = new DamageSource(
                level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.LIGHTNING_BOLT),
                wearer
        );

        float totalDealt = 0.0F;
        for (LivingEntity target : RLMCompatEffects.findHarmableTargets(wearer, wearer.position(), lightningRadius)) {
            if (target.hurt(lightningSource, finalDamage)) {
                totalDealt += finalDamage;
            }
        }

        if (rank2) {
            setCharges(stack, Math.min(maxStacks, stackLevel + 1));
        }

        addExperienceSafe(wearer, stack, 4.0D);
        if (totalDealt > 0.0F && rank2) {
            addExperienceSafe(wearer, stack, Math.min(12.0D, totalDealt * 0.25D));
        }
    }

    @Override
    public void castActiveAbility(ItemStack stack, Player player, String ability, CastType type, CastStage stage) {
        if (!ABILITY_STORM_REBOUND.equals(ability) || stage != CastStage.START) {
            return;
        }
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        if (isAbilityOnCooldown(stack, ABILITY_STORM_REBOUND)) {
            return;
        }

        setAbilityCooldownSeconds(stack, ABILITY_STORM_REBOUND, getAbilityValue(stack, ABILITY_STORM_REBOUND, "cooldown"));

        double beamDamage = getAbilityValue(stack, ABILITY_STORM_REBOUND, "beam_damage");
        // 品阶 4（8 级）：激光伤害额外增加佩戴者一定比例的攻击力
        if (isRankUnlocked(stack, ABILITY_STORM_REBOUND, 4)) {
            double atkRatio = getAbilityValue(stack, ABILITY_STORM_REBOUND, "attack_ratio");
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

        RLMServerScheduler.schedule(20, () -> {
            if (player.isAlive() && beam.isAlive() && player.level() == level) {
                level.playSound(null, player.blockPosition(), ModSounds.BEAM_GO.get(), SoundSource.PLAYERS, 1.2F, 1.0F);
            }
        });
    }

    @Mod.EventBusSubscriber(modid = RelicsLMCompat.MOD_ID)
    public static class CumulusCoreEvents {
        @SubscribeEvent(priority = EventPriority.LOW)
        public static void onLivingDamage(LivingDamageEvent event) {
            if (event.isCanceled() || event.getAmount() <= 0.0F) {
                return;
            }
            if (!(event.getSource().getDirectEntity() instanceof EnergyBeamEntity)
                    || !(event.getSource().getEntity() instanceof Player player)
                    || event.getEntity() == player
                    || player.level().isClientSide()) {
                return;
            }
            for (var entry : RLMRelicHelper.findEquipped(player, RLMItems.CUMULUS_CORE.get(), ABILITY_STORM_REBOUND)) {
                entry.addExperience(player, Math.min(4.0D, 0.5D + event.getAmount() * 0.15D));
                break;
            }
        }
    }
}
