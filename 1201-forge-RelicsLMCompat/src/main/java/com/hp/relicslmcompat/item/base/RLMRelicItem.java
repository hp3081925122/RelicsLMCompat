package com.hp.relicslmcompat.item.base;

import com.hp.relicslmcompat.RLMConfig;
import it.hurts.sskirillss.relics.items.relics.base.RelicItem;
import it.hurts.sskirillss.relics.utils.NBTUtils;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import top.theillusivec4.curios.api.SlotContext;

/**
 * 本模组所有 Boss 专属遗物的 1.20.1 基类。
 * 统一主动技能冷却倒计时递减、品阶点数门槛映射（每 2 点技能等级对应 1 品阶）与 NBT 状态读写。
 */
public abstract class RLMRelicItem extends RelicItem {
    protected static final String NBT_CHARGES = "rlm_charges";
    protected static final String NBT_TIMER = "rlm_timer";
    protected static final String NBT_SECONDARY_TIMER = "rlm_secondary_timer";
    protected static final String NBT_FLAG = "rlm_flag";

    @Override
    public void curioTick(SlotContext slotContext, ItemStack stack) {
        super.curioTick(slotContext, stack);
        LivingEntity entity = slotContext.entity();
        if (entity != null && !entity.level().isClientSide()) {
            tickAbilityCooldowns(stack);
        }
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
        super.inventoryTick(stack, level, entity, slotId, isSelected);
        // 仅在背包真实槽位（slotId >= 0）递减冷却，避免与 curioTick 双倍扣减
        if (!level.isClientSide() && slotId >= 0) {
            tickAbilityCooldowns(stack);
        }
    }

    /**
     * 每刻递减所有已进入冷却的主动技能冷却值，归零时重置冷却上限以保持 Relics 轮盘进度条准确。
     */
    protected void tickAbilityCooldowns(ItemStack stack) {
        var abilities = getAbilitiesData().getAbilities();
        for (String abilityId : abilities.keySet()) {
            int cd = getAbilityCooldown(stack, abilityId);
            if (cd > 1) {
                addAbilityCooldown(stack, abilityId, -1);
            } else if (cd == 1) {
                setAbilityCooldown(stack, abilityId, 0);
                setAbilityCooldownCap(stack, abilityId, 0);
            }
        }
    }

    /**
     * 为主动技能设置以秒为单位的冷却时间，并应用全局冷却倍率。
     */
    protected void setAbilityCooldownSeconds(ItemStack stack, String abilityId, double seconds) {
        int ticks = Math.max(1, (int) Math.round(RLMConfig.scaleCooldownSeconds(seconds) * 20.0D));
        setAbilityCooldown(stack, abilityId, ticks);
        setAbilityCooldownCap(stack, abilityId, ticks);
    }

    /**
     * 按比例缩短主动技能剩余冷却时间（keepFraction <= 0 时直接清空冷却）。
     */
    protected void reduceAbilityCooldownFraction(ItemStack stack, String abilityId, double keepFraction) {
        int cd = getAbilityCooldown(stack, abilityId);
        if (cd <= 0) {
            return;
        }
        int next = keepFraction <= 0.0D ? 0 : Math.max(0, (int) Math.round(cd * keepFraction));
        setAbilityCooldown(stack, abilityId, next);
        setAbilityCooldownCap(stack, abilityId, next == 0 ? 0 : Math.max(getAbilityCooldownCap(stack, abilityId), next));
    }

    /**
     * 1.20.1 等价品阶判定：技能满级 10 点，每 2 点对应 1 品阶（品阶 2=4 级，品阶 3=6 级，品阶 4=8 级，品阶 5=10 级）。
     */
    public boolean isRankUnlocked(ItemStack stack, String abilityId, int requiredRank) {
        return canUseAbility(stack, abilityId) && getAbilityPoints(stack, abilityId) >= requiredRank * 2;
    }

    /**
     * 安全为遗物增加经验值（四舍五入且至少 1 点）。
     */
    public void addExperienceSafe(LivingEntity entity, ItemStack stack, double amount) {
        if (amount <= 0.0D) {
            return;
        }
        int exp = Math.max(1, (int) Math.round(amount));
        addExperience(entity, stack, exp);
    }

    protected int getCharges(ItemStack stack) {
        return NBTUtils.getInt(stack, NBT_CHARGES, 0);
    }

    protected void setCharges(ItemStack stack, int value) {
        NBTUtils.setInt(stack, NBT_CHARGES, Math.max(0, value));
    }

    protected int getTimer(ItemStack stack) {
        return NBTUtils.getInt(stack, NBT_TIMER, 0);
    }

    protected void setTimer(ItemStack stack, int value) {
        NBTUtils.setInt(stack, NBT_TIMER, Math.max(0, value));
    }

    protected int getSecondaryTimer(ItemStack stack) {
        return NBTUtils.getInt(stack, NBT_SECONDARY_TIMER, 0);
    }

    protected void setSecondaryTimer(ItemStack stack, int value) {
        NBTUtils.setInt(stack, NBT_SECONDARY_TIMER, Math.max(0, value));
    }

    protected boolean getFlag(ItemStack stack) {
        return NBTUtils.getBoolean(stack, NBT_FLAG, false);
    }

    protected void setFlag(ItemStack stack, boolean value) {
        NBTUtils.setBoolean(stack, NBT_FLAG, value);
    }
}
