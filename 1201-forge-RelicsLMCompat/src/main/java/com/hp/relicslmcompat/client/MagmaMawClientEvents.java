package com.hp.relicslmcompat.client;

import com.hp.relicslmcompat.RelicsLMCompat;
import com.hp.relicslmcompat.item.relics.MagmaMawCharmItem;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderBlockScreenEffectEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 吞焰胃囊客户端渲染处理：佩戴并启用一技能时，去除第一人称屏幕燃烧遮罩与第三人称身上的火焰渲染特效。
 */
@Mod.EventBusSubscriber(modid = RelicsLMCompat.MOD_ID, value = Dist.CLIENT)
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
        // 清除客户端着火标记，隐藏第三人称及物品栏人物模型上的火焰渲染
        if (event.getEntity() instanceof Player player && MagmaMawCharmItem.hasFlameDevour(player)) {
            player.setSharedFlagOnFire(false);
            player.setRemainingFireTicks(0);
        }
    }

    @SubscribeEvent
    public static void onClientPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Player player = event.player;
        if (player.level().isClientSide() && MagmaMawCharmItem.hasFlameDevour(player)) {
            player.setSharedFlagOnFire(false);
            player.setRemainingFireTicks(0);
        }
    }
}
