package com.hp.relicslmcompat.util;

import it.hurts.sskirillss.relics.utils.TargetingUtils;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 传奇怪物原生药水效果安全查找与公共战斗辅助工具。
 * 复用传奇怪物的状态效果，并提供目标筛选和粒子绘制。
 */
public final class RLMCompatEffects {
    public static final String LM_MOD_ID = "legendary_monsters";

    public static final String BLEEDING = "bleeding";
    public static final String BROKEN_ARMOR = "broken_armor";
    public static final String CHORUS_INFECTION = "chorus_infection";
    public static final String CURSE_OF_DESERT = "curse_of_desert";
    public static final String FEAR = "fear";
    public static final String FREEZE = "freeze";
    public static final String GRAVITY_PULL = "gravity_pull";
    public static final String SOUL_FRACTURE = "soul_fracture";
    public static final String STUN = "stun";
    public static final String UNBREAKABLE = "unbreakable";

    private RLMCompatEffects() {
    }

    /**
     * 安全按注册名查找 legendary_monsters 的药水效果 Holder。
     */
    public static Optional<Holder.Reference<MobEffect>> getEffect(String name) {
        return BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.fromNamespaceAndPath(LM_MOD_ID, name));
    }

    /**
     * 为目标安全施加传奇怪物原生药水效果。
     */
    public static boolean applyEffect(LivingEntity target, String name, int durationTicks, int amplifier, @Nullable Entity source) {
        if (durationTicks <= 0) {
            return false;
        }
        Optional<Holder.Reference<MobEffect>> holder = getEffect(name);
        if (holder.isEmpty()) {
            return false;
        }
        return target.addEffect(new MobEffectInstance(holder.get(), durationTicks, Math.max(0, amplifier), false, true, true), source);
    }

    /**
     * 按 Relics 目标选择器过滤后施加负面效果。
     */
    public static boolean applyHarmfulEffect(LivingEntity target, String name, int durationTicks, int amplifier,
                                             @Nullable Entity source, ItemStack stack, String abilityId) {
        if (durationTicks <= 0 || !TargetingUtils.canHarm(source, target, stack, abilityId)) {
            return false;
        }
        return applyEffect(target, name, durationTicks, amplifier, source);
    }

    /**
     * 检查实体是否拥有指定传奇怪物药水效果。
     */
    public static boolean hasEffect(LivingEntity entity, String name) {
        return getEffect(name).map(entity::hasEffect).orElse(false);
    }

    /**
     * 获取实体当前指定药水效果的等级（未生效返回 -1）。
     */
    public static int getEffectAmplifier(LivingEntity entity, String name) {
        Optional<Holder.Reference<MobEffect>> holder = getEffect(name);
        if (holder.isEmpty()) {
            return -1;
        }
        MobEffectInstance inst = entity.getEffect(holder.get());
        return inst == null ? -1 : inst.getAmplifier();
    }

    /**
     * 查找指定实体周围半径内可被技能伤害的所有存活生物。
     */
    public static List<LivingEntity> findHarmableTargets(LivingEntity caster, Vec3 center, double radius, ItemStack stack, String abilityId) {
        AABB box = new AABB(center, center).inflate(radius);
        double radiusSqr = radius * radius;
        List<LivingEntity> result = new ArrayList<>();
        for (LivingEntity candidate : caster.level().getEntitiesOfClass(LivingEntity.class, box)) {
            if (candidate == caster || !candidate.isAlive()) {
                continue;
            }
            if (candidate.position().distanceToSqr(center) > radiusSqr) {
                continue;
            }
            if (TargetingUtils.canHarm(caster, candidate, stack, abilityId)) {
                result.add(candidate);
            }
        }
        return result;
    }

    /**
     * 在服务端生成水平环形粒子效果。
     */
    public static void spawnRingParticles(ServerLevel level, Vec3 center, double radius, int count, ParticleOptions particle) {
        for (int i = 0; i < count; i++) {
            double angle = (Math.PI * 2.0D * i) / count;
            double x = center.x + Math.cos(angle) * radius;
            double z = center.z + Math.sin(angle) * radius;
            level.sendParticles(particle, x, center.y, z, 1, 0.05D, 0.08D, 0.05D, 0.02D);
        }
    }

    /**
     * 在服务端沿两点连线生成光束/轨迹粒子。
     */
    public static void spawnBeamParticles(ServerLevel level, Vec3 from, Vec3 to, int steps, ParticleOptions particle) {
        for (int i = 0; i <= steps; i++) {
            double t = steps == 0 ? 0.0D : (double) i / steps;
            double x = from.x + (to.x - from.x) * t;
            double y = from.y + (to.y - from.y) * t;
            double z = from.z + (to.z - from.z) * t;
            level.sendParticles(particle, x, y, z, 1, 0.04D, 0.04D, 0.04D, 0.01D);
        }
    }
}
