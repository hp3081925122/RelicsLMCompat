package com.hp.relicslmcompat.item.base;

import com.hp.relicslmcompat.RLMConfig;
import com.hp.relicslmcompat.RelicsLMCompat;
import com.hp.relicslmcompat.init.RLMDataComponents;
import it.hurts.sskirillss.relics.api.relics.abilities.activation.AbilityActivationComponent;
import it.hurts.sskirillss.relics.api.relics.data.AbilityData;
import it.hurts.sskirillss.relics.items.relics.base.WearableRelicItem;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import top.theillusivec4.curios.api.SlotContext;

/**
 * 本模组所有 Boss 专属遗物的基类。
 * 统一配置目录归属、主动技能冷却倒计时递减与常用数据组件读写方法。
 */
public abstract class RLMRelicItem extends WearableRelicItem {
    @Override
    public String getConfigRoute() {
        return RelicsLMCompat.MOD_ID;
    }

    @Override
    public void curioTick(SlotContext slotContext, ItemStack stack) {
        super.curioTick(slotContext, stack);
        LivingEntity entity = slotContext.entity();
        if (entity != null && !entity.level().isClientSide()) {
            tickAbilityCooldowns(entity, stack);
        }
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
        super.inventoryTick(stack, level, entity, slotId, isSelected);
        // Curios 每刻会先以 slotId = -1 调用 inventoryTick 再调用 curioTick，此处仅对真正处于背包槽位（slotId >= 0）的物品递减冷却，避免双倍扣减
        if (!level.isClientSide() && slotId >= 0 && entity instanceof LivingEntity living) {
            tickAbilityCooldowns(living, stack);
        }
    }

    /**
     * 每刻递减所有已进入冷却的主动技能冷却值，归零时重置冷却上限以保持 Relics 轮盘进度条准确。
     */
    protected void tickAbilityCooldowns(LivingEntity entity, ItemStack stack) {
        var abilitiesData = this.getRelicData(entity, stack).getAbilitiesData();
        for (String abilityId : abilitiesData.getTemplate().getAbilities().keySet()) {
            AbilityData abilityData = abilitiesData.getAbilityData(abilityId);
            if (abilityData == null) {
                continue;
            }
            int cd = abilityData.getActivationCooldown();
            if (cd > 1) {
                abilityData.addActivationCooldown(-1);
            } else if (cd == 1) {
                AbilityActivationComponent comp = abilityData.getActivationComponent();
                abilityData.setActivationComponent(comp.toBuilder().cooldown(0).cooldownCap(0).build());
            }
        }
    }

    /**
     * 为主动技能设置以秒为单位的冷却时间，并应用全局冷却倍率。
     */
    protected void setAbilityCooldownSeconds(AbilityData abilityData, double seconds) {
        int ticks = Math.max(1, (int) Math.round(RLMConfig.scaleCooldownSeconds(seconds) * 20.0D));
        AbilityActivationComponent comp = abilityData.getActivationComponent();
        abilityData.setActivationComponent(comp.toBuilder().cooldown(ticks).cooldownCap(ticks).build());
    }

    /**
     * 按比例缩短主动技能剩余冷却时间。
     */
    protected void reduceAbilityCooldownFraction(AbilityData abilityData, double keepFraction) {
        int cd = abilityData.getActivationCooldown();
        if (cd <= 0) {
            return;
        }
        int next = Math.max(0, (int) Math.round(cd * keepFraction));
        AbilityActivationComponent comp = abilityData.getActivationComponent();
        abilityData.setActivationComponent(comp.toBuilder()
                .cooldown(next)
                .cooldownCap(next == 0 ? 0 : Math.max(comp.getCooldownCap(), next))
                .build());
    }

    protected int getCharges(ItemStack stack) {
        return stack.getOrDefault(RLMDataComponents.CHARGES.get(), 0);
    }

    protected void setCharges(ItemStack stack, int value) {
        stack.set(RLMDataComponents.CHARGES.get(), Math.max(0, value));
    }

    protected int getTimer(ItemStack stack) {
        return stack.getOrDefault(RLMDataComponents.TIMER.get(), 0);
    }

    protected void setTimer(ItemStack stack, int value) {
        stack.set(RLMDataComponents.TIMER.get(), Math.max(0, value));
    }

    protected int getSecondaryTimer(ItemStack stack) {
        return stack.getOrDefault(RLMDataComponents.SECONDARY_TIMER.get(), 0);
    }

    protected void setSecondaryTimer(ItemStack stack, int value) {
        stack.set(RLMDataComponents.SECONDARY_TIMER.get(), Math.max(0, value));
    }

    protected boolean getFlag(ItemStack stack) {
        return stack.getOrDefault(RLMDataComponents.FLAG.get(), false);
    }

    protected void setFlag(ItemStack stack, boolean value) {
        stack.set(RLMDataComponents.FLAG.get(), value);
    }
}
