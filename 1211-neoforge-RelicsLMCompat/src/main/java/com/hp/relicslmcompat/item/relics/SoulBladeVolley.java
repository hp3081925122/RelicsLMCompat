package com.hp.relicslmcompat.item.relics;

import it.hurts.sskirillss.relics.utils.RelicStacks;
import it.hurts.sskirillss.relics.utils.TargetingUtils;
import net.miauczel.legendary_monsters.entity.AnimatedMonster.Projectile.ThrownPhantomDaggerEntity;
import net.miauczel.legendary_monsters.entity.ModEntities;
import net.miauczel.legendary_monsters.sound.ModSounds;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.HashSet;
import java.util.Set;

/**
 * 同轮匕首共享两段命中记录，避免近身时多把刃同时命中同一目标。
 * 只在服务端派生原模组的匕首，客户端仍使用原实体类型及其模型和拖尾。
 */
final class SoulBladeVolley {
    private static final int TURN_TICK = 10;
    // 六刃的内侧两把夹住准星，避免升阶后正前方反而出现缺口。
    private static final int[] THREE_BLADES = {-24, 0, 24};
    private static final int[] SIX_BLADES = {-54, -24, -3, 3, 24, 54};
    private final Set<Integer> outboundHits = new HashSet<>();
    private final Set<Integer> returnHits = new HashSet<>();
    private final Player caster;
    private final RelicStacks.Entry blades;
    private final boolean crimson;
    private final float damage;
    private int rewardedHits;

    private SoulBladeVolley(Player caster, RelicStacks.Entry blades, boolean crimson) {
        this.caster = caster;
        this.blades = blades;
        this.crimson = crimson;
        this.damage = (float) blades.stackedStat("dagger_damage");
    }

    static void launch(ServerLevel level, Player caster, RelicStacks.Entry blades, Vec3 direction, boolean crimson) {
        SoulBladeVolley volley = new SoulBladeVolley(caster, blades, crimson);
        int[] angles = blades.rank("twin_daggers") ? SIX_BLADES : THREE_BLADES;
        level.playSound(null, caster.blockPosition(), ModSounds.DAGGER_THROW.get(), SoundSource.PLAYERS, 0.7F, 1.2F);
        for (int angle : angles) {
            level.addFreshEntity(volley.new Blade(level, direction.yRot((float) Math.toRadians(angle))));
        }
    }

    private final class Blade extends ThrownPhantomDaggerEntity {
        Blade(ServerLevel level, Vec3 direction) {
            super(ModEntities.THROWN_PHANTOM_DAGGER.get(), level);
            setOwner(caster);
            setReturnEntity(caster);
            setReturnTick(TURN_TICK);
            setRed(crimson);
            setPos(caster.getX(), caster.getY(0.6), caster.getZ());
            shoot(direction.x, direction.y, direction.z, 0.9F, 0);
        }

        @Override
        public boolean shouldBeSaved() {
            // 失去同轮记录的原生实体无法继续执行遗物的目标筛选。
            return false;
        }

        @Override
        public void tick() {
            if (tickCount >= 40 || !caster.isAlive() || caster.isSpectator() || caster.level() != level() || getOwner() != caster) {
                discard();
                return;
            }
            if (tickCount >= TURN_TICK) {
                Vec3 toCaster = caster.position().add(0, caster.getBbHeight() * 0.6, 0).subtract(position());
                if (toCaster.length() <= 1.1) {
                    discard();
                    return;
                }
                // 确保回程曲线跟随玩家移动，命中判定仍由原生匕首的飞行检测执行。
                setDeltaMovement(toCaster.normalize().scale(1.05));
                hasImpulse = true;
            }
            super.tick();
        }

        @Override
        protected void onHitBlock(BlockHitResult result) {
            discard();
        }

        private Set<Integer> hits() {
            return tickCount > TURN_TICK ? returnHits : outboundHits;
        }

        @Override
        protected boolean canHitEntity(Entity entity) {
            return !isRemoved() && entity instanceof LivingEntity target && target != caster
                    && !hits().contains(target.getId()) && super.canHitEntity(target)
                    && !caster.isAlliedTo(target) && (!(target instanceof Player other) || caster.canHarmPlayer(other))
                    && TargetingUtils.canHarm(caster, target, blades.ability());
        }

        @Override
        protected void onHitEntity(EntityHitResult result) {
            if (!(result.getEntity() instanceof LivingEntity target) || !canHitEntity(target)
                    || !caster.hasLineOfSight(target) || !blades.ability().canPlayerUse(caster)
                    || !CuriosApi.getCuriosInventory(caster).map(handler -> handler.isEquipped(s -> s == blades.stack())).orElse(false)) {
                return;
            }
            Set<Integer> leg = hits();
            if (!leg.add(target.getId()) || !target.hurt(caster.damageSources().indirectMagic(this, caster), damage)) {
                return;
            }
            blades.addMetric("daggers_struck", 1);
            if (++rewardedHits <= 3) {
                blades.addExperience("phantom_hit", 2);
            }
        }
    }
}
