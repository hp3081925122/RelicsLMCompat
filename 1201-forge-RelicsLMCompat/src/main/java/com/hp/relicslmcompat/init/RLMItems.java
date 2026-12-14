package com.hp.relicslmcompat.init;

import com.hp.relicslmcompat.RelicsLMCompat;
import com.hp.relicslmcompat.item.relics.AbyssalAnchorPendantItem;
import com.hp.relicslmcompat.item.relics.ChorusBlinkRingItem;
import com.hp.relicslmcompat.item.relics.CumulusCoreItem;
import com.hp.relicslmcompat.item.relics.MagmaMawCharmItem;
import com.hp.relicslmcompat.item.relics.MimicCarapaceItem;
import com.hp.relicslmcompat.item.relics.OathbreakerEmblemItem;
import com.hp.relicslmcompat.item.relics.ObliterationSingularityItem;
import com.hp.relicslmcompat.item.relics.OvergrownCrownItem;
import com.hp.relicslmcompat.item.relics.PermafrostHeartItem;
import com.hp.relicslmcompat.item.relics.PrimalBoneBracerItem;
import com.hp.relicslmcompat.item.relics.SandstormCenserItem;
import com.hp.relicslmcompat.item.relics.WitheredRibcageItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * 12 件传奇怪物 Boss 专属遗物物品注册表。
 */
public final class RLMItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, RelicsLMCompat.MOD_ID);

    public static final RegistryObject<CumulusCoreItem> CUMULUS_CORE =
            ITEMS.register("cumulus_core", CumulusCoreItem::new);

    public static final RegistryObject<PermafrostHeartItem> PERMAFROST_HEART =
            ITEMS.register("permafrost_heart", PermafrostHeartItem::new);

    public static final RegistryObject<AbyssalAnchorPendantItem> ABYSSAL_ANCHOR_PENDANT =
            ITEMS.register("abyssal_anchor_pendant", AbyssalAnchorPendantItem::new);

    public static final RegistryObject<OvergrownCrownItem> OVERGROWN_CROWN =
            ITEMS.register("overgrown_crown", OvergrownCrownItem::new);

    public static final RegistryObject<SandstormCenserItem> SANDSTORM_CENSER =
            ITEMS.register("sandstorm_censer", SandstormCenserItem::new);

    public static final RegistryObject<PrimalBoneBracerItem> PRIMAL_BONE_BRACER =
            ITEMS.register("primal_bone_bracer", PrimalBoneBracerItem::new);

    public static final RegistryObject<MagmaMawCharmItem> MAGMA_MAW_CHARM =
            ITEMS.register("magma_maw_charm", MagmaMawCharmItem::new);

    public static final RegistryObject<WitheredRibcageItem> WITHERED_RIBCAGE =
            ITEMS.register("withered_ribcage", WitheredRibcageItem::new);

    public static final RegistryObject<OathbreakerEmblemItem> OATHBREAKER_EMBLEM =
            ITEMS.register("oathbreaker_emblem", OathbreakerEmblemItem::new);

    public static final RegistryObject<MimicCarapaceItem> MIMIC_CARAPACE =
            ITEMS.register("mimic_carapace", MimicCarapaceItem::new);

    public static final RegistryObject<ChorusBlinkRingItem> CHORUS_BLINK_RING =
            ITEMS.register("chorus_blink_ring", ChorusBlinkRingItem::new);

    public static final RegistryObject<ObliterationSingularityItem> OBLITERATION_SINGULARITY =
            ITEMS.register("obliteration_singularity", ObliterationSingularityItem::new);

    private RLMItems() {
    }

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
    }
}
