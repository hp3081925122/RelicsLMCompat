package com.hp.relicslmcompat.item.relics;

import com.hp.relicslmcompat.RLMConfig;
import com.hp.relicslmcompat.util.RLMCompatEffects;
import it.hurts.sskirillss.relics.utils.RelicStacks;
import it.hurts.sskirillss.relics.utils.ServerScheduler;
import it.hurts.sskirillss.relics.utils.TargetingUtils;
import net.miauczel.legendary_monsters.Particle.ModParticles;
import net.miauczel.legendary_monsters.Particle.custom.Circle.EnumRingBehavior;
import net.miauczel.legendary_monsters.Particle.custom.Circle.RingData;
import net.miauczel.legendary_monsters.damagetype.ModDamageTypes;
import net.miauczel.legendary_monsters.entity.AnimatedMonster.AnimatedEntity.FallingSoulBladeEntity;
import net.miauczel.legendary_monsters.entity.AnimatedMonster.AnimatedEntity.IAnimatedEntity;
import net.miauczel.legendary_monsters.entity.AnimatedMonster.AnimatedEntity.SoulBladeEntity;
import net.miauczel.legendary_monsters.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.HashSet;
import java.util.Set;

/** 圣骑二阶段的赤色剑阵，地刺与落剑各自对同一目标至多命中一次。 */
final class SoulBladeArray {
    // 圣骑每次转过六十度，原有十二轮中后六轮与前六轮重合。
    private static final int RAYS = 6;
    private static final int STEPS = 8;
    private static final int FALL_DELAY = 67 - 4;
    private final Set<Integer> risingHits = new HashSet<>();
    private final Set<Integer> fallingHits = new HashSet<>();
    private final Player caster;
    private final RelicStacks.Entry skill;
    private final boolean stun;
    private final float damage;

    private SoulBladeArray(Player caster, RelicStacks.Entry skill) {
        this.caster = caster;
        this.skill = skill;
        this.stun = skill.rank("perfect_riposte");
        this.damage = (float) RLMConfig.scaleDamage(caster.getAttributeValue(Attributes.ATTACK_DAMAGE) * skill.stackedStat("reflect_ratio"));
    }

    static boolean cast(ServerLevel level, Player caster, LivingEntity target, RelicStacks.Entry skill) {
        SoulBladeArray array = new SoulBladeArray(caster, skill);
        Vec3 delta = target.position().subtract(caster.position());
        // 保留横扫朝向，让第二排剑刃正对主目标。
        double heading = Math.atan2(delta.z, delta.x) + Math.atan2(2, 2.5);
        if (!array.spawnWave(level, heading, false)) {
            return false;
        }
        // 调度器在下一刻开始倒数，计数为零时执行。落剑以佩戴者的新位置为中心。
        ServerScheduler.schedule(FALL_DELAY - 1, () -> {
            if (caster.level() == level && caster.isAlive() && !caster.isSpectator() && array.equipped()) {
                array.spawnWave(level, heading, true);
            }
        });
        return true;
    }

    private boolean equipped() {
        return skill.ability().canPlayerUse(caster)
                && CuriosApi.getCuriosInventory(caster).map(handler -> handler.isEquipped(s -> s == skill.stack())).orElse(false);
    }

    private boolean spawnWave(ServerLevel level, double heading, boolean falling) {
        Vec3 origin = caster.position();
        RingData warning = new RingData(0, (float) (Math.PI / 2), 35, 1, 0, 0, 0.8F, 15, false, EnumRingBehavior.SHRINK);
        boolean placed = false;
        for (int ray = 0; ray < RAYS; ray++) {
            double angle = heading + ray * 2 * Math.PI / RAYS;
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            for (int step = 0; step < STEPS; step++) {
                double forward = 1.25 * (step + 1);
                double lateral = step % 2 == 0 ? 2.0 : -2.0;
                double x = origin.x + forward * cos - lateral * sin;
                double z = origin.z + forward * sin + lateral * cos;
                BlockPos pos = BlockPos.containing(x, origin.y + 2, z);
                if (!level.isLoaded(pos)) {
                    continue;
                }
                for (int down = 0; down <= 3; down++, pos = pos.below()) {
                    BlockPos below = pos.below();
                    if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) {
                        continue;
                    }
                    var shape = level.getBlockState(pos).getCollisionShape(level, pos);
                    double y = pos.getY() + (shape.isEmpty() ? 0 : shape.max(Direction.Axis.Y));
                    if (y > origin.y + 2) {
                        break;
                    }
                    int delay = 3 + step + 1;
                    IAnimatedEntity blade = falling
                            ? new FallingBlade(level, x, y, z, (float) angle, delay)
                            : new RisingBlade(level, x, y, z, (float) angle, delay);
                    if (level.addFreshEntity(blade)) {
                        level.sendParticles(ModParticles.GROUNDSOUL_RED.get(), x, y + 2, z, 1, 0, 0, 0, 0);
                        level.sendParticles(warning, x, y + 0.25, z, 1, 0, 0, 0, 0);
                        placed = true;
                    }
                    break;
                }
            }
        }
        if (placed) {
            level.playSound(null, caster.blockPosition(), ModSounds.POSSESSED_PALADIN_SWING.get(), SoundSource.PLAYERS, 0.85F, 1.15F);
        }
        return placed;
    }

    private final class RisingBlade extends SoulBladeEntity {
        private final int delay;

        RisingBlade(ServerLevel level, double x, double y, double z, float angle, int delay) {
            super(level, x, y, z, angle, delay, SoulBladeArray.this.caster, SoulBladeArray.this.damage, true);
            this.delay = delay;
        }

        @Override
        public boolean shouldBeSaved() {
            return false;
        }

        @Override
        public void tick() {
            tickBlade(this, delay, risingHits);
        }
    }

    private final class FallingBlade extends FallingSoulBladeEntity {
        private final int delay;

        FallingBlade(ServerLevel level, double x, double y, double z, float angle, int delay) {
            super(level, x, y, z, angle, delay, SoulBladeArray.this.caster, SoulBladeArray.this.damage, true);
            this.delay = delay;
        }

        @Override
        public boolean shouldBeSaved() {
            return false;
        }

        @Override
        public void tick() {
            tickBlade(this, delay, fallingHits);
        }
    }

    // 两种原实体的伤害方法都会治疗施法者，服务端只同步出剑动画并自行结算。
    private void tickBlade(IAnimatedEntity blade, int delay, Set<Integer> struck) {
        blade.baseTick();
        int age = blade.tickCount - delay;
        if (!caster.isAlive() || caster.isSpectator() || caster.level() != blade.level() || age >= 34) {
            blade.discard();
        } else if (age == 0) {
            blade.level().broadcastEntityEvent(blade, (byte) 4);
        } else if (age == 10) {
            blade.setAnimationState(1);
        } else if (age == 13) {
            strike(blade, struck);
        }
    }

    private void strike(IAnimatedEntity blade, Set<Integer> struck) {
        var targets = blade.level().getEntitiesOfClass(LivingEntity.class, blade.getBoundingBox());
        if (targets.isEmpty() || !equipped()) {
            return;
        }
        for (LivingEntity target : targets) {
            if (target == caster || !target.isAlive() || struck.contains(target.getId()) || caster.isAlliedTo(target)
                    || (target instanceof Player other && !caster.canHarmPlayer(other))
                    || !caster.hasLineOfSight(target) || !TargetingUtils.canHarm(caster, target, skill.ability())) {
                continue;
            }
            float before = target.getHealth();
            if (target.hurt(ModDamageTypes.causeGhostlyDamage(caster, caster), damage)) {
                struck.add(target.getId());
                skill.addMetric("damage_reflected", Math.max(0, before - target.getHealth()));
                int soulFractureTicks = RLMConfig.scaleDurationTicks(RLMConfig.getInt(RLMConfig.OATHBREAKER_BLADE_ARRAY_SOUL_FRACTURE_TICKS, 100));
                if (soulFractureTicks > 0) {
                    RLMCompatEffects.applyEffect(target, RLMCompatEffects.SOUL_FRACTURE, soulFractureTicks, 0, caster);
                }
                if (stun) {
                    int stunTicks = RLMConfig.scaleDurationTicks(RLMConfig.getInt(RLMConfig.OATHBREAKER_BLADE_ARRAY_STUN_TICKS, 20));
                    if (stunTicks > 0) {
                        RLMCompatEffects.applyEffect(target, RLMCompatEffects.STUN, stunTicks, 0, caster);
                    }
                }
            }
        }
    }
}
