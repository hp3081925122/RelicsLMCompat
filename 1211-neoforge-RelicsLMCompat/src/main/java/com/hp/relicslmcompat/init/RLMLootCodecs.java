package com.hp.relicslmcompat.init;

import com.hp.relicslmcompat.RelicsLMCompat;
import com.hp.relicslmcompat.loot.BossRelicLootModifier;
import com.mojang.serialization.MapCodec;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * 全局战利品修改器编解码器注册表。
 */
public final class RLMLootCodecs {
    public static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, RelicsLMCompat.MOD_ID);

    public static final DeferredHolder<MapCodec<? extends IGlobalLootModifier>, MapCodec<BossRelicLootModifier>> BOSS_RELIC_DROP =
            LOOT_MODIFIERS.register("boss_relic_drop", () -> BossRelicLootModifier.CODEC);

    private RLMLootCodecs() {
    }

    public static void register(IEventBus bus) {
        LOOT_MODIFIERS.register(bus);
    }
}
