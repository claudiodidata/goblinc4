package com.goblinc4.systems;

import com.goblinc4.BlockPos;
import com.goblinc4.GoblinC4Manager;
import com.goblinc4.block.GoblinC4BlockEntity;
import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.dependency.Dependency;
import com.hypixel.hytale.component.dependency.RootDependency;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.EntityEventSystem;
import com.hypixel.hytale.server.core.event.events.ecs.UseBlockEvent;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import java.util.Set;

public class GoblinC4UseSystem extends EntityEventSystem<EntityStore, UseBlockEvent.Pre> {

    private static final String BLOCK_ID = "goblinc4_block";

    private final GoblinC4Manager manager;

    public GoblinC4UseSystem(GoblinC4Manager manager) {
        super(UseBlockEvent.Pre.class);
        this.manager = manager;
    }

    @Override
    public void handle(int entityId,
                       ArchetypeChunk<EntityStore> chunk,
                       Store<EntityStore> store,
                       CommandBuffer<EntityStore> buffer,
                       UseBlockEvent.Pre event) {
        String blockId = event.getBlockType().getId();
        System.err.println("[GoblinC4] UseBlockEvent.Pre blockId='" + blockId + "' mapSize=" + manager.size());
        if (!BLOCK_ID.equals(blockId.toLowerCase())) return;

        BlockPos pos = BlockPos.fromEvent(event);
        GoblinC4BlockEntity entity = manager.get(pos);
        System.err.println("[GoblinC4] entity=" + entity + " pos=" + pos);
        if (entity == null || entity.getState() != GoblinC4BlockEntity.State.INACTIVE) return;

        event.setCancelled(true);
        System.err.println("[GoblinC4] Activating bomb at " + pos);
        manager.onActivate(pos);
    }

    @Override
    public Query<EntityStore> getQuery() {
        return Query.any();
    }

    @Override
    public Set<Dependency<EntityStore>> getDependencies() {
        return RootDependency.firstSet();
    }
}
