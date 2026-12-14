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
import net.miauczel.legendary_monsters.entity.AnimatedMonster.Projectile.FireBreath;
import net.miauczel.legendary_monsters.entity.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.GlowItemFrame;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * 吞焰胃囊（噬焰蜥专属遗物，belt）。
 * 一技能（噬焰饱食，ID 保留 flame_devour）：每次受到火焰伤害将其免疫并转化为饱食度，同时在客户端去除燃烧时的火焰视觉特效；品阶 2 起每次受火焰伤害恢复 1 点生命值。
 * 二技能（熔岩喷火，ID 保留 magma_belch）：主动释放噬焰蜥 Boss 同款喷火实体（FireBreath）；品阶 4 起释放时附加炽火之颚 3 格推开与火焰圆环效果。
 */
public class MagmaMawCharmItem extends RLMRelicItem {
    public static final String ABILITY_FLAME_DEVOUR = "flame_devour";
    public static final String ABILITY_MAGMA_BELCH = "magma_belch";

    // 取消 LivingIncomingDamageEvent 后原版不会写入无敌帧，用 10 tick 节流对齐原版火焰每 0.5 秒触发一次的频率
    private static final long FIRE_ABSORB_COOLDOWN_TICKS = 10L;
    private static final float RANK2_HEAL_AMOUNT = 1.0F;
    private static final double PUSHBACK_RADIUS = 3.0D;
    private static final int PUSHBACK_RING_PARTICLES = 64;
    private static final long FIRE_BREATH_TRACK_TICKS = 55L;

    /**
     * 判断实体当前是否佩戴并启用了吞焰胃囊的一技能（供客户端隐藏燃烧特效使用）。
     */
    public static boolean hasFlameDevour(LivingEntity entity) {
        if (entity == null) {
            return false;
        }
        return RelicStacks.of(entity, RLMItems.MAGMA_MAW_CHARM.get(), ABILITY_FLAME_DEVOUR).iterator().hasNext();
    }

    @Override
    public RelicTemplate constructDefaultRelicTemplate() {
        return RelicTemplate.builder()
                .abilities(AbilitiesTemplate.builder()
                        .ability(AbilityTemplate.builder(ABILITY_FLAME_DEVOUR)
                                .rankModifier(2, "molten_tolerance")
                                .stat(AbilityStatTemplate.builder("conversion")
                                        .stacking(StatStackingType.BEST)
                                        .initialValue(0.5D, 1.0D)
                                        .targetValue(RelicsScalingModels.LOGARITHMIC.get(), 2.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .experienceSources(ExperienceSourcesTemplate.builder()
                                        .source("fire_devoured")
                                        .build())
                                .statistic(AbilityStatisticTemplate.builder()
                                        .metric(AbilityMetricTemplate.builder("heat_absorbed")
                                                .formatValue(v -> String.valueOf(v.intValue()))
                                                .build())
                                        .build())
                                .research(ResearchTemplate.builder()
                                        .star(0, 11, 4).star(1, 5, 12).star(2, 17, 12).star(3, 6, 22)
                                        .star(4, 16, 22).star(5, 11, 27)
                                        .link(0, 1).link(0, 2).link(1, 3).link(2, 4).link(3, 5).link(4, 5).link(1, 2)
                                        .build())
                                .build())
                        .ability(AbilityTemplate.builder(ABILITY_MAGMA_BELCH)
                                .requiredLevel(3)
                                .active(AbilityActivationType.INSTANTANEOUS)
                                .rankModifier(4, "eruption_pillar")
                                .targeting(AbilityTargetingTemplate.builder()
                                        .selector(SelectorType.HARMFUL)
                                        .build())
                                .stat(AbilityStatTemplate.builder("damage")
                                        .stacking(StatStackingType.ADDITIVE)
                                        .initialValue(4.0D, 6.0D)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 11.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .stat(AbilityStatTemplate.builder("cooldown")
                                        .stacking(StatStackingType.PARALLEL)
                                        .thresholdValue(2D, 25D)
                                        .initialValue(12.0D, 9.0D)
                                        .targetValue(RelicsScalingModels.MULTIPLICATIVE_BASE.get(), 5.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .experienceSources(ExperienceSourcesTemplate.builder()
                                        .source("magma_belch")
                                        .source(ExperienceSourceTemplate.builder("eruption")
                                                .rankModifierVisibilityState("eruption_pillar", VisibilityState.OBFUSCATED)
                                                .build())
                                        .build())
                                .statistic(AbilityStatisticTemplate.builder()
                                        .metric(AbilityMetricTemplate.builder("belch_damage")
                                                .formatValue(v -> String.valueOf(MathUtils.round(v, 1)))
                                                .build())
                                        .metric(AbilityMetricTemplate.builder("eruptions")
                                                .formatValue(v -> String.valueOf(v.intValue()))
                                                .rankModifierVisibilityState("eruption_pillar", VisibilityState.OBFUSCATED)
                                                .build())
                                        .build())
                                .research(ResearchTemplate.builder()
                                        .star(0, 11, 25).star(1, 7, 17).star(2, 15, 17).star(3, 3, 9)
                                        .star(4, 11, 6).star(5, 19, 9)
                                        .link(0, 1).link(0, 2).link(1, 3).link(1, 4).link(2, 4).link(2, 5)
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
    public void activateAbility(AbilityActivationContext context) {
        if (!ABILITY_MAGMA_BELCH.equals(context.abilityData().getId()) || context.stage() != AbilityActivationStage.START) {
            return;
        }
        Player player = context.player();
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        ItemStack stack = context.stack();
        AbilityData ability = context.abilityData();

        setAbilityCooldownSeconds(ability, ability.getStatData("cooldown").getValue());

        // 释放噬焰蜥 Boss 同款喷火实体，起始位置与朝向直接对齐施法者
        float breathDamage = (float) Math.max(0.0D, RLMConfig.scaleDamage(ability.getStatData("damage").getStackedValue()));
        FireBreath breath = new FireBreath(ModEntities.FIRE_B.get(), level, breathDamage, player);
        breath.absMoveTo(player.getX(), player.getY() + 1.0D, player.getZ(), player.yHeadRot, player.getXRot());
        level.addFreshEntity(breath);
        Events.markFireBreathActive(player, level.getGameTime() + FIRE_BREATH_TRACK_TICKS);

        // 品阶 4：附带炽火之颚的 3 格半径推开、点燃与火焰圆环效果
        if (ability.getRankModifierData("eruption_pillar").isEnabled()) {
            int pushed = performFieryJawPushback(level, player, ability);
            if (pushed > 0) {
                ability.getStatisticData().getMetricData("eruptions").addValue(1D);
                getRelicData(player, stack).getLevelingData().addExperience(ABILITY_MAGMA_BELCH, "eruption", 4.0D);
            }
        }
    }

    /**
     * 复刻炽火之颚推开技能：在 3 格半径生成火焰圆环，点燃并将范围内所有符合条件的实体推离玩家。
     */
    private static int performFieryJawPushback(ServerLevel level, Player player, AbilityData ability) {
        double px = player.getX();
        double py = player.getY();
        double pz = player.getZ();
        double pushbackRadius = RLMConfig.scaleRadius(RLMConfig.getDouble(RLMConfig.MAGMA_PUSHBACK_RADIUS, PUSHBACK_RADIUS));
        int pushbackFireTicks = RLMConfig.scaleDurationTicks(RLMConfig.getInt(RLMConfig.MAGMA_PUSHBACK_FIRE_TICKS, 80));
        double pushbackStrength = RLMConfig.getDouble(RLMConfig.MAGMA_PUSHBACK_STRENGTH, 1.1D);

        for (int i = 0; i < PUSHBACK_RING_PARTICLES; i++) {
            double angle = (Math.PI * 2.0D / PUSHBACK_RING_PARTICLES) * i;
            double rx = px + Math.cos(angle) * pushbackRadius;
            double rz = pz + Math.sin(angle) * pushbackRadius;
            level.sendParticles(ParticleTypes.FLAME, rx, py + 0.1D, rz, 1, 0.0D, 0.05D, 0.0D, 0.01D);
        }
        level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.2F, 1.0F);

        Vec3 center = player.position();
        AABB box = new AABB(center, center).inflate(pushbackRadius);
        Vec3 fallbackDir = Vec3.directionFromRotation(0.0F, player.getYRot()).normalize();
        int pushed = 0;

        for (Entity entity : level.getEntitiesOfClass(Entity.class, box)) {
            if (entity == player
                    || entity instanceof FireBreath
                    || entity instanceof GlowItemFrame
                    || entity instanceof ArmorStand
                    || entity instanceof ItemFrame
                    || entity instanceof ItemEntity) {
                continue;
            }
            if (entity instanceof LivingEntity living) {
                if (!living.isAlive()
                        || player.isAlliedTo(living)
                        || (living instanceof TamableAnimal tamable && tamable.getOwner() == player)
                        || (living instanceof Player other && !player.canHarmPlayer(other))
                        || !TargetingUtils.canHarm(player, living, ability)) {
                    continue;
                }
            }

            if (pushbackFireTicks > 0) {
                entity.setRemainingFireTicks(Math.max(entity.getRemainingFireTicks(), pushbackFireTicks));
            }
            Vec3 away = entity.position().subtract(center);
            Vec3 horiz = new Vec3(away.x, 0.0D, away.z);
            Vec3 dir = horiz.lengthSqr() > 1.0E-4D ? horiz.normalize() : fallbackDir;
            entity.setDeltaMovement(dir.x * pushbackStrength, Math.max(entity.getDeltaMovement().y, 0.25D), dir.z * pushbackStrength);
            entity.hurtMarked = true;
            pushed++;
        }
        return pushed;
    }

    @EventBusSubscriber(modid = RelicsLMCompat.MOD_ID)
    public static class Events {
        private static final Map<LivingEntity, Long> LAST_FIRE_ABSORB_TICK = new WeakHashMap<>();
        private static final Map<Player, Long> ACTIVE_BREATH_UNTIL = new WeakHashMap<>();

        static void markFireBreathActive(Player player, long untilTick) {
            ACTIVE_BREATH_UNTIL.put(player, untilTick);
        }

        @SubscribeEvent
        public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
            LivingEntity victim = event.getEntity();
            if (!(victim.level() instanceof ServerLevel level) || !event.getSource().is(DamageTypeTags.IS_FIRE)) {
                return;
            }
            for (var entry : RelicStacks.of(victim, RLMItems.MAGMA_MAW_CHARM.get(), ABILITY_FLAME_DEVOUR)) {
                // 免疫所有火焰伤害，保留服务端燃烧计时以便持续触发转化，客户端由 MagmaMawClientEvents 隐藏火焰特效
                event.setCanceled(true);

                long now = level.getGameTime();
                long absorbCd = RLMConfig.scaleCooldownTicks(RLMConfig.getInt(RLMConfig.MAGMA_FIRE_ABSORB_COOLDOWN_TICKS, (int) FIRE_ABSORB_COOLDOWN_TICKS));
                Long last = LAST_FIRE_ABSORB_TICK.get(victim);
                if (last != null && now - last < absorbCd) {
                    return;
                }
                LAST_FIRE_ABSORB_TICK.put(victim, now);

                int foodGain = Math.max(1, (int) Math.round(event.getAmount() * entry.stat("conversion")));
                float saturation = (float) RLMConfig.getDouble(RLMConfig.MAGMA_FIRE_ABSORB_SATURATION, 0.25D);
                if (victim instanceof Player player) {
                    player.getFoodData().eat(foodGain, saturation);
                }

                // 品阶 2 起：每次受到火焰伤害额外恢复生命值
                if (entry.rank("molten_tolerance")) {
                    float healAmount = (float) RLMConfig.getDouble(RLMConfig.MAGMA_RANK2_FIRE_HEAL_AMOUNT, RANK2_HEAL_AMOUNT);
                    if (healAmount > 0.0F) {
                        victim.heal(healAmount);
                    }
                }

                entry.addMetric("heat_absorbed", foodGain);
                entry.addExperience("fire_devoured", Math.min(4.0D, 1.0D + foodGain * 0.5D));
                break;
            }
        }

        @SubscribeEvent
        public static void onLivingDamagePost(LivingDamageEvent.Post event) {
            if (!event.getSource().is(DamageTypes.MOB_ATTACK)
                    || !(event.getSource().getEntity() instanceof Player player)
                    || event.getEntity() == player
                    || event.getNewDamage() <= 0.0F
                    || !(player.level() instanceof ServerLevel level)) {
                return;
            }
            long until = ACTIVE_BREATH_UNTIL.getOrDefault(player, 0L);
            if (until < level.getGameTime()) {
                return;
            }
            for (var entry : RelicStacks.of(player, RLMItems.MAGMA_MAW_CHARM.get(), ABILITY_MAGMA_BELCH)) {
                float dealt = event.getNewDamage();
                entry.addMetric("belch_damage", dealt);
                entry.addExperience("magma_belch", Math.min(4.0D, 0.5D + dealt * 0.15D));
                break;
            }
        }
    }
}
