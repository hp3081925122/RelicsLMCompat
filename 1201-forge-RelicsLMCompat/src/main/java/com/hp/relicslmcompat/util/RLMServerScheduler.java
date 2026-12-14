package com.hp.relicslmcompat.util;

import com.hp.relicslmcompat.RelicsLMCompat;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * 1.20.1 服务端延迟任务调度器，等价替代 1.21.1 Relics 的 ServerScheduler。
 */
@Mod.EventBusSubscriber(modid = RelicsLMCompat.MOD_ID)
public final class RLMServerScheduler {
    private static final class ScheduledTask {
        int ticksRemaining;
        final Runnable task;

        ScheduledTask(int ticksRemaining, Runnable task) {
            this.ticksRemaining = ticksRemaining;
            this.task = task;
        }
    }

    private static final List<ScheduledTask> TASKS = new ArrayList<>();
    private static final List<ScheduledTask> PENDING = new ArrayList<>();

    private RLMServerScheduler() {
    }

    /**
     * 安排在指定服务端刻数后执行任务（delayTicks <= 0 时在下一刻执行）。
     */
    public static void schedule(int delayTicks, Runnable task) {
        if (task == null) {
            return;
        }
        synchronized (PENDING) {
            PENDING.add(new ScheduledTask(Math.max(1, delayTicks), task));
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        synchronized (PENDING) {
            if (!PENDING.isEmpty()) {
                TASKS.addAll(PENDING);
                PENDING.clear();
            }
        }
        if (TASKS.isEmpty()) {
            return;
        }
        List<Runnable> ready = null;
        Iterator<ScheduledTask> it = TASKS.iterator();
        while (it.hasNext()) {
            ScheduledTask entry = it.next();
            entry.ticksRemaining--;
            if (entry.ticksRemaining <= 0) {
                it.remove();
                if (ready == null) {
                    ready = new ArrayList<>();
                }
                ready.add(entry.task);
            }
        }
        if (ready != null) {
            for (Runnable r : ready) {
                try {
                    r.run();
                } catch (Throwable t) {
                    RelicsLMCompat.LOGGER.error("Scheduled task execution failed", t);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        synchronized (PENDING) {
            PENDING.clear();
        }
        TASKS.clear();
    }
}
