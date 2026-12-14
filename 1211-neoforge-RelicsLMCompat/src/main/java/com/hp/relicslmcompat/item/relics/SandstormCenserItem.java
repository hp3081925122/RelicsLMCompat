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
import it.hurts.sskirillss.relics.utils.ServerScheduler;
import it.hurts.sskirillss.relics.utils.TargetingUtils;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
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
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import top.theillusivec4.curios.api.SlotContext;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * 流沙诅咒匣（沙丘哨兵专属遗物，belt）。
 * 一技能（流沙爆裂，ID 保留 sand_vortex）：攻击有 30% 概率在敌我双方位置各触发一次无地形破坏爆炸（伤害等同于玩家攻击力，冷却 1 秒）；品阶 2 起敌人死亡时额外触发一次爆炸。
 * 二技能（沙海庇护，ID 保留 eroding_sands）：在沙漠群系或沙地表面提升移动速度且免疫爆炸伤害；品阶 4 起自身造成的爆炸伤害提升 50%。
 */
public class SandstormCenserItem extends RLMRelicItem {
    public static final String ABILITY_SAND_VORTEX = "sand_vortex";
    public static final String ABILITY_ERODING_SANDS = "eroding_sands";

    private static final ResourceLocation DESERT_SPEED_ATTR = RelicsLMCompat.id("sandstorm_censer/desert_speed");

    private static final double ATTACK_EXPLOSION_CHANCE = 0.30D;
    private static final long ATTACK_EXPLOSION_COOLDOWN_TICKS = 20L;
    private static final float RANK4_EXPLOSION_BONUS = 0.50F;

    @Override
    public RelicTemplate constructDefaultRelicTemplate() {
        return RelicTemplate.builder()
                .abilities(AbilitiesTemplate.builder()
                        .ability(AbilityTemplate.builder(ABILITY_SAND_VORTEX)
                                .rankModifier(2, "quicksand_sink")
                                .targeting(AbilityTargetingTemplate.builder()
                                        .selector(SelectorType.HARMFUL)
                                        .build())
                                .stat(AbilityStatTemplate.builder("radius")
                                        .stacking(StatStackingType.BEST)
                                        .initialValue(2.5D, 3.2D)
                                        .targetValue(RelicsScalingModels.LOGARITHMIC.get(), 5.0D)
                                        .formatValue(v -> MathUtils.round(v, 1))
                                        .build())
                                .experienceSources(ExperienceSourcesTemplate.builder()
                                        .source("vortex_cast")
                                        .source("vortex_damage")
                                        .build())
                                .statistic(AbilityStatisticTemplate.builder()
                                        .metric(AbilityMetricTemplate.builder("vortices_summoned")
                                                .formatValue(v -> String.valueOf(v.intValue()))
                                                .build())
                                        .metric(AbilityMetricTemplate.builder("vortex_damage")
                                                .formatValue(v -> String.valueOf(MathUtils.round(v, 1)))
                                                .build())
                                        .build())
                                .research(ResearchTemplate.builder()
                                        .star(0, 11, 15).star(1, 11, 5).star(2, 19, 10).star(3, 17, 22)
                                        .star(4, 6, 25).star(5, 3, 13)
                                        .link(0, 1).link(1, 2).link(2, 3).link(3, 4).link(4, 5).link(5, 0)
                                        .build())
                                .build())
                        .ability(AbilityTemplate.builder(ABILITY_ERODING_SANDS)
                                .requiredLevel(3)
                                .rankModifier(4, "desert_execution")
                                .stat(AbilityStatTemplate.builder("desert_speed")
                                        .stacking(StatStackingType.BEST)
                                        .initialValue(0.15D, 0.25D)
                                        .targetValue(RelicsScalingModels.LOGARITHMIC.get(), 0.50D)
                                        .formatValue(v -> (int) MathUtils.round(v * 100D, 0))
                                        .build())
                                .experienceSources(ExperienceSourcesTemplate.builder()
                                        .source("cursed_strike")
                                        .build())
                                .statistic(AbilityStatisticTemplate.builder()
                                        .metric(AbilityMetricTemplate.builder("bonus_damage")
                                                .formatValue(v -> String.valueOf(MathUtils.round(v, 1)))
                                                .build())
                                        .build())
                                .research(ResearchTemplate.builder()
                                        .star(0, 5, 6).star(1, 17, 6).star(2, 11, 15).star(3, 5, 25).star(4, 17, 25)
                                        .link(0, 1).link(0, 2).link(1, 2).link(2, 3).link(2, 4).link(3, 4)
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
    public void curioTick(SlotContext slotContext, ItemStack stack) {
        super.curioTick(slotContext, stack);
        LivingEntity entity = slotContext.entity();
        if (entity == null || entity.level().isClientSide()) {
            return;
        }
        AbilityData desertWard = getRelicData(entity, stack).getAbilitiesData().getAbilityData(ABILITY_ERODING_SANDS);
        if (desertWard != null && desertWard.isAvailable() && isOnDesertOrSand(entity)) {
            float speedBonus = (float) Math.max(0.0D, desertWard.getStatData("desert_speed").getValue());
            EntityUtils.resetAttribute(entity, Attributes.MOVEMENT_SPEED, speedBonus, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, DESERT_SPEED_ATTR);
        } else {
            EntityUtils.removeAttribute(entity, Attributes.MOVEMENT_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, DESERT_SPEED_ATTR);
        }
    }

    @Override
    public void onUnequip(SlotContext slotContext, ItemStack newStack, ItemStack stack) {
        super.onUnequip(slotContext, newStack, stack);
        if (!ItemStack.isSameItem(stack, newStack) && slotContext.entity() != null && !slotContext.entity().level().isClientSide()) {
            EntityUtils.removeAttribute(slotContext.entity(), Attributes.MOVEMENT_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, DESERT_SPEED_ATTR);
        }
    }

    /**
     * 判断实体当前是否处于沙漠/恶地群系，或正踩在沙子方块表面。
     */
    private static boolean isOnDesertOrSand(LivingEntity entity) {
        if (entity.level().getBlockState(entity.getBlockPosBelowThatAffectsMyMovement()).is(BlockTags.SAND)) {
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

    /**
     * 触发无地形破坏的爆炸效果与伤害结算，支持敌我双重引爆且自动接入二技能的免爆与爆伤加成。
     */
    private static float triggerExplosion(ServerLevel level, LivingEntity owner, Vec3 center, double radius,
                                          float damage, boolean hurtOwner, Set<LivingEntity> alreadyHit,
                                          ItemStack stack) {
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y, center.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS,
                0.85F, 0.9F + level.random.nextFloat() * 0.2F);

        DamageSource explosionSource = level.damageSources().explosion(owner, owner);
        float dealt = 0.0F;

        for (LivingEntity candidate : RLMCompatEffects.findHarmableTargets(owner, center, radius, stack, ABILITY_SAND_VORTEX)) {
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

    @EventBusSubscriber(modid = RelicsLMCompat.MOD_ID)
    public static class Events {
        private static final Map<LivingEntity, Long> LAST_EXPLOSION_TICK = new WeakHashMap<>();

        @SubscribeEvent
        public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
            LivingEntity victim = event.getEntity();
            if (victim.level().isClientSide() || !event.getSource().is(DamageTypeTags.IS_EXPLOSION)) {
                return;
            }

            // 二技能：在沙漠群系或沙地上时免疫爆炸伤害
            if (isOnDesertOrSand(victim)) {
                for (var entry : RelicStacks.of(victim, RLMItems.SANDSTORM_CENSER.get(), ABILITY_ERODING_SANDS)) {
                    float negated = event.getAmount();
                    event.setCanceled(true);
                    if (negated > 0.0F) {
                        entry.addMetric("bonus_damage", negated);
                        entry.addExperience("cursed_strike", Math.min(5.0D, 1.0D + negated * 0.25D));
                    }
                    return;
                }
            }

            // 二技能品阶 4：自身造成的爆炸伤害提升 50%
            if (event.getAmount() <= 0.0F) {
                return;
            }
            if (event.getSource().getEntity() instanceof LivingEntity attacker && attacker != victim) {
                for (var entry : RelicStacks.of(attacker, RLMItems.SANDSTORM_CENSER.get(), ABILITY_ERODING_SANDS)) {
                    if (entry.rank("desert_execution")) {
                        float bonusRatio = (float) RLMConfig.getDouble(RLMConfig.SANDSTORM_RANK4_EXPLOSION_BONUS, RANK4_EXPLOSION_BONUS);
                        float extra = event.getAmount() * bonusRatio;
                        event.setAmount(event.getAmount() + extra);
                        entry.addMetric("bonus_damage", extra);
                        entry.addExperience("cursed_strike", Math.min(5.0D, 0.5D + extra * 0.25D));
                    }
                    break;
                }
            }
        }

        @SubscribeEvent
        public static void onLivingDamagePost(LivingDamageEvent.Post event) {
            LivingEntity target = event.getEntity();
            if (!(target.level() instanceof ServerLevel level) || event.getNewDamage() <= 0.0F) {
                return;
            }
            // 排除爆炸伤害本身，防止触发的爆炸递归再引爆
            if (event.getSource().is(DamageTypeTags.IS_EXPLOSION)) {
                return;
            }
            if (!(event.getSource().getEntity() instanceof LivingEntity attacker) || attacker == target) {
                return;
            }

            for (var entry : RelicStacks.of(attacker, RLMItems.SANDSTORM_CENSER.get(), ABILITY_SAND_VORTEX)) {
                if (!TargetingUtils.canHarm(attacker, target, entry.ability())) {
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

                float dealt = triggerExplosion(level, attacker, targetPos, radius, attackDamage, false, alreadyHit, entry.stack());
                dealt += triggerExplosion(level, attacker, selfPos, radius, attackDamage, true, alreadyHit, entry.stack());

                entry.addMetric("vortices_summoned", 1.0D);
                entry.addExperience("vortex_cast", 2.0D);
                if (dealt > 0.0F) {
                    entry.addMetric("vortex_damage", dealt);
                    entry.addExperience("vortex_damage", Math.min(6.0D, dealt * 0.2D));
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

            for (var entry : RelicStacks.of(killer, RLMItems.SANDSTORM_CENSER.get(), ABILITY_SAND_VORTEX)) {
                if (!entry.rank("quicksand_sink") || !TargetingUtils.canHarm(killer, victim, entry.ability())) {
                    continue;
                }
                double radius = RLMConfig.scaleRadius(entry.stat("radius"));
                double deathRatio = RLMConfig.getDouble(RLMConfig.SANDSTORM_DEATH_EXPLOSION_DAMAGE_RATIO, 1.0D);
                float attackDamage = (float) RLMConfig.scaleDamage(Math.max(1.0D, killer.getAttributeValue(Attributes.ATTACK_DAMAGE)) * deathRatio);
                Vec3 deathPos = victim.position().add(0.0D, victim.getBbHeight() * 0.5D, 0.0D);
                ItemStack stack = entry.stack();

                // 延迟 2 tick 触发死亡爆裂，既避免连锁击杀导致递归栈溢出，又让连环爆炸节奏更清晰
                ServerScheduler.schedule(2, () -> {
                    if (!killer.isAlive() || killer.level() != level) {
                        return;
                    }
                    Set<LivingEntity> alreadyHit = new HashSet<>();
                    alreadyHit.add(victim);
                    float dealt = triggerExplosion(level, killer, deathPos, radius, attackDamage, false, alreadyHit, stack);
                    entry.addMetric("vortices_summoned", 1.0D);
                    if (dealt > 0.0F) {
                        entry.addMetric("vortex_damage", dealt);
                        entry.addExperience("vortex_damage", Math.min(6.0D, dealt * 0.2D));
                    }
                });
                break;
            }
        }
    }
}
