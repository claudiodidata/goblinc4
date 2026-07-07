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
import com.hypixel.hytale.server.core.event.events.ecs.BreakBlockEvent;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import java.util.Set;

public class GoblinC4BreakSystem extends EntityEventSystem<EntityStore, BreakBlockEvent> {

    private static final String BLOCK_ID = "goblinc4_block";

    private final GoblinC4Manager manager;

    public GoblinC4BreakSystem(GoblinC4Manager manager) {
        super(BreakBlockEvent.class);
        this.manager = manager;
    }

    @Override
    public void handle(int entityId,
                       ArchetypeChunk<EntityStore> chunk,
                       Store<EntityStore> store,
                       CommandBuffer<EntityStore> buffer,
                       BreakBlockEvent event) {
        if (!BLOCK_ID.equals(event.getBlockType().getId().toLowerCase())) return;

        BlockPos pos = BlockPos.fromEvent(event);
        System.err.println("[GoblinC4] BreakBlockEvent at " + pos);
        GoblinC4BlockEntity entity = manager.remove(pos);
        if (entity != null) {
            entity.cancelFuture();
        }
        // Item drop handled by Gathering.Soft + UseDefaultDropWhenPlaced in block JSON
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
