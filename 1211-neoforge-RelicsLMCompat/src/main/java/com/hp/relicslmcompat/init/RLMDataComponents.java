package com.hp.relicslmcompat.init;

import com.hp.relicslmcompat.RelicsLMCompat;
import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

/**
 * 遗物运行时状态数据组件注册表。
 * 统一托管各遗物的充能层数、计时器、冷却、标记与折跃锚点数据。
 */
public final class RLMDataComponents {
    public static final DeferredRegister<DataComponentType<?>> COMPONENTS =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, RelicsLMCompat.MOD_ID);

    /**
     * 整数充能/层数（静电荷、冰棱数、骨甲层数、炽热胃能等）。
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> CHARGES =
            COMPONENTS.register("charges", () -> DataComponentType.<Integer>builder()
                    .persistent(Codec.INT)
                    .networkSynchronized(ByteBufCodecs.VAR_INT)
                    .build());

    /**
     * 主计时器（扎根静止计时、疾跑蓄势、滞空计数、潜行计时等）。
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> TIMER =
            COMPONENTS.register("timer", () -> DataComponentType.<Integer>builder()
                    .persistent(Codec.INT)
                    .networkSynchronized(ByteBufCodecs.VAR_INT)
                    .build());

    /**
     * 副计时器或被动内置冷却（免死冷却、不破矩阵冷却、雷云反斥冷却、回溯窗口等）。
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> SECONDARY_TIMER =
            COMPONENTS.register("secondary_timer", () -> DataComponentType.<Integer>builder()
                    .persistent(Codec.INT)
                    .networkSynchronized(ByteBufCodecs.VAR_INT)
                    .build());

    /**
     * 通用状态开关标记（滞空滑翔中、下砸中、扎根中、狂奔势能中、缩壳中、背刺增伤待触发等）。
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> FLAG =
            COMPONENTS.register("flag", () -> DataComponentType.<Boolean>builder()
                    .persistent(Codec.BOOL)
                    .networkSynchronized(ByteBufCodecs.BOOL)
                    .build());

    /**
     * 记录的目标实体 UUID（用于紫颂折跃戒追猎最近攻击目标）。
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> TARGET_UUID =
            COMPONENTS.register("target_uuid", () -> DataComponentType.<String>builder()
                    .persistent(Codec.STRING)
                    .networkSynchronized(ByteBufCodecs.STRING_UTF8)
                    .build());

    /**
     * 记录的三维坐标 [x, y, z]（用于紫颂折跃戒 Rank 2 残影回溯闪回原位）。
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<List<Double>>> RETURN_POS =
            COMPONENTS.register("return_pos", () -> DataComponentType.<List<Double>>builder()
                    .persistent(Codec.DOUBLE.listOf())
                    .networkSynchronized(ByteBufCodecs.DOUBLE.apply(ByteBufCodecs.list()))
                    .build());

    private RLMDataComponents() {
    }

    public static void register(IEventBus bus) {
        COMPONENTS.register(bus);
    }
}
