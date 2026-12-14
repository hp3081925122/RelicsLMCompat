package com.hp.relicslmcompat.item.relics;

import com.hp.relicslmcompat.RLMConfig;
import com.hp.relicslmcompat.RelicsLMCompat;
import com.hp.relicslmcompat.init.RLMItems;
import com.hp.relicslmcompat.item.base.RLMRelicItem;
import com.hp.relicslmcompat.util.RLMCompatEffects;
import com.hp.relicslmcompat.util.RLMRelicHelper;
import com.hp.relicslmcompat.util.RLMServerScheduler;
import it.hurts.sskirillss.relics.items.relics.base.data.RelicData;
import it.hurts.sskirillss.relics.items.relics.base.data.leveling.AbilitiesData;
import it.hurts.sskirillss.relics.items.relics.base.data.leveling.AbilityData;
import it.hurts.sskirillss.relics.items.relics.base.data.leveling.LevelingData;
import it.hurts.sskirillss.relics.items.relics.base.data.leveling.StatData;
import it.hurts.sskirillss.relics.items.relics.base.data.leveling.misc.UpgradeOperation;
import it.hurts.sskirillss.relics.utils.MathUtils;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import top.theillusivec4.curios.api.SlotContext;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * 流沙诅咒匣（沙丘哨兵专属遗物，belt）。
 * 一技能（流沙爆裂，ID 保留 sand_vortex）：攻击有 30% 概率在敌我双方位置各触发一次无地形破坏爆炸（伤害=玩家攻击力，冷却 1 秒）；品阶 2（4 级）敌人死亡额外爆炸。
 * 二技能（沙海庇护，ID 保留 eroding_sands）：在沙漠群系或沙地表面提升移动速度且免疫爆炸伤害；品阶 4（8 级）自身造成的爆炸伤害提升 50%。
 */
public class SandstormCenserItem extends RLMRelicItem {
    public static final String ABILITY_SAND_VORTEX = "sand_vortex";
    public static final String ABILITY_ERODING_SANDS = "eroding_sands";

    private static final UUID DESERT_SPEED_UUID = RLMRelicHelper.uuidFor("sandstorm_censer/desert_speed");
    private static final double ATTACK_EXPLOSION_CHANCE = 0.30D;
    private static final long ATTACK_EXPLOSION_COOLDOWN_TICKS = 20L;
    private static final float RANK4_EXPLOSION_BONUS = 0.50F;

    @Override
    public RelicData constructDefaultRelicData() {
        return RelicData.builder()
                .abilities(AbilitiesData.builder()
                        .ability(AbilityData.builder(ABILITY_SAND_VORTEX)
                                .maxLevel(10)
                                .stat(StatData.builder("radius")
                                        .initialValue(2.5D, 3.2D)
                                        .upgradeModifier(UpgradeOperation.ADD, 0.22D)
                                        .thresholdValue(2.0D, 6.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .build())
                        .ability(AbilityData.builder(ABILITY_ERODING_SANDS)
                                .requiredLevel(3)
                                .maxLevel(10)
                                .stat(StatData.builder("desert_speed")
                                        .initialValue(0.15D, 0.25D)
                                        .upgradeModifier(UpgradeOperation.ADD, 0.03D)
                                        .thresholdValue(0.10D, 0.60D)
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
        if (entity == null || entity.level().isClientSide()) {
            return;
        }
        if (canUseAbility(stack, ABILITY_ERODING_SANDS) && isOnDesertOrSand(entity)) {
            double speedBonus = Math.max(0.0D, getAbilityValue(stack, ABILITY_ERODING_SANDS, "desert_speed"));
            RLMRelicHelper.setTransientModifier(entity, Attributes.MOVEMENT_SPEED, DESERT_SPEED_UUID,
                    "relics_lm_compat:sandstorm_desert_speed", speedBonus, AttributeModifier.Operation.MULTIPLY_BASE);
        } else {
            RLMRelicHelper.removeModifier(entity, Attributes.MOVEMENT_SPEED, DESERT_SPEED_UUID);
        }
    }

    @Override
    public void onUnequip(SlotContext slotContext, ItemStack newStack, ItemStack stack) {
        super.onUnequip(slotContext, newStack, stack);
        if (!ItemStack.isSameItem(stack, newStack) && slotContext.entity() != null && !slotContext.entity().level().isClientSide()) {
            RLMRelicHelper.removeModifier(slotContext.entity(), Attributes.MOVEMENT_SPEED, DESERT_SPEED_UUID);
        }
    }

    private static boolean isOnDesertOrSand(LivingEntity entity) {
        net.minecraft.core.BlockPos belowPos = net.minecraft.core.BlockPos.containing(entity.getX(), entity.getY() - 0.500001D, entity.getZ());
        if (entity.level().getBlockState(belowPos).is(BlockTags.SAND)) {
            return true;
        }
        Holder<Biome> biome = entity.level().getBiome(entity.blockPosition());
        if (biome.is(Biomes.DESERT) || biome.is(BiomeTags.IS_BADLANDS)) {
            return true;
        }
        return biome.unwrapKey()
                .map(key -> key.location().getPath().contains("desert"))
                .orElse(false);
    }

    private static float triggerExplosion(ServerLevel level, LivingEntity owner, Vec3 center, double radius,
                                          float damage, boolean hurtOwner, Set<LivingEntity> alreadyHit) {
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y, center.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS,
                0.85F, 0.9F + level.random.nextFloat() * 0.2F);

        DamageSource explosionSource = level.damageSources().explosion(owner, owner);
        float dealt = 0.0F;

        for (LivingEntity candidate : RLMCompatEffects.findHarmableTargets(owner, center, radius)) {
            if (!alreadyHit.add(candidate)) {
                continue;
            }
            if (candidate.hurt(explosionSource, damage)) {
                dealt += damage;
            }
        }

        if (hurtOwner && owner.isAlive() && alreadyHit.add(owner)) {
            owner.hurt(explosionSource, damage);
        }
        return dealt;
    }

    @Mod.EventBusSubscriber(modid = RelicsLMCompat.MOD_ID)
    public static class SandstormCenserEvents {
        private static final Map<LivingEntity, Long> LAST_EXPLOSION_TICK = new WeakHashMap<>();

        @SubscribeEvent
        public static void onLivingAttack(LivingAttackEvent event) {
            LivingEntity victim = event.getEntity();
            if (victim.level().isClientSide() || !event.getSource().is(DamageTypeTags.IS_EXPLOSION)) {
                return;
            }
            // 二技能：在沙漠群系或沙地上时免疫爆炸伤害
            if (isOnDesertOrSand(victim)) {
                for (var entry : RLMRelicHelper.findEquipped(victim, RLMItems.SANDSTORM_CENSER.get(), ABILITY_ERODING_SANDS)) {
                    event.setCanceled(true);
                    if (event.getAmount() > 0.0F) {
                        entry.addExperience(victim, Math.min(5.0D, 1.0D + event.getAmount() * 0.25D));
                    }
                    return;
                }
            }
        }

        @SubscribeEvent
        public static void onLivingHurt(LivingHurtEvent event) {
            LivingEntity victim = event.getEntity();
            if (victim.level().isClientSide() || event.getAmount() <= 0.0F || !event.getSource().is(DamageTypeTags.IS_EXPLOSION)) {
                return;
            }
            // 二技能品阶 4（8 级）：自身造成的爆炸伤害提升 50%
            if (event.getSource().getEntity() instanceof LivingEntity attacker && attacker != victim) {
                for (var entry : RLMRelicHelper.findEquipped(attacker, RLMItems.SANDSTORM_CENSER.get(), ABILITY_ERODING_SANDS)) {
                    if (entry.rank(4)) {
                        float bonusRatio = (float) RLMConfig.getDouble(RLMConfig.SANDSTORM_RANK4_EXPLOSION_BONUS, RANK4_EXPLOSION_BONUS);
                        float extra = event.getAmount() * bonusRatio;
                        event.setAmount(event.getAmount() + extra);
                        entry.addExperience(attacker, Math.min(5.0D, 0.5D + extra * 0.25D));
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
            LivingEntity target = event.getEntity();
            if (!(target.level() instanceof ServerLevel level)) {
                return;
            }
            if (event.getSource().is(DamageTypeTags.IS_EXPLOSION)) {
                return;
            }
            if (!(event.getSource().getEntity() instanceof LivingEntity attacker) || attacker == target) {
                return;
            }

            for (var entry : RLMRelicHelper.findEquipped(attacker, RLMItems.SANDSTORM_CENSER.get(), ABILITY_SAND_VORTEX)) {
                if (!RLMRelicHelper.canHarm(attacker, target)) {
                    continue;
                }
                long now = level.getGameTime();
                long explosionCd = RLMConfig.scaleCooldownTicks(RLMConfig.getInt(RLMConfig.SANDSTORM_ATTACK_EXPLOSION_COOLDOWN_TICKS, (int) ATTACK_EXPLOSION_COOLDOWN_TICKS));
                double explosionChance = RLMConfig.getDouble(RLMConfig.SANDSTORM_ATTACK_EXPLOSION_CHANCE, ATTACK_EXPLOSION_CHANCE);
                Long last = LAST_EXPLOSION_TICK.get(attacker);
                if (last != null && now - last < explosionCd) {
                    break;
                }
                if (attacker.getRandom().nextDouble() >= explosionChance) {
                    break;
                }

                LAST_EXPLOSION_TICK.put(attacker, now);
                double radius = RLMConfig.scaleRadius(entry.stat("radius"));
                double dmgRatio = RLMConfig.getDouble(RLMConfig.SANDSTORM_ATTACK_EXPLOSION_DAMAGE_RATIO, 1.0D);
                float attackDamage = (float) RLMConfig.scaleDamage(Math.max(1.0D, attacker.getAttributeValue(Attributes.ATTACK_DAMAGE)) * dmgRatio);
                Set<LivingEntity> alreadyHit = new HashSet<>();

                Vec3 targetPos = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
                Vec3 selfPos = attacker.position().add(0.0D, attacker.getBbHeight() * 0.5D, 0.0D);

                float dealt = triggerExplosion(level, attacker, targetPos, radius, attackDamage, false, alreadyHit);
                dealt += triggerExplosion(level, attacker, selfPos, radius, attackDamage, true, alreadyHit);

                entry.addExperience(attacker, 2.0D);
                if (dealt > 0.0F) {
                    entry.addExperience(attacker, Math.min(6.0D, dealt * 0.2D));
                }
                break;
            }
        }

        @SubscribeEvent
        public static void onLivingDeath(LivingDeathEvent event) {
            LivingEntity victim = event.getEntity();
            if (!(victim.level() instanceof ServerLevel level)) {
                return;
            }
            LivingEntity killer = event.getSource().getEntity() instanceof LivingEntity direct
                    ? direct
                    : victim.getKillCredit();
            if (killer == null || killer == victim || killer.isAlliedTo(victim)) {
                return;
            }

            for (var entry : RLMRelicHelper.findEquipped(killer, RLMItems.SANDSTORM_CENSER.get(), ABILITY_SAND_VORTEX)) {
                if (!entry.rank(2) || !RLMRelicHelper.canHarm(killer, victim, false)) {
                    continue;
                }
                double radius = RLMConfig.scaleRadius(entry.stat("radius"));
                double deathRatio = RLMConfig.getDouble(RLMConfig.SANDSTORM_DEATH_EXPLOSION_DAMAGE_RATIO, 1.0D);
                float attackDamage = (float) RLMConfig.scaleDamage(Math.max(1.0D, killer.getAttributeValue(Attributes.ATTACK_DAMAGE)) * deathRatio);
                Vec3 deathPos = victim.position().add(0.0D, victim.getBbHeight() * 0.5D, 0.0D);

                RLMServerScheduler.schedule(2, () -> {
                    if (!killer.isAlive() || killer.level() != level) {
                        return;
                    }
                    Set<LivingEntity> alreadyHit = new HashSet<>();
                    alreadyHit.add(victim);
                    float dealt = triggerExplosion(level, killer, deathPos, radius, attackDamage, false, alreadyHit);
                    if (dealt > 0.0F) {
                        entry.addExperience(killer, Math.min(6.0D, dealt * 0.2D));
                    }
                });
                break;
            }
        }
    }
}
