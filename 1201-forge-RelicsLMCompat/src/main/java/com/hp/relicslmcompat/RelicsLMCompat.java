package com.hp.relicslmcompat;

import com.hp.relicslmcompat.init.RLMCreativeTabs;
import com.hp.relicslmcompat.init.RLMItems;
import com.hp.relicslmcompat.init.RLMLootCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Relics: Legendary Monsters Compat 1.20.1 Forge 主入口类。
 * 负责注册全部 12 件遗物物品、Boss 战利品修改器、创造模式标签页与通用配置。
 */
@Mod(RelicsLMCompat.MOD_ID)
public class RelicsLMCompat {
    public static final String MOD_ID = "relics_lm_compat";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public RelicsLMCompat() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
        RLMItems.register(modEventBus);
        RLMLootCodecs.register(modEventBus);
        RLMCreativeTabs.register(modEventBus);

        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, RLMConfig.SPEC);
        LOGGER.info("Relics: Legendary Monsters Compat (1.20.1 Forge) initialized.");
    }

    /**
     * 构造本模组命名空间的资源路径。
     */
    public static ResourceLocation id(String path) {
        return new ResourceLocation(MOD_ID, path);
    }
}
