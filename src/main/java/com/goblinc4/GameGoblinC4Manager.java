package com.goblinc4;

import com.goblinc4.explosion.ExplosionHandler;
import com.hypixel.hytale.math.util.ChunkUtil;
import com.hypixel.hytale.protocol.SoundCategory;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockBreakingDropType;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockGathering;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.asset.type.item.config.ItemDrop;
import com.hypixel.hytale.server.core.asset.type.item.config.ItemDropList;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.modules.interaction.BlockHarvestUtils;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.entity.damage.Damage;
import com.hypixel.hytale.server.core.modules.entity.damage.DamageCause;
import com.hypixel.hytale.server.core.universe.world.ParticleUtil;
import com.hypixel.hytale.server.core.universe.world.SoundUtil;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.accessor.BlockAccessor;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.component.AddReason;
import com.hypixel.hytale.component.ComponentAccessor;
import com.hypixel.hytale.component.Holder;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.modules.entity.item.ItemComponent;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

public class GameGoblinC4Manager extends GoblinC4Manager {

    private static final int BEEP_SOUND_EVENT_ID = 0;
    private static final int EXPLOSION_SOUND_EVENT_ID = 1;

    private static final String BOMB_BLOCK_ID = "goblinc4_block";

    // These ores are completely unaffected by the explosion
    private static final Set<String> IMMUNE_ORE_PREFIXES = Set.of(
        "ore_thorium", "ore_cobalt", "ore_adamantite", "ore_mithril"
    );

    // Safety cap for tree-felling BFS
    private static final int TREE_BREAK_LIMIT = 200;

    private final AtomicReference<World> worldRef = new AtomicReference<>();
    private final ExplosionHandler explosionHandler = new ExplosionHandler();

    public GameGoblinC4Manager() { }

    public void setWorld(World world) {
        worldRef.set(world);
    }

    private static boolean isImmuneBlock(String blockId) {
        for (String prefix : IMMUNE_ORE_PREFIXES) {
            if (blockId.startsWith(prefix)) return true;
        }
        return false;
    }

    private static boolean isWoodBlock(String blockId) {
        return blockId.startsWith("wood_") &&
               (blockId.contains("trunk") || blockId.contains("branch"));
    }

    private static boolean isLeafBlock(String blockId) {
        return blockId.startsWith("plant_leaves_");
    }

    /** Wood trunks/branches OR leaves — used for BFS propagation when felling a tree. */
    private static boolean isTreeBlock(String blockId) {
        return isWoodBlock(blockId) || isLeafBlock(blockId);
    }

    @Override
    protected void fireTickEffect(BlockPos pos, int elapsedTicks) {
        World world = worldRef.get();
        if (world == null) return;
        double cx = pos.x + 0.5, cy = pos.y + 0.5, cz = pos.z + 0.5;
        float pitch = 0.8f + elapsedTicks * 0.1f;
        world.execute(() -> {
            EntityStore entityStore = world.getEntityStore();
            Store<EntityStore> store = entityStore.getStore();
            try { spawnParticle("goblinc4:spark", cx, cy, cz, store); } catch (Exception ignored) { }
            try { SoundUtil.playSoundEvent3d(BEEP_SOUND_EVENT_ID, SoundCategory.SFX, cx, cy, cz, 1.0f, pitch, store); } catch (Exception ignored) { }
        });
    }

    @Override
    protected void fireExplosion(BlockPos pos) {
        System.err.println("[GoblinC4] fireExplosion queued at " + pos);
        World world = worldRef.get();
        if (world == null) {
            System.err.println("[GoblinC4] fireExplosion: world is null!");
            return;
        }
        double cx = pos.x + 0.5, cy = pos.y + 0.5, cz = pos.z + 0.5;
        world.execute(() -> {
            System.err.println("[GoblinC4] fireExplosion executing on WorldThread at " + pos);
            EntityStore entityStore   = world.getEntityStore();
            Store<EntityStore> entityAccessor = entityStore.getStore();
            ChunkStore chunkStoreObj  = world.getChunkStore();
            Store<ChunkStore> chunkAccessor   = chunkStoreObj.getStore();

            // Pick any nearby player as the "breaker" so performBlockBreak triggers the
            // gathering/drop system. Without a valid playerRef the drop pipeline is skipped.
            Ref<EntityStore> breakerRef = null;
            try {
                var players = world.getPlayers();
                if (!players.isEmpty()) {
                    breakerRef = players.get(0).getReference();
                }
            } catch (Throwable ignored) {}
            if (breakerRef == null) {
                System.err.println("[GoblinC4] no player ref — drops will be skipped");
            }

            Set<String> brokenBlocks = new HashSet<>();

            try {
                List<ExplosionHandler.BlockOffset> offsets = explosionHandler.getAffectedOffsets();
                for (ExplosionHandler.BlockOffset offset : offsets) {
                    int bx = pos.x + offset.dx();
                    int by = pos.y + offset.dy();
                    int bz = pos.z + offset.dz();
                    processExplosionBlock(bx, by, bz, world, chunkStoreObj, chunkAccessor,
                                          entityAccessor, breakerRef, brokenBlocks);
                }
                // Second pass: cascade-break blocks that lost support (grass on dirt,
                // mushrooms on stone, trees whose base soil was removed, etc.)
                cascadeSupportBreaks(brokenBlocks, world, chunkStoreObj, chunkAccessor,
                                     entityAccessor, breakerRef);
                System.err.println("[GoblinC4] block breaking done, broke " + brokenBlocks.size() + " blocks");
            } catch (Exception e) {
                System.err.println("[GoblinC4] block breaking failed: " + e);
            }

            world.getPlayers().forEach(player -> {
                try {
                    Ref<EntityStore> entityRef = player.getReference();
                    if (entityRef == null) return;
                    TransformComponent transform = entityAccessor.getComponent(entityRef, TransformComponent.getComponentType());
                    if (transform == null) return;
                    Object entityPos = transform.getClass().getMethod("getPosition").invoke(transform);
                    double ex = entityPos.getClass().getField("x").getDouble(entityPos);
                    double ey = entityPos.getClass().getField("y").getDouble(entityPos);
                    double ez = entityPos.getClass().getField("z").getDouble(entityPos);
                    double dist = Math.sqrt((ex - cx) * (ex - cx) + (ey - cy) * (ey - cy) + (ez - cz) * (ez - cz));
                    double dmg = explosionHandler.calculateDamage(dist);
                    if (dmg <= 0.0) return;
                    Damage damage = new Damage(Damage.NULL_SOURCE, DamageCause.ENVIRONMENT, (float) dmg);
                    entityAccessor.invoke(entityRef, damage);
                } catch (Throwable t) {
                    System.err.println("[GoblinC4] player damage failed: " + t);
                }
            });

            try {
                spawnParticle("goblinc4:explosion_fire",   cx, cy, cz, entityAccessor);
                spawnParticle("goblinc4:explosion_smoke",  cx, cy, cz, entityAccessor);
                spawnParticle("goblinc4:explosion_debris", cx, cy, cz, entityAccessor);
            } catch (Exception ignored) { }
            try { SoundUtil.playSoundEvent3d(EXPLOSION_SOUND_EVENT_ID, SoundCategory.SFX, cx, cy, cz, entityAccessor); } catch (Exception ignored) { }

            System.err.println("[GoblinC4] fireExplosion done");
        });
    }

    private void processExplosionBlock(int bx, int by, int bz, World world,
            ChunkStore chunkStoreObj, Store<ChunkStore> chunkAccessor,
            Store<EntityStore> entityAccessor, Ref<EntityStore> breakerRef,
            Set<String> brokenBlocks) {

        String key = bx + "," + by + "," + bz;
        if (brokenBlocks.contains(key)) return;

        long chunkKey = ChunkUtil.indexChunkFromBlock(bx, bz);
        BlockAccessor chunk = world.getChunkIfLoaded(chunkKey);
        if (chunk == null) return;

        BlockType blockType = chunk.getBlockType(bx, by, bz);
        if (blockType == null) return;

        String blockId = blockType.getId().toLowerCase();

        if (isImmuneBlock(blockId)) return;

        if (isTreeBlock(blockId)) {
            List<int[]> treeBlocks = collectTreeBlocks(bx, by, bz, world, brokenBlocks);
            for (int[] tb : treeBlocks) {
                String tbKey = tb[0] + "," + tb[1] + "," + tb[2];
                if (brokenBlocks.contains(tbKey)) continue;
                brokenBlocks.add(tbKey);
                breakBlockVanilla(tb[0], tb[1], tb[2], world, chunkStoreObj, chunkAccessor, entityAccessor, breakerRef);
            }
            return;
        }

        brokenBlocks.add(key);

        if (BOMB_BLOCK_ID.equals(blockId)) {
            chunk.breakBlock(bx, by, bz);
            return;
        }

        breakBlockVanilla(bx, by, bz, world, chunkStoreObj, chunkAccessor, entityAccessor, breakerRef);
    }

    private List<int[]> collectTreeBlocks(int startX, int startY, int startZ, World world,
            Set<String> alreadyBroken) {
        List<int[]> result = new ArrayList<>();
        Set<String> visited = new HashSet<>(alreadyBroken);
        Queue<int[]> queue = new LinkedList<>();

        visited.add(startX + "," + startY + "," + startZ);
        queue.add(new int[]{startX, startY, startZ});

        int[][] dirs = {{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};

        while (!queue.isEmpty() && result.size() < TREE_BREAK_LIMIT) {
            int[] cur = queue.poll();
            result.add(cur);
            for (int[] d : dirs) {
                int nx = cur[0] + d[0], ny = cur[1] + d[1], nz = cur[2] + d[2];
                String nk = nx + "," + ny + "," + nz;
                if (visited.contains(nk)) continue;
                visited.add(nk);
                long ck = ChunkUtil.indexChunkFromBlock(nx, nz);
                BlockAccessor nb = world.getChunkIfLoaded(ck);
                if (nb == null) continue;
                BlockType nbt = nb.getBlockType(nx, ny, nz);
                if (nbt != null && isTreeBlock(nbt.getId().toLowerCase())) queue.add(new int[]{nx, ny, nz});
            }
        }
        return result;
    }

    // Distinct block types logged so far (avoid log spam)
    private final java.util.Set<String> loggedBlockTypes = java.util.Collections.synchronizedSet(new HashSet<>());

    /**
     * After the main explosion, break any blocks that lost their support:
     * - soft/plant blocks (grass, flowers, mushrooms) on top of removed blocks
     * - tree blocks whose ground support was removed (triggers full tree BFS)
     *
     * Uses a BFS queue seeded with all explosion-broken positions, checking only
     * directly above each position. Cascades upward until nothing new is found.
     */
    private void cascadeSupportBreaks(Set<String> brokenBlocks, World world,
            ChunkStore chunkStoreObj, Store<ChunkStore> chunkAccessor,
            Store<EntityStore> entityAccessor, Ref<EntityStore> breakerRef) {

        Queue<String> checkQueue = new LinkedList<>(brokenBlocks);

        while (!checkQueue.isEmpty()) {
            String key = checkQueue.poll();
            int[] c = parseBlockKey(key);
            int ax = c[0], ay = c[1] + 1, az = c[2];
            String aboveKey = ax + "," + ay + "," + az;
            if (brokenBlocks.contains(aboveKey)) continue;

            long chunkKey = ChunkUtil.indexChunkFromBlock(ax, az);
            BlockAccessor chunk = world.getChunkIfLoaded(chunkKey);
            if (chunk == null) continue;
            BlockType blockType = chunk.getBlockType(ax, ay, az);
            if (blockType == null) continue;
            String blockId = blockType.getId().toLowerCase();

            if (isImmuneBlock(blockId) || BOMB_BLOCK_ID.equals(blockId)) continue;

            if (isTreeBlock(blockId)) {
                // Tree block lost ground support — fell the entire connected tree
                List<int[]> treeBlocks = collectTreeBlocks(ax, ay, az, world, brokenBlocks);
                for (int[] tb : treeBlocks) {
                    String tbKey = tb[0] + "," + tb[1] + "," + tb[2];
                    if (brokenBlocks.contains(tbKey)) continue;
                    brokenBlocks.add(tbKey);
                    checkQueue.add(tbKey); // check above each tree block for hanging leaves, etc.
                    breakBlockVanilla(tb[0], tb[1], tb[2], world, chunkStoreObj,
                                      chunkAccessor, entityAccessor, breakerRef);
                }
            } else if (needsSupportFromBelow(blockType, blockId)) {
                brokenBlocks.add(aboveKey);
                checkQueue.add(aboveKey); // continue cascading upward
                breakBlockVanilla(ax, ay, az, world, chunkStoreObj,
                                  chunkAccessor, entityAccessor, breakerRef);
            }
        }
    }

    /** True for blocks that require a solid block directly below to stay placed. */
    private static boolean needsSupportFromBelow(BlockType blockType, String blockId) {
        if (blockId.startsWith("soil_grass")) return true;
        if (blockId.startsWith("plant_") && !blockId.startsWith("plant_leaves_")) return true;
        try {
            BlockGathering g = blockType.getGathering();
            if (g != null && g.isSoft()) return true;
        } catch (Throwable ignored) {}
        return false;
    }

    private static int[] parseBlockKey(String key) {
        String[] parts = key.split(",");
        return new int[]{Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2])};
    }

    /**
     * Breaks a block and spawns its drops by reading BlockGathering.getBreaking() directly.
     * getDrops() was passing the dropTypeId string as the item ID — wrong API usage.
     * Direct access: breaking.getItemId()  → simple blocks (dirt, stone, wood)
     *                breaking.getDropListId() → complex blocks (ores with inline DropList)
     */
    private void breakBlockVanilla(int bx, int by, int bz, World world,
            ChunkStore chunkStoreObj, Store<ChunkStore> chunkAccessor,
            Store<EntityStore> entityAccessor, Ref<EntityStore> breakerRef) {

        long chunkKey = ChunkUtil.indexChunkFromBlock(bx, bz);
        BlockAccessor chunk = world.getChunkIfLoaded(chunkKey);
        if (chunk == null) return;

        BlockType blockType = chunk.getBlockType(bx, by, bz);
        if (blockType == null) return;

        // Build drop list from BlockGathering.getBreaking() directly
        List<ItemStack> drops = new ArrayList<>();
        try {
            BlockGathering gathering = blockType.getGathering();
            if (gathering != null) {
                BlockBreakingDropType breaking = gathering.getBreaking();
                if (breaking != null) {
                    String itemId     = breaking.getItemId();
                    String listId     = breaking.getDropListId();
                    String gatherType = breaking.getGatherType();

                    if (itemId != null && !itemId.isEmpty()) {
                        // Case 1: direct item ID (stone, grass, wood trunks, etc.)
                        drops.add(new ItemStack(itemId, 1));

                    } else if (listId != null && !listId.isEmpty()) {
                        // Case 2: named or auto-generated drop list (ores, gravel, branches, etc.)
                        // Auto-generated inline lists start with '*' but are still in the asset map
                        ItemDropList dropList = ItemDropList.getAssetMap().getAsset(listId);
                        if (dropList != null) {
                            List<ItemDrop> itemDrops = dropList.getContainer()
                                                               .getAllDrops(new ArrayList<>());
                            for (ItemDrop d : itemDrops) {
                                if (d.getItemId() != null && !d.getItemId().isEmpty()) {
                                    drops.add(new ItemStack(d.getItemId(),
                                              Math.max(1, d.getQuantityMin())));
                                }
                            }
                        }

                    } else if (gatherType != null && !gatherType.isEmpty()) {
                        // Case 3: GatherType only (Soils, etc.) — block's own ID is usually the drop
                        ItemStack fallback = new ItemStack(blockType.getId(), 1);
                        if (fallback.isValid()) drops.add(fallback);
                    }
                }
            }
        } catch (Throwable t) {
            System.err.println("[GoblinC4] gathering read failed: " + t);
        }

        // Break the block
        chunk.breakBlock(bx, by, bz);

        if (drops.isEmpty()) return;

        // Spawn drops via generateItemDrops + addEntities
        double cx = bx + 0.5, cy = by + 0.5, cz = bz + 0.5;
        try {
            Class<?> vec3dClass  = Class.forName("org.joml.Vector3d");
            Class<?> rot3fcClass = Class.forName("com.hypixel.hytale.math.vector.Rotation3fc");
            Class<?> rot3fClass  = Class.forName("com.hypixel.hytale.math.vector.Rotation3f");
            Object dropPos  = vec3dClass.getConstructor(double.class, double.class, double.class)
                                        .newInstance(cx, cy, cz);
            Object identity = rot3fClass.getField("IDENTITY").get(null);
            Method m = ItemComponent.class.getMethod("generateItemDrops",
                ComponentAccessor.class, List.class, vec3dClass, rot3fcClass);
            Object result = m.invoke(null, entityAccessor, drops, dropPos, identity);
            @SuppressWarnings("unchecked")
            Holder<EntityStore>[] holders = (Holder<EntityStore>[]) result;
            if (holders != null && holders.length > 0) {
                entityAccessor.addEntities(holders, AddReason.SPAWN);
            }
        } catch (Throwable t) {
            System.err.println("[GoblinC4] drop spawn failed at " + bx + "," + by + "," + bz + ": " + t);
        }
    }

    /** Calls ParticleUtil.spawnParticleEffect via reflection to avoid compile-time org.joml.Vector3d dependency. */
    private void spawnParticle(String id, double x, double y, double z, ComponentAccessor<EntityStore> accessor) throws Exception {
        Class<?> vec3dClass = Class.forName("org.joml.Vector3d");
        Constructor<?> ctor = vec3dClass.getConstructor(double.class, double.class, double.class);
        Object vec = ctor.newInstance(x, y, z);
        Method m = ParticleUtil.class.getMethod("spawnParticleEffect", String.class, vec3dClass, ComponentAccessor.class);
        m.invoke(null, id, vec, accessor);
    }
}
