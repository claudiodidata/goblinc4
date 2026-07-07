package com.goblinc4;

import com.goblinc4.block.GoblinC4BlockEntity;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

public class GoblinC4Manager {

    private final Map<BlockPos, GoblinC4BlockEntity> entities = new ConcurrentHashMap<>();
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "goblinc4-countdown");
        t.setDaemon(true);
        return t;
    });

    public void onPlace(BlockPos pos) {
        entities.put(pos, new GoblinC4BlockEntity());
    }

    public GoblinC4BlockEntity get(BlockPos pos) {
        return entities.get(pos);
    }

    public GoblinC4BlockEntity remove(BlockPos pos) {
        return entities.remove(pos);
    }

    public boolean contains(BlockPos pos) {
        return entities.containsKey(pos);
    }

    public int size() {
        return entities.size();
    }

    public ScheduledExecutorService getScheduler() {
        return scheduler;
    }

    public void onActivate(BlockPos pos) {
        GoblinC4BlockEntity entity = get(pos);
        if (entity == null || !entity.activate()) return;

        AtomicReference<ScheduledFuture<?>> futureRef = new AtomicReference<>();
        ScheduledFuture<?> future = scheduler.scheduleAtFixedRate(() -> {
            try {
                if (!contains(pos)) {
                    futureRef.get().cancel(false);
                    return;
                }
                boolean explode = entity.tick();
                System.err.println("[GoblinC4] tick at " + pos + " remaining=" + entity.getTicksRemaining());
                fireTickEffect(pos, entity.getElapsedTicks());
                if (explode) {
                    System.err.println("[GoblinC4] EXPLODING at " + pos);
                    fireExplosion(pos);
                    remove(pos);
                    futureRef.get().cancel(false);
                }
            } catch (Exception e) {
                System.err.println("[GoblinC4] countdown error at " + pos + ": " + e);
                e.printStackTrace(System.err);
            }
        }, 1, 1, TimeUnit.SECONDS);
        futureRef.set(future);
        entity.setCountdownFuture(future);
    }

    protected void fireTickEffect(BlockPos pos, int elapsedTicks) { }

    protected void fireExplosion(BlockPos pos) { }

    public void shutdown() {
        scheduler.shutdownNow();
    }
}
