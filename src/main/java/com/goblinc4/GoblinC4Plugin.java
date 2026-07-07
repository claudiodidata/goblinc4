package com.goblinc4;

import com.goblinc4.systems.GoblinC4BreakSystem;
import com.goblinc4.systems.GoblinC4PlaceSystem;
import com.goblinc4.systems.GoblinC4UseSystem;
import com.hypixel.hytale.server.core.plugin.JavaPlugin;
import com.hypixel.hytale.server.core.plugin.JavaPluginInit;
import com.hypixel.hytale.server.core.universe.world.events.StartWorldEvent;

public class GoblinC4Plugin extends JavaPlugin {

    private GoblinC4Manager manager;

    public GoblinC4Plugin(JavaPluginInit init) {
        super(init);
    }

    @Override
    protected void setup() {
        // Create the game-aware manager immediately so that the ECS systems always
        // hold the correct (final) reference.  The world is injected lazily via
        // setWorld() once the first StartWorldEvent fires.
        GameGoblinC4Manager gameManager = new GameGoblinC4Manager();
        manager = gameManager;

        getEntityStoreRegistry().registerSystem(new GoblinC4PlaceSystem(manager));
        getEntityStoreRegistry().registerSystem(new GoblinC4UseSystem(manager));
        getEntityStoreRegistry().registerSystem(new GoblinC4BreakSystem(manager));

        // When the first world becomes active, supply the world reference so that
        // fireTickEffect() and fireExplosion() can call into the real Hytale API.
        getEventRegistry().registerGlobal(StartWorldEvent.class, event -> {
            gameManager.setWorld(event.getWorld());
        });
    }

    @Override
    protected void shutdown() {
        if (manager != null) manager.shutdown();
    }

    public GoblinC4Manager getManager() {
        return manager;
    }
}
