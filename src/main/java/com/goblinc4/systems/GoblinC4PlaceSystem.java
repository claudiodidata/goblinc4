package com.goblinc4.systems;

import com.goblinc4.BlockPos;
import com.goblinc4.GoblinC4Manager;
import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.dependency.Dependency;
import com.hypixel.hytale.component.dependency.RootDependency;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.EntityEventSystem;
import com.hypixel.hytale.server.core.event.events.ecs.PlaceBlockEvent;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import java.util.Set;

public class GoblinC4PlaceSystem extends EntityEventSystem<EntityStore, PlaceBlockEvent> {

    private static final String BLOCK_ITEM_ID = "goblinc4_block";

    private final GoblinC4Manager manager;

    public GoblinC4PlaceSystem(GoblinC4Manager manager) {
        super(PlaceBlockEvent.class);
        this.manager = manager;
    }

    @Override
    public void handle(int entityId,
                       ArchetypeChunk<EntityStore> chunk,
                       Store<EntityStore> store,
                       CommandBuffer<EntityStore> buffer,
                       PlaceBlockEvent event) {
        String itemId = event.getItemInHand().getItemId();
        System.err.println("[GoblinC4] PlaceBlockEvent itemId='" + itemId + "'");
        if (!BLOCK_ITEM_ID.equals(itemId.toLowerCase())) return;
        BlockPos pos = BlockPos.fromEvent(event);
        System.err.println("[GoblinC4] Registering bomb at " + pos);
        manager.onPlace(pos);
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
