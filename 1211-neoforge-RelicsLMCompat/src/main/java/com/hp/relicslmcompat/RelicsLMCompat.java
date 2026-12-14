package com.hp.relicslmcompat;

import com.hp.relicslmcompat.init.RLMCreativeTabs;
import com.hp.relicslmcompat.init.RLMDataComponents;
import com.hp.relicslmcompat.init.RLMItems;
import com.hp.relicslmcompat.init.RLMLootCodecs;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Relics: Legendary Monsters Compat 主入口类。
 * 负责注册全部遗物物品、数据组件、Boss 战利品修改器、创造模式标签页与通用配置。
 */
@Mod(RelicsLMCompat.MOD_ID)
public class RelicsLMCompat {
    public static final String MOD_ID = "relics_lm_compat";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public RelicsLMCompat(IEventBus modEventBus, ModContainer modContainer) {
        RLMDataComponents.register(modEventBus);
        RLMItems.register(modEventBus);
        RLMLootCodecs.register(modEventBus);
        RLMCreativeTabs.register(modEventBus);

        modContainer.registerConfig(ModConfig.Type.COMMON, RLMConfig.SPEC);
        LOGGER.info("Relics: Legendary Monsters Compat initialized.");
    }

    /**
     * 构造本模组命名空间的资源路径。
     */
    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
