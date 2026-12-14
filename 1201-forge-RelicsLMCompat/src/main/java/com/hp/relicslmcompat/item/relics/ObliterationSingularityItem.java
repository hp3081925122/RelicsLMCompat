package com.hp.relicslmcompat.item.relics;

import com.hp.relicslmcompat.RLMConfig;
import com.hp.relicslmcompat.RelicsLMCompat;
import com.hp.relicslmcompat.init.RLMItems;
import com.hp.relicslmcompat.item.base.RLMRelicItem;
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
import net.miauczel.legendary_monsters.damagetype.ModDamageTypes;
import net.miauczel.legendary_monsters.entity.AnimatedMonster.Effect.CameraShakeEntity;
import net.miauczel.legendary_monsters.entity.AnimatedMonster.Projectile.AnnihilationBeamEntity;
import net.miauczel.legendary_monsters.entity.AnimatedMonster.Projectile.AnnihilationBombEntity;
import net.miauczel.legendary_monsters.entity.AnimatedMonster.Projectile.SmallAnnihilationBombEntity;
import net.miauczel.legendary_monsters.entity.ModEntities;
import net.miauczel.legendary_monsters.sound.ModSounds;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import top.theillusivec4.curios.api.SlotContext;

/**
 * 湮灭奇点核心（湮灭构造体终局 Boss 专属遗物，charm）。
 * 技能 1（原子分裂炮，ID 保留 obliteration_blitz）：点按主动蓄力 1.5 秒，蓄满发射传奇怪物原生湮灭光束；发射时潜行则改为发射大型可分裂的湮灭爆弹；品阶 3（6 级）对 ≤22% 血量目标爆发斩杀。
 * 技能 2（湮灭反爆，ID 保留 unbreakable_matrix）：受到实体攻击时，在伤害来源脚下生成一枚大型可分裂的湮灭爆弹；品阶 5（10 级）触发时清空原子分裂炮冷却。
 */
public class ObliterationSingularityItem extends RLMRelicItem {
    public static final String ABILITY_OBLITERATION_BLITZ = "obliteration_blitz";
    public static final String ABILITY_UNBREAKABLE_MATRIX = "unbreakable_matrix";

    private static final int CHARGE_TICKS = 30;
    private static final int SPLIT_BOMBS_COUNT = 16;
    private static final long RELIC_FIRE_WINDOW_TICKS = 120L;
    private static final String TAG_RELIC_PROJECTILE = "rlm_atom_splitter_projectile";
    private static final String TAG_LAST_FIRE_TICK = "rlm_atom_splitter_last_fire_tick";

    @Override
    public RelicData constructDefaultRelicData() {
        return RelicData.builder()
                .abilities(AbilitiesData.builder()
                        .ability(AbilityData.builder(ABILITY_OBLITERATION_BLITZ)
                                .maxLevel(10)
                                .active(CastData.builder()
                                        .type(CastType.INSTANTANEOUS)
                                        .build())
                                .stat(StatData.builder("distance")
                                        .initialValue(16.0D, 22.0D)
                                        .upgradeModifier(UpgradeOperation.ADD, 1.7D)
                                        .thresholdValue(12.0D, 40.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .stat(StatData.builder("beam_damage")
                                        .initialValue(10.0D, 14.0D)
                                        .upgradeModifier(UpgradeOperation.ADD, 1.6D)
                                        .thresholdValue(8.0D, 35.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .stat(StatData.builder("cooldown")
                                        .initialValue(14.0D, 10.0D)
                                        .upgradeModifier(UpgradeOperation.ADD, -0.75D)
                                        .thresholdValue(2.5D, 25.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .build())
                        .ability(AbilityData.builder(ABILITY_UNBREAKABLE_MATRIX)
                                .requiredLevel(4)
                                .maxLevel(10)
                                .stat(StatData.builder("shock_damage")
                                        .initialValue(7.0D, 10.0D)
                                        .upgradeModifier(UpgradeOperation.ADD, 0.95D)
                                        .thresholdValue(5.0D, 24.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .stat(StatData.builder("split_count")
                                        .initialValue(8.0D, 12.0D)
                                        .upgradeModifier(UpgradeOperation.ADD, 0.6D)
                                        .thresholdValue(4.0D, 18.0D)
                                        .formatValue(v -> (int) MathUtils.round(v, 0))
                                        .build())
                                .stat(StatData.builder("cooldown")
                                        .initialValue(18.0D, 14.0D)
                                        .upgradeModifier(UpgradeOperation.ADD, -1.0D)
                                        .thresholdValue(3.0D, 30.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .build())
                        .build())
                .leveling(LevelingData.builder()
                        .initialCost(120)
                        .maxLevel(20)
                        .step(180)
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
        int matrixCd = getSecondaryTimer(stack);
        if (matrixCd > 0) {
            setSecondaryTimer(stack, matrixCd - 1);
        }

        int chargeTicks = getTimer(stack);
        if (chargeTicks <= 0) {
            return;
        }
        if (!(entity instanceof Player player) || !(entity.level() instanceof ServerLevel level) || !player.isAlive()) {
            setTimer(stack, 0);
            return;
        }
        if (chargeTicks > 1) {
            setTimer(stack, chargeTicks - 1);
        } else {
            setTimer(stack, 0);
            fireAtomSplitter(level, player, stack);
        }
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
        super.inventoryTick(stack, level, entity, slotId, isSelected);
        if (!level.isClientSide() && slotId >= 0 && getTimer(stack) > 0) {
            setTimer(stack, 0);
        }
    }

    @Override
    public void castActiveAbility(ItemStack stack, Player player, String ability, CastType type, CastStage stage) {
        if (!ABILITY_OBLITERATION_BLITZ.equals(ability) || stage != CastStage.START) {
            return;
        }
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        if (isAbilityOnCooldown(stack, ABILITY_OBLITERATION_BLITZ) || getTimer(stack) > 0) {
            return;
        }

        int chargeTicks = RLMConfig.getInt(RLMConfig.OBLITERATION_CHARGE_TICKS, CHARGE_TICKS);
        setTimer(stack, chargeTicks);
        setAbilityCooldownSeconds(stack, ABILITY_OBLITERATION_BLITZ, chargeTicks / 20.0D);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.ANNIHILATION_LASER_CHARGE.get(), SoundSource.PLAYERS, 2.2F, 1.5F);
    }

    private void fireAtomSplitter(ServerLevel level, Player player, ItemStack stack) {
        if (!canUseAbility(stack, ABILITY_OBLITERATION_BLITZ)) {
            return;
        }

        setAbilityCooldownSeconds(stack, ABILITY_OBLITERATION_BLITZ, getAbilityValue(stack, ABILITY_OBLITERATION_BLITZ, "cooldown"));
        float range = (float) RLMConfig.scaleRadius(getAbilityValue(stack, ABILITY_OBLITERATION_BLITZ, "distance"));
        float baseDamage = (float) RLMConfig.scaleDamage(getAbilityValue(stack, ABILITY_OBLITERATION_BLITZ, "beam_damage"));
        player.getPersistentData().putLong(TAG_LAST_FIRE_TICK, level.getGameTime());

        if (!player.isShiftKeyDown()) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    ModSounds.ANNIHILATION_LASER_SINGLE_SHOOT.get(), SoundSource.PLAYERS, 2.5F, 1.0F);
            CameraShakeEntity.cameraShake(level, player.position(), 30.0F, 0.1F, 5, 5);

            float yawRad = (float) ((player.getYHeadRot() + 90.0F) * Math.PI / 180.0D);
            float pitchRad = (float) ((-player.getXRot()) * Math.PI / 180.0D);
            float beamRadius = range * 2.0F;
            AnnihilationBeamEntity beam = new AnnihilationBeamEntity(
                    ModEntities.ANNIHILATION_BEAM.get(),
                    level,
                    player,
                    player.getX(),
                    player.getY() + 1.0D,
                    player.getZ(),
                    yawRad,
                    pitchRad,
                    10,
                    baseDamage,
                    0.0F,
                    1,
                    false,
                    0.0F,
                    0.0F,
                    0.0F,
                    false,
                    beamRadius
            );
            beam.setRadius(beamRadius);
            beam.addTag(TAG_RELIC_PROJECTILE);
            level.addFreshEntity(beam);
        } else {
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    ModSounds.THE_WARPED_ONE_SHOOT.get(), SoundSource.PLAYERS, 2.5F, 1.0F);

            float bombRatio = (float) RLMConfig.getDouble(RLMConfig.OBLITERATION_SNEAK_BOMB_DAMAGE_RATIO, 0.70D);
            int splitBombsCount = RLMConfig.getInt(RLMConfig.OBLITERATION_SNEAK_BOMB_SPLIT_COUNT, SPLIT_BOMBS_COUNT);
            float bombDamage = Math.max(0.0F, baseDamage * bombRatio);
            AnnihilationBombEntity bomb = new AnnihilationBombEntity(
                    ModEntities.ANNIHILATION_BOMB_ENTITY.get(),
                    level,
                    player,
                    bombDamage,
                    splitBombsCount,
                    false
            );
            bomb.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 1.0F, 1.0F);
            bomb.setPosRaw(player.getX(), player.getY() + 1.0D, player.getZ());
            bomb.setOwner(player);
            bomb.addTag(TAG_RELIC_PROJECTILE);
            level.addFreshEntity(bomb);
        }

        addExperienceSafe(player, stack, 3.0D);
    }

    @Mod.EventBusSubscriber(modid = RelicsLMCompat.MOD_ID)
    public static class ObliterationSingularityEvents {
        private static boolean isFromRelicAnnihilation(LivingEntity sourceEntity, Entity direct) {
            boolean fromRelicProjectile = direct != null && direct.getTags().contains(TAG_RELIC_PROJECTILE);
            boolean fromRelicWindow = (direct == sourceEntity || direct instanceof SmallAnnihilationBombEntity)
                    && (sourceEntity.level().getGameTime() - sourceEntity.getPersistentData().getLong(TAG_LAST_FIRE_TICK)) <= RELIC_FIRE_WINDOW_TICKS;
            return fromRelicProjectile || fromRelicWindow;
        }

        @SubscribeEvent(priority = EventPriority.HIGH)
        public static void onLivingAttack(LivingAttackEvent event) {
            LivingEntity victim = event.getEntity();
            if (victim.level().isClientSide() || event.getAmount() <= 0.0F) {
                return;
            }
            if (!event.getSource().is(ModDamageTypes.ANNIHILATION)
                    || !(event.getSource().getEntity() instanceof LivingEntity sourceEntity)) {
                return;
            }
            if (!isFromRelicAnnihilation(sourceEntity, event.getSource().getDirectEntity())) {
                return;
            }
            // 防自伤与友军过滤
            if (victim == sourceEntity || !RLMRelicHelper.canHarm(sourceEntity, victim)) {
                event.setCanceled(true);
            }
        }

        @SubscribeEvent(priority = EventPriority.HIGH)
        public static void onLivingHurt(LivingHurtEvent event) {
            LivingEntity victim = event.getEntity();
            if (victim.level().isClientSide() || event.getAmount() <= 0.0F) {
                return;
            }

            // 攻击方处理：品阶 3（6 级）终局处决与经验
            if (event.getSource().is(ModDamageTypes.ANNIHILATION)
                    && event.getSource().getEntity() instanceof LivingEntity sourceEntity
                    && isFromRelicAnnihilation(sourceEntity, event.getSource().getDirectEntity())) {
                if (victim == sourceEntity || !RLMRelicHelper.canHarm(sourceEntity, victim)) {
                    event.setCanceled(true);
                    return;
                }
                for (var entry : RLMRelicHelper.findEquipped(sourceEntity, RLMItems.OBLITERATION_SINGULARITY.get(), ABILITY_OBLITERATION_BLITZ)) {
                    float dmg = event.getAmount();
                    float execThreshold = (float) RLMConfig.getDouble(RLMConfig.OBLITERATION_RANK3_EXECUTE_HEALTH_THRESHOLD, 0.22D);
                    if (entry.rank(3) && victim.getHealth() <= victim.getMaxHealth() * execThreshold) {
                        float instantKillCap = (float) RLMConfig.getDouble(RLMConfig.OBLITERATION_RANK3_INSTANT_KILL_MAX_HEALTH, 120.0D);
                        float bossBonusRatio = (float) RLMConfig.getDouble(RLMConfig.OBLITERATION_RANK3_BOSS_BONUS_DAMAGE_RATIO, 1.25D);
                        dmg += victim.getMaxHealth() <= instantKillCap ? victim.getHealth() + 10.0F : dmg * bossBonusRatio;
                        entry.addExperience(sourceEntity, 5.0D);
                    }
                    event.setAmount(dmg);
                    entry.addExperience(sourceEntity, Math.min(8.0D, dmg * 0.15D));
                    break;
                }
            }

            if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                return;
            }

            // 二技能湮灭反爆：受到实体攻击时在伤害来源脚下生成大型可分裂湮灭爆弹
            Entity rawSource = event.getSource().getEntity();
            if (rawSource == null) {
                rawSource = event.getSource().getDirectEntity();
            }
            if (!(rawSource instanceof LivingEntity attacker) || attacker == victim || !attacker.isAlive()) {
                return;
            }
            if (!(victim.level() instanceof ServerLevel level)) {
                return;
            }

            for (var entry : RLMRelicHelper.findEquipped(victim, RLMItems.OBLITERATION_SINGULARITY.get(), ABILITY_UNBREAKABLE_MATRIX)) {
                ObliterationSingularityItem relic = entry.relic();
                ItemStack stack = entry.stack();
                if (relic.getSecondaryTimer(stack) > 0) {
                    continue;
                }
                if (!RLMRelicHelper.canHarm(victim, attacker)) {
                    continue;
                }

                int cdTicks = Math.max(1, (int) RLMConfig.scaleCooldownTicks(Math.max(20L, Math.round(entry.stat("cooldown") * 20.0D))));
                relic.setSecondaryTimer(stack, cdTicks);
                victim.getPersistentData().putLong(TAG_LAST_FIRE_TICK, level.getGameTime());

                float bombDamage = (float) RLMConfig.scaleDamage(entry.stat("shock_damage"));
                int splitCount = Math.max(4, (int) Math.round(entry.stat("split_count")));

                AnnihilationBombEntity bomb = new AnnihilationBombEntity(
                        ModEntities.ANNIHILATION_BOMB_ENTITY.get(),
                        level,
                        victim,
                        bombDamage,
                        splitCount,
                        false
                );
                bomb.setPosRaw(attacker.getX(), attacker.getY() + 0.35D, attacker.getZ());
                bomb.setDeltaMovement(0.0D, -0.45D, 0.0D);
                bomb.setOwner(victim);
                bomb.addTag(TAG_RELIC_PROJECTILE);
                level.addFreshEntity(bomb);
                level.playSound(null, attacker.getX(), attacker.getY(), attacker.getZ(),
                        ModSounds.THE_WARPED_ONE_SHOOT.get(), SoundSource.PLAYERS, 1.4F, 1.0F);

                // 品阶 5（10 级）：触发湮灭反爆时瞬间清空原子分裂炮冷却
                if (entry.rank(5)) {
                    relic.reduceAbilityCooldownFraction(stack, ABILITY_OBLITERATION_BLITZ, 0.0D);
                }

                entry.addExperience(victim, 6.0D);
                break;
            }
        }
    }
}
