package com.hp.relicslmcompat.item.relics;

import com.hp.relicslmcompat.util.RLMRelicHelper;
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

import java.util.HashSet;
import java.util.Set;

/**
 * 同轮幻影匕首辅助实现（与 1.21.1 保持完整结构对齐）。
 */
final class SoulBladeVolley {
    private static final int TURN_TICK = 10;
    private static final int[] THREE_BLADES = {-24, 0, 24};
    private static final int[] SIX_BLADES = {-54, -24, -3, 3, 24, 54};
    private final Set<Integer> outboundHits = new HashSet<>();
    private final Set<Integer> returnHits = new HashSet<>();
    private final Player caster;
    private final RLMRelicHelper.EquippedRelic<OathbreakerEmblemItem> blades;
    private final boolean crimson;
    private final float damage;
    private int rewardedHits;

    private SoulBladeVolley(Player caster, RLMRelicHelper.EquippedRelic<OathbreakerEmblemItem> blades, boolean crimson) {
        this.caster = caster;
        this.blades = blades;
        this.crimson = crimson;
        this.damage = (float) blades.stat("sweep_ratio");
    }

    static void launch(ServerLevel level, Player caster, RLMRelicHelper.EquippedRelic<OathbreakerEmblemItem> blades, Vec3 direction, boolean crimson) {
        SoulBladeVolley volley = new SoulBladeVolley(caster, blades, crimson);
        int[] angles = blades.rank(4) ? SIX_BLADES : THREE_BLADES;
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
            return !isRemoved() && entity instanceof LivingEntity target
                    && !hits().contains(target.getId()) && super.canHitEntity(target)
                    && RLMRelicHelper.canHarm(caster, target);
        }

        @Override
        protected void onHitEntity(EntityHitResult result) {
            if (!(result.getEntity() instanceof LivingEntity target) || !canHitEntity(target)
                    || !caster.hasLineOfSight(target)
                    || !blades.relic().canUseAbility(blades.stack(), blades.abilityId())
                    || !RLMRelicHelper.isStackStillEquipped(caster, blades.stack())) {
                return;
            }
            Set<Integer> leg = hits();
            if (!leg.add(target.getId()) || !target.hurt(caster.damageSources().indirectMagic(this, caster), damage)) {
                return;
            }
            if (++rewardedHits <= 3) {
                blades.addExperience(caster, 2.0D);
            }
        }
    }
}
