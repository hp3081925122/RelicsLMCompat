package com.hp.relicslmcompat.init;

import com.hp.relicslmcompat.RelicsLMCompat;
import com.hp.relicslmcompat.loot.BossRelicLootModifier;
import com.mojang.serialization.Codec;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * 全局战利品修改器编解码器注册表。
 */
public final class RLMLootCodecs {
    public static final DeferredRegister<Codec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, RelicsLMCompat.MOD_ID);

    public static final RegistryObject<Codec<BossRelicLootModifier>> BOSS_RELIC_DROP =
            LOOT_MODIFIERS.register("boss_relic_drop", () -> BossRelicLootModifier.CODEC);

    private RLMLootCodecs() {
    }

    public static void register(IEventBus bus) {
        LOOT_MODIFIERS.register(bus);
    }
}
