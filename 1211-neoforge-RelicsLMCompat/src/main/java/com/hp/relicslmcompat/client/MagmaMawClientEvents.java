package com.hp.relicslmcompat.client;

import com.hp.relicslmcompat.RelicsLMCompat;
import com.hp.relicslmcompat.item.relics.MagmaMawCharmItem;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderBlockScreenEffectEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * 吞焰胃囊客户端渲染处理：佩戴并启用一技能时，去除第一人称屏幕燃烧遮罩与第三人称身上的火焰渲染特效。
 */
@EventBusSubscriber(modid = RelicsLMCompat.MOD_ID, value = Dist.CLIENT)
public final class MagmaMawClientEvents {
    private MagmaMawClientEvents() {
    }

    @SubscribeEvent
    public static void onRenderBlockScreenEffect(RenderBlockScreenEffectEvent event) {
        if (event.getOverlayType() == RenderBlockScreenEffectEvent.OverlayType.FIRE
                && MagmaMawCharmItem.hasFlameDevour(event.getPlayer())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRenderLivingPost(RenderLivingEvent.Post<?, ?> event) {
        // 在 EntityRenderDispatcher 检查 displayFireAnimation() 前清除客户端着火标记，隐藏第三人称及物品栏人物火焰
        if (event.getEntity() instanceof Player player && MagmaMawCharmItem.hasFlameDevour(player)) {
            player.setSharedFlagOnFire(false);
            player.setRemainingFireTicks(0);
        }
    }

    @SubscribeEvent
    public static void onClientPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide() && MagmaMawCharmItem.hasFlameDevour(player)) {
            player.setSharedFlagOnFire(false);
            player.setRemainingFireTicks(0);
        }
    }
}
