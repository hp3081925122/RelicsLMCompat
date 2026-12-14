package com.hp.relicslmcompat.init;

import com.hp.relicslmcompat.RelicsLMCompat;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 模组独立创造模式标签页注册。
 */
public final class RLMCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, RelicsLMCompat.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN_TAB = TABS.register("main", () ->
            CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + RelicsLMCompat.MOD_ID + ".main"))
                    .icon(() -> new ItemStack(RLMItems.OBLITERATION_SINGULARITY.get()))
                    .displayItems((params, output) -> {
                        output.accept(RLMItems.CUMULUS_CORE.get());
                        output.accept(RLMItems.PERMAFROST_HEART.get());
                        output.accept(RLMItems.ABYSSAL_ANCHOR_PENDANT.get());
                        output.accept(RLMItems.OVERGROWN_CROWN.get());
                        output.accept(RLMItems.SANDSTORM_CENSER.get());
                        output.accept(RLMItems.PRIMAL_BONE_BRACER.get());
                        output.accept(RLMItems.MAGMA_MAW_CHARM.get());
                        output.accept(RLMItems.WITHERED_RIBCAGE.get());
                        output.accept(RLMItems.OATHBREAKER_EMBLEM.get());
                        output.accept(RLMItems.MIMIC_CARAPACE.get());
                        output.accept(RLMItems.CHORUS_BLINK_RING.get());
                        output.accept(RLMItems.OBLITERATION_SINGULARITY.get());
                    })
                    .build());

    private RLMCreativeTabs() {
    }

    public static void register(IEventBus bus) {
        TABS.register(bus);
    }
}
