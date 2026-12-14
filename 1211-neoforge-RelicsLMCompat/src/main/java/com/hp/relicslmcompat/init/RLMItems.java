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
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 12 件传奇怪物 Boss 专属遗物物品注册表。
 */
public final class RLMItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(RelicsLMCompat.MOD_ID);

    public static final DeferredItem<CumulusCoreItem> CUMULUS_CORE =
            ITEMS.register("cumulus_core", CumulusCoreItem::new);

    public static final DeferredItem<PermafrostHeartItem> PERMAFROST_HEART =
            ITEMS.register("permafrost_heart", PermafrostHeartItem::new);

    public static final DeferredItem<AbyssalAnchorPendantItem> ABYSSAL_ANCHOR_PENDANT =
            ITEMS.register("abyssal_anchor_pendant", AbyssalAnchorPendantItem::new);

    public static final DeferredItem<OvergrownCrownItem> OVERGROWN_CROWN =
            ITEMS.register("overgrown_crown", OvergrownCrownItem::new);

    public static final DeferredItem<SandstormCenserItem> SANDSTORM_CENSER =
            ITEMS.register("sandstorm_censer", SandstormCenserItem::new);

    public static final DeferredItem<PrimalBoneBracerItem> PRIMAL_BONE_BRACER =
            ITEMS.register("primal_bone_bracer", PrimalBoneBracerItem::new);

    public static final DeferredItem<MagmaMawCharmItem> MAGMA_MAW_CHARM =
            ITEMS.register("magma_maw_charm", MagmaMawCharmItem::new);

    public static final DeferredItem<WitheredRibcageItem> WITHERED_RIBCAGE =
            ITEMS.register("withered_ribcage", WitheredRibcageItem::new);

    public static final DeferredItem<OathbreakerEmblemItem> OATHBREAKER_EMBLEM =
            ITEMS.register("oathbreaker_emblem", OathbreakerEmblemItem::new);

    public static final DeferredItem<MimicCarapaceItem> MIMIC_CARAPACE =
            ITEMS.register("mimic_carapace", MimicCarapaceItem::new);

    public static final DeferredItem<ChorusBlinkRingItem> CHORUS_BLINK_RING =
            ITEMS.register("chorus_blink_ring", ChorusBlinkRingItem::new);

    public static final DeferredItem<ObliterationSingularityItem> OBLITERATION_SINGULARITY =
            ITEMS.register("obliteration_singularity", ObliterationSingularityItem::new);

    private RLMItems() {
    }

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
    }
}
