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
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.GlowItemFrame;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * 吞焰胃囊（噬焰蜥专属遗物，belt）。
 * 一技能（噬焰充饥，ID 保留 flame_devour）：免疫火焰伤害并将其转化为饱食度，客户端去除燃烧火焰特效；品阶 2（4 级）每次受火伤恢复 1 点生命值。
 * 二技能（烈焰喷吐，ID 保留 magma_belch）：主动释放噬焰蜥 Boss 同款喷火实体（FireBreath）；品阶 4（8 级）附带炽火之颚 3 格推开、点燃与火焰圆环。
 */
public class MagmaMawCharmItem extends RLMRelicItem {
    public static final String ABILITY_FLAME_DEVOUR = "flame_devour";
    public static final String ABILITY_MAGMA_BELCH = "magma_belch";

    private static final long FIRE_ABSORB_COOLDOWN_TICKS = 10L;
    private static final float RANK2_HEAL_AMOUNT = 1.0F;
    private static final double PUSHBACK_RADIUS = 3.0D;
    private static final int PUSHBACK_RING_PARTICLES = 64;
    private static final long FIRE_BREATH_TRACK_TICKS = 55L;

    /**
     * 判断实体当前是否佩戴并启用了吞焰胃囊的一技能（供客户端隐藏燃烧特效使用）。
     */
    public static boolean hasFlameDevour(LivingEntity entity) {
        return !RLMRelicHelper.findEquipped(entity, RLMItems.MAGMA_MAW_CHARM.get(), ABILITY_FLAME_DEVOUR).isEmpty();
    }

    @Override
    public RelicData constructDefaultRelicData() {
        return RelicData.builder()
                .abilities(AbilitiesData.builder()
                        .ability(AbilityData.builder(ABILITY_FLAME_DEVOUR)
                                .maxLevel(10)
                                .stat(StatData.builder("conversion")
                                        .initialValue(0.5D, 1.0D)
                                        .upgradeModifier(UpgradeOperation.ADD, 0.12D)
                                        .thresholdValue(0.5D, 2.5D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .build())
                        .ability(AbilityData.builder(ABILITY_MAGMA_BELCH)
                                .requiredLevel(3)
                                .maxLevel(10)
                                .active(CastData.builder()
                                        .type(CastType.INSTANTANEOUS)
                                        .build())
                                .stat(StatData.builder("damage")
                                        .initialValue(4.0D, 6.0D)
                                        .upgradeModifier(UpgradeOperation.ADD, 0.6D)
                                        .thresholdValue(3.0D, 15.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .stat(StatData.builder("cooldown")
                                        .initialValue(12.0D, 9.0D)
                                        .upgradeModifier(UpgradeOperation.ADD, -0.5D)
                                        .thresholdValue(2.0D, 25.0D)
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
    public void castActiveAbility(ItemStack stack, Player player, String ability, CastType type, CastStage stage) {
        if (!ABILITY_MAGMA_BELCH.equals(ability) || stage != CastStage.START) {
            return;
        }
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        if (isAbilityOnCooldown(stack, ABILITY_MAGMA_BELCH)) {
            return;
        }

        setAbilityCooldownSeconds(stack, ABILITY_MAGMA_BELCH, getAbilityValue(stack, ABILITY_MAGMA_BELCH, "cooldown"));

        float breathDamage = (float) Math.max(0.0D, RLMConfig.scaleDamage(getAbilityValue(stack, ABILITY_MAGMA_BELCH, "damage")));
        FireBreath breath = new FireBreath(ModEntities.FIRE_B.get(), level, breathDamage, player);
        breath.absMoveTo(player.getX(), player.getY() + 1.0D, player.getZ(), player.yHeadRot, player.getXRot());
        level.addFreshEntity(breath);
        MagmaMawEvents.markFireBreathActive(player, level.getGameTime() + FIRE_BREATH_TRACK_TICKS);

        // 品阶 4（8 级）：附带炽火之颚 3 格推开、点燃与火焰圆环
        if (isRankUnlocked(stack, ABILITY_MAGMA_BELCH, 4)) {
            int pushed = performFieryJawPushback(level, player);
            if (pushed > 0) {
                addExperienceSafe(player, stack, 4.0D);
            }
        }
    }

    private static int performFieryJawPushback(ServerLevel level, Player player) {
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
            if (entity instanceof LivingEntity living && !RLMRelicHelper.canHarm(player, living)) {
                continue;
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

    @Mod.EventBusSubscriber(modid = RelicsLMCompat.MOD_ID)
    public static class MagmaMawEvents {
        private static final Map<LivingEntity, Long> LAST_FIRE_ABSORB_TICK = new WeakHashMap<>();
        private static final Map<Player, Long> ACTIVE_BREATH_UNTIL = new WeakHashMap<>();

        static void markFireBreathActive(Player player, long untilTick) {
            ACTIVE_BREATH_UNTIL.put(player, untilTick);
        }

        @SubscribeEvent
        public static void onLivingAttack(LivingAttackEvent event) {
            LivingEntity victim = event.getEntity();
            if (!(victim.level() instanceof ServerLevel level) || !event.getSource().is(DamageTypeTags.IS_FIRE)) {
                return;
            }
            for (var entry : RLMRelicHelper.findEquipped(victim, RLMItems.MAGMA_MAW_CHARM.get(), ABILITY_FLAME_DEVOUR)) {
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

                // 品阶 2（4 级）：每次受到火焰伤害额外恢复生命值
                if (entry.rank(2)) {
                    float healAmount = (float) RLMConfig.getDouble(RLMConfig.MAGMA_RANK2_FIRE_HEAL_AMOUNT, RANK2_HEAL_AMOUNT);
                    if (healAmount > 0.0F) {
                        victim.heal(healAmount);
                    }
                }

                entry.addExperience(victim, Math.min(4.0D, 1.0D + foodGain * 0.5D));
                break;
            }
        }

        @SubscribeEvent(priority = EventPriority.LOW)
        public static void onLivingDamage(LivingDamageEvent event) {
            if (event.isCanceled() || event.getAmount() <= 0.0F) {
                return;
            }
            if (!event.getSource().is(DamageTypes.MOB_ATTACK)
                    || !(event.getSource().getEntity() instanceof Player player)
                    || event.getEntity() == player
                    || !(player.level() instanceof ServerLevel level)) {
                return;
            }
            long until = ACTIVE_BREATH_UNTIL.getOrDefault(player, 0L);
            if (until < level.getGameTime()) {
                return;
            }
            for (var entry : RLMRelicHelper.findEquipped(player, RLMItems.MAGMA_MAW_CHARM.get(), ABILITY_MAGMA_BELCH)) {
                entry.addExperience(player, Math.min(4.0D, 0.5D + event.getAmount() * 0.15D));
                break;
            }
        }
    }
}
