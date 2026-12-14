package com.hp.relicslmcompat.util;

import com.hp.relicslmcompat.item.base.RLMRelicItem;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotResult;

import javax.annotation.Nullable;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * 1.20.1 遗物饰品查询、目标敌我筛选与稳定 UUID 属性修饰符辅助工具。
 * 等价替代 1.21.1 Relics 的 RelicStacks 与 TargetingUtils。
 */
public final class RLMRelicHelper {
    public record EquippedRelic<T extends RLMRelicItem>(T relic, ItemStack stack, String abilityId) {
        public double stat(String statId) {
            return relic.getAbilityValue(stack, abilityId, statId);
        }

        public boolean rank(int requiredRank) {
            return relic.isRankUnlocked(stack, abilityId, requiredRank);
        }

        public void addExperience(LivingEntity entity, double amount) {
            relic.addExperienceSafe(entity, stack, amount);
        }
    }

    private RLMRelicHelper() {
    }

    /**
     * 查找实体当前在 Curios 饰品栏中已佩戴且已解锁指定技能的全部遗物实例。
     */
    public static <T extends RLMRelicItem> List<EquippedRelic<T>> findEquipped(LivingEntity entity, T item, String abilityId) {
        if (entity == null) {
            return Collections.emptyList();
        }
        return CuriosApi.getCuriosInventory(entity).map(handler -> {
            List<SlotResult> results = handler.findCurios(item);
            if (results.isEmpty()) {
                return Collections.<EquippedRelic<T>>emptyList();
            }
            List<EquippedRelic<T>> list = new ArrayList<>(results.size());
            for (SlotResult slotResult : results) {
                ItemStack stack = slotResult.stack();
                if (!stack.isEmpty() && item.canUseAbility(stack, abilityId)) {
                    list.add(new EquippedRelic<>(item, stack, abilityId));
                }
            }
            return list;
        }).orElse(Collections.emptyList());
    }

    /**
     * 检查特定遗物物品栈是否仍佩戴在实体的 Curios 饰品栏中。
     */
    public static boolean isStackStillEquipped(LivingEntity entity, ItemStack stack) {
        if (entity == null || stack.isEmpty()) {
            return false;
        }
        return CuriosApi.getCuriosInventory(entity)
                .map(handler -> handler.isEquipped(s -> s == stack))
                .orElse(false);
    }

    /**
     * 判断施法者是否可以对目标造成负面影响或伤害（过滤自身、死亡目标、盟友、己方驯服物、创造/旁观玩家及禁 PvP 玩家）。
     */
    public static boolean canHarm(@Nullable Entity source, LivingEntity target) {
        return canHarm(source, target, true);
    }

    /**
     * 判断施法者与目标的敌我关系；在死亡事件（LivingDeathEvent）中可传 requireAlive=false 以跳过存活校验。
     */
    public static boolean canHarm(@Nullable Entity source, LivingEntity target, boolean requireAlive) {
        if (target == null || (requireAlive && !target.isAlive()) || target == source) {
            return false;
        }
        if (target instanceof Player targetPlayer && (targetPlayer.isCreative() || targetPlayer.isSpectator())) {
            return false;
        }
        if (source == null) {
            return true;
        }
        if (source.isAlliedTo(target)) {
            return false;
        }
        if (target instanceof TamableAnimal tamable && tamable.getOwner() == source) {
            return false;
        }
        if (source instanceof Player casterPlayer && target instanceof Player targetPlayer && !casterPlayer.canHarmPlayer(targetPlayer)) {
            return false;
        }
        return true;
    }

    /**
     * 按唯一键生成稳定 UUID，供 1.20.1 AttributeModifier 标识使用。
     */
    public static UUID uuidFor(String key) {
        return UUID.nameUUIDFromBytes(("relics_lm_compat:" + key).getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 幂等设置或更新临时属性修饰符（数值与运算未变时不重复写脏）。
     */
    public static void setTransientModifier(LivingEntity entity, Attribute attribute, UUID uuid, String name,
                                            double amount, AttributeModifier.Operation operation) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        AttributeModifier existing = instance.getModifier(uuid);
        if (existing != null && Double.compare(existing.getAmount(), amount) == 0 && existing.getOperation() == operation) {
            return;
        }
        if (existing != null) {
            instance.removeModifier(uuid);
        }
        instance.addTransientModifier(new AttributeModifier(uuid, name, amount, operation));
    }

    /**
     * 幂等设置或更新持久化属性修饰符（用于需要跨存档保留的敌方生命上限削减等场景）。
     */
    public static void setPermanentModifier(LivingEntity entity, Attribute attribute, UUID uuid, String name,
                                            double amount, AttributeModifier.Operation operation) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        AttributeModifier existing = instance.getModifier(uuid);
        if (existing != null && Double.compare(existing.getAmount(), amount) == 0 && existing.getOperation() == operation) {
            return;
        }
        if (existing != null) {
            instance.removeModifier(uuid);
        }
        instance.addPermanentModifier(new AttributeModifier(uuid, name, amount, operation));
    }

    /**
     * 安全移除指定 UUID 的属性修饰符。
     */
    public static void removeModifier(LivingEntity entity, Attribute attribute, UUID uuid) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance != null && instance.getModifier(uuid) != null) {
            instance.removeModifier(uuid);
        }
    }
}
