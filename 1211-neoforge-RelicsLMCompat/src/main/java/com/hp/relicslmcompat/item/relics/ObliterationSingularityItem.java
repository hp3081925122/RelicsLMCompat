package com.hp.relicslmcompat.item.relics;

import com.hp.relicslmcompat.RLMConfig;
import com.hp.relicslmcompat.RelicsLMCompat;
import com.hp.relicslmcompat.init.RLMItems;
import com.hp.relicslmcompat.item.base.RLMRelicItem;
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
import it.hurts.sskirillss.relics.utils.TargetingUtils;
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
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import top.theillusivec4.curios.api.SlotContext;

/**
 * 湮灭奇点核心（湮灭构造体终局 Boss 专属遗物，charm）。
 * 技能 1：原子分裂炮（点按主动蓄力 1.5 秒，蓄满发射传奇怪物原生湮灭光束；发射时潜行则改为发射大型可分裂的湮灭爆弹；Rank 3 终局处决对低血目标爆发斩杀）。
 * 技能 2：湮灭反爆（受到实体攻击时，在伤害来源脚下生成一枚大型可分裂的湮灭爆弹；Rank 5 触发时清空原子分裂炮冷却）。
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
    public RelicTemplate constructDefaultRelicTemplate() {
        return RelicTemplate.builder()
                .abilities(AbilitiesTemplate.builder()
                        .ability(AbilityTemplate.builder(ABILITY_OBLITERATION_BLITZ)
                                .active(AbilityActivationType.INSTANTANEOUS)
                                .rankModifier(3, "final_execution")
                                .targeting(AbilityTargetingTemplate.builder()
                                        .selector(SelectorType.HARMFUL)
                                        .build())
                                .stat(AbilityStatTemplate.builder("distance")
                                        .stacking(StatStackingType.BEST)
                                        .initialValue(16.0D, 22.0D)
                                        .targetValue(RelicsScalingModels.LOGARITHMIC.get(), 36.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .stat(AbilityStatTemplate.builder("beam_damage")
                                        .stacking(StatStackingType.ADDITIVE)
                                        .initialValue(10.0D, 14.0D)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 28.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .stat(AbilityStatTemplate.builder("cooldown")
                                        .stacking(StatStackingType.PARALLEL)
                                        .thresholdValue(2.5D, 25D)
                                        .initialValue(14D, 10D)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 4.5D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .experienceSources(ExperienceSourcesTemplate.builder()
                                        .source("obliteration_blitz")
                                        .source(ExperienceSourceTemplate.builder("executions")
                                                .rankModifierVisibilityState("final_execution", VisibilityState.OBFUSCATED)
                                                .build())
                                        .build())
                                .statistic(AbilityStatisticTemplate.builder()
                                        .metric(AbilityMetricTemplate.builder("blitz_casts")
                                                .formatValue(v -> String.valueOf(v.intValue()))
                                                .build())
                                        .metric(AbilityMetricTemplate.builder("blitz_damage")
                                                .formatValue(v -> String.valueOf(MathUtils.round(v, 1)))
                                                .build())
                                        .build())
                                .research(ResearchTemplate.builder()
                                        .star(0, 3, 25).star(1, 8, 19).star(2, 11, 15).star(3, 14, 11)
                                        .star(4, 19, 5).star(5, 5, 9).star(6, 17, 21)
                                        .link(0, 1).link(1, 2).link(2, 3).link(3, 4).link(5, 2).link(2, 6)
                                        .build())
                                .build())
                        .ability(AbilityTemplate.builder(ABILITY_UNBREAKABLE_MATRIX)
                                .requiredLevel(4)
                                .rankModifier(5, "singularity_overload")
                                .targeting(AbilityTargetingTemplate.builder()
                                        .selector(SelectorType.HARMFUL)
                                        .build())
                                .stat(AbilityStatTemplate.builder("shock_damage")
                                        .stacking(StatStackingType.ADDITIVE)
                                        .initialValue(7.0D, 10.0D)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 18.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .stat(AbilityStatTemplate.builder("split_count")
                                        .stacking(StatStackingType.BEST)
                                        .initialValue(8.0D, 12.0D)
                                        .targetValue(RelicsScalingModels.LOGARITHMIC.get(), 16.0D)
                                        .formatValue(v -> (int) MathUtils.round(v, 0))
                                        .build())
                                .stat(AbilityStatTemplate.builder("cooldown")
                                        .stacking(StatStackingType.PARALLEL)
                                        .thresholdValue(3D, 30D)
                                        .initialValue(18D, 14D)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 6D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .experienceSources(ExperienceSourcesTemplate.builder()
                                        .source("matrix_triggered")
                                        .build())
                                .statistic(AbilityStatisticTemplate.builder()
                                        .metric(AbilityMetricTemplate.builder("matrix_triggers")
                                                .formatValue(v -> String.valueOf(v.intValue()))
                                                .build())
                                        .build())
                                .research(ResearchTemplate.builder()
                                        .star(0, 11, 4).star(1, 18, 9).star(2, 18, 21).star(3, 11, 26)
                                        .star(4, 4, 21).star(5, 4, 9).star(6, 11, 15)
                                        .link(0, 1).link(1, 2).link(2, 3).link(3, 4).link(4, 5).link(5, 0)
                                        .link(0, 6).link(2, 6).link(4, 6)
                                        .build())
                                .build())
                        .build())
                .leveling(LevelingTemplate.builder()
                        .initialCost(120)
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

        // 处理原子分裂炮 1.5 秒自动蓄力倒计时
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
        // Curios 每刻会先以 slotId = -1 调用 inventoryTick 再调用 curioTick，仅当物品真正处于背包槽位（slotId >= 0）时才取消蓄力
        if (!level.isClientSide() && slotId >= 0 && getTimer(stack) > 0) {
            RelicsLMCompat.LOGGER.debug("[AtomSplitter] Charge cancelled because relic moved to inventory slot {} for entity {}", slotId, entity.getName().getString());
            setTimer(stack, 0);
        }
    }

    @Override
    public void activateAbility(AbilityActivationContext context) {
        if (!ABILITY_OBLITERATION_BLITZ.equals(context.abilityData().getId()) || context.stage() != AbilityActivationStage.START) {
            return;
        }
        Player player = context.player();
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        ItemStack stack = context.stack();
        AbilityData ability = context.abilityData();
        if (getTimer(stack) > 0) {
            RelicsLMCompat.LOGGER.debug("[AtomSplitter] Ignored activation for {} because charge timer is still {}", player.getName().getString(), getTimer(stack));
            return;
        }

        // 启动自动蓄力，期间玩家可自由移动瞄准，发射瞬间根据潜行决定形态
        int chargeTicks = RLMConfig.getInt(RLMConfig.OBLITERATION_CHARGE_TICKS, CHARGE_TICKS);
        setTimer(stack, chargeTicks);
        setAbilityCooldownSeconds(ability, chargeTicks / 20.0D);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.ANNIHILATION_LASER_CHARGE.get(), SoundSource.PLAYERS, 2.2F, 1.5F);
        RelicsLMCompat.LOGGER.debug("[AtomSplitter] Charge started for {} ({} ticks, sneaking={})",
                player.getName().getString(), chargeTicks, player.isShiftKeyDown());
    }

    /**
     * 蓄力完成后按当前准星发射传奇怪物原生湮灭光束或潜行可分裂湮灭爆弹。
     */
    private void fireAtomSplitter(ServerLevel level, Player player, ItemStack stack) {
        AbilityData ability = getRelicData(player, stack).getAbilitiesData().getAbilityData(ABILITY_OBLITERATION_BLITZ);
        if (ability == null || !ability.isUnlocked() || !ability.isEnabled()) {
            RelicsLMCompat.LOGGER.debug("[AtomSplitter] Fire aborted for {}: ability unavailable (null={}, unlocked={}, enabled={})",
                    player.getName().getString(), ability == null, ability != null && ability.isUnlocked(), ability != null && ability.isEnabled());
            return;
        }

        setAbilityCooldownSeconds(ability, ability.getStatData("cooldown").getValue());
        float range = (float) RLMConfig.scaleRadius(ability.getStatData("distance").getValue());
        float baseDamage = (float) RLMConfig.scaleDamage(ability.getStatData("beam_damage").getStackedValue());
        player.getPersistentData().putLong(TAG_LAST_FIRE_TICK, level.getGameTime());

        if (!player.isShiftKeyDown()) {
            // 非潜行：发射传奇怪物原生湮灭光束（玩家施放时原生实体内部会将 B_RADIUS 除以 2，故传入 2 倍射程以匹配面板距离）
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
            boolean spawned = level.addFreshEntity(beam);
            RelicsLMCompat.LOGGER.debug("[AtomSplitter] Fired AnnihilationBeam for {}: spawned={}, entityId={}, range={}, beamRadius={}, damage={}, yawRad={}, pitchRad={}",
                    player.getName().getString(), spawned, beam.getId(), range, beamRadius, baseDamage, yawRad, pitchRad);
        } else {
            // 潜行：发射传奇怪物原生大型可分裂湮灭爆弹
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
            boolean spawned = level.addFreshEntity(bomb);
            RelicsLMCompat.LOGGER.debug("[AtomSplitter] Fired AnnihilationBomb for {}: spawned={}, entityId={}, damage={}, splitCount={}",
                    player.getName().getString(), spawned, bomb.getId(), bombDamage, splitBombsCount);
        }

        ability.getStatisticData().getMetricData("blitz_casts").addValue(1D);
        getRelicData(player, stack).getLevelingData().addExperience(ABILITY_OBLITERATION_BLITZ, "obliteration_blitz", 3D);
    }

    @EventBusSubscriber(modid = RelicsLMCompat.MOD_ID)
    public static class Events {
        @SubscribeEvent(priority = EventPriority.HIGH)
        public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
            LivingEntity victim = event.getEntity();
            if (victim.level().isClientSide() || event.getAmount() <= 0.0F) {
                return;
            }

            // 攻击方处理：为遗物生成的湮灭光束/爆弹应用防自伤、友军过滤、Rank 3 处决与经验统计
            if (event.getSource().is(ModDamageTypes.ANNIHILATION) && event.getSource().getEntity() instanceof LivingEntity sourceEntity) {
                Entity direct = event.getSource().getDirectEntity();
                boolean fromRelicProjectile = direct != null && direct.getTags().contains(TAG_RELIC_PROJECTILE);
                boolean fromRelicWindow = (direct == sourceEntity || direct instanceof SmallAnnihilationBombEntity)
                        && (sourceEntity.level().getGameTime() - sourceEntity.getPersistentData().getLong(TAG_LAST_FIRE_TICK)) <= RELIC_FIRE_WINDOW_TICKS;

                if (fromRelicProjectile || fromRelicWindow) {
                    // 防止贴脸爆弹与分裂子爆弹伤害佩戴者自身
                    if (victim == sourceEntity) {
                        event.setCanceled(true);
                        return;
                    }

                    boolean handledByBlitz = false;
                    for (var entry : RelicStacks.of(sourceEntity, RLMItems.OBLITERATION_SINGULARITY.get(), ABILITY_OBLITERATION_BLITZ)) {
                        handledByBlitz = true;
                        if (!TargetingUtils.canHarm(sourceEntity, victim, entry.stack(), ABILITY_OBLITERATION_BLITZ)) {
                            event.setCanceled(true);
                            return;
                        }

                        float dmg = event.getAmount();

                        // Rank 3 终局处决：低于血量阈值爆发高额终结伤害
                        float execThreshold = (float) RLMConfig.getDouble(RLMConfig.OBLITERATION_RANK3_EXECUTE_HEALTH_THRESHOLD, 0.22D);
                        if (entry.rank("final_execution") && victim.getHealth() <= victim.getMaxHealth() * execThreshold) {
                            float instantKillCap = (float) RLMConfig.getDouble(RLMConfig.OBLITERATION_RANK3_INSTANT_KILL_MAX_HEALTH, 120.0D);
                            float bossBonusRatio = (float) RLMConfig.getDouble(RLMConfig.OBLITERATION_RANK3_BOSS_BONUS_DAMAGE_RATIO, 1.25D);
                            dmg += victim.getMaxHealth() <= instantKillCap ? victim.getHealth() + 10.0F : dmg * bossBonusRatio;
                            entry.addExperience("executions", 5.0D);
                        }

                        event.setAmount(dmg);
                        entry.addMetric("blitz_damage", dmg);
                        entry.addExperience("obliteration_blitz", Math.min(8.0D, dmg * 0.15D));
                        break;
                    }

                    if (!handledByBlitz) {
                        for (var entry : RelicStacks.of(sourceEntity, RLMItems.OBLITERATION_SINGULARITY.get(), ABILITY_UNBREAKABLE_MATRIX)) {
                            if (!TargetingUtils.canHarm(sourceEntity, victim, entry.stack(), ABILITY_UNBREAKABLE_MATRIX)) {
                                event.setCanceled(true);
                                return;
                            }
                            break;
                        }
                    }
                }
            }

            if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                return;
            }

            // 获取伤害来源实体（优先真实攻击者，兼容直接伤害实体），环境伤害或自伤不触发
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

            for (var entry : RelicStacks.of(victim, RLMItems.OBLITERATION_SINGULARITY.get(), ABILITY_UNBREAKABLE_MATRIX)) {
                ObliterationSingularityItem relic = (ObliterationSingularityItem) entry.relic();
                ItemStack stack = entry.stack();
                if (relic.getSecondaryTimer(stack) > 0) {
                    continue;
                }
                if (!TargetingUtils.canHarm(victim, attacker, stack, ABILITY_UNBREAKABLE_MATRIX)) {
                    continue;
                }

                // 触发湮灭反爆：在伤害来源脚下生成传奇怪物原生大型可分裂湮灭爆弹
                int cdTicks = Math.max(1, (int) RLMConfig.scaleCooldownTicks(Math.max(20L, Math.round(entry.stat("cooldown") * 20.0D))));
                relic.setSecondaryTimer(stack, cdTicks);
                victim.getPersistentData().putLong(TAG_LAST_FIRE_TICK, level.getGameTime());

                float bombDamage = (float) RLMConfig.scaleDamage(entry.stackedStat("shock_damage"));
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
                boolean spawned = level.addFreshEntity(bomb);
                level.playSound(null, attacker.getX(), attacker.getY(), attacker.getZ(),
                        ModSounds.THE_WARPED_ONE_SHOOT.get(), SoundSource.PLAYERS, 1.4F, 1.0F);
                RelicsLMCompat.LOGGER.debug("[AtomSplitter] Retaliation bomb spawned under {} for {}: spawned={}, entityId={}, damage={}, splitCount={}",
                        attacker.getName().getString(), victim.getName().getString(), spawned, bomb.getId(), bombDamage, splitCount);

                // Rank 5 奇点超载：触发湮灭反爆时瞬间清空原子分裂炮冷却
                if (entry.rank("singularity_overload")) {
                    AbilityData blitz = entry.relicData().getAbilitiesData().getAbilityData(ABILITY_OBLITERATION_BLITZ);
                    if (blitz != null) {
                        relic.reduceAbilityCooldownFraction(blitz, 0.0D);
                    }
                }

                entry.addMetric("matrix_triggers", 1D);
                entry.addExperience("matrix_triggered", 6D);
                break;
            }
        }
    }
}
