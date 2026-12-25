package com.aincrad.combat.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.LevelResource;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Stores explored world terrain (fog-of-war + topographic elevation contour data),
 * waypoints, and toggle state for the SAO Floating Mini-Map & Full-Screen Field Map.
 */
public final class SaoFieldMapData {
    private SaoFieldMapData() {}

    public static final int CELL_BLOCKS = 1; // 1:1 true block resolution

    public static class Waypoint {
        public String name;
        public int x;
        public int z;
        public int color;

        public Waypoint(String name, int x, int z, int color) {
            this.name = name;
            this.x = x;
            this.z = z;
            this.color = color;
        }
    }

    /** Off by default! Toggled by pressing M or clicking Pin/Unpin in Field Map. */
    public static boolean pinnedMiniMap = false;

    /** Saved Field Map camera state so closing & reopening preserves zoom and position. */
    public static boolean hasSavedView = false;
    public static double savedCenterX = 0.0;
    public static double savedCenterZ = 0.0;
    public static float savedZoom = 2.0F;

    /** Fast primitive chunk tile cache (zero Long boxing during map rendering). */
    public static final class ChunkTile {
        public final int[] rawRgb = new int[256];
        public final short[] height = new short[256];
        public final int[] styledArgb = new int[256];
        public final int[] mip4 = new int[16];
        public int mip16 = 0;

        public void bake(int chunkX, int chunkZ) {
            ChunkTile north = CHUNKS.get(packKey(chunkX, chunkZ - 1));
            ChunkTile west  = CHUNKS.get(packKey(chunkX - 1, chunkZ));
            ChunkTile south = CHUNKS.get(packKey(chunkX, chunkZ + 1));
            ChunkTile east  = CHUNKS.get(packKey(chunkX + 1, chunkZ));

            for (int lz = 0; lz < 16; lz++) {
                for (int lx = 0; lx < 16; lx++) {
                    int idx = (lz << 4) | lx;
                    int rgb = rawRgb[idx];
                    int h = height[idx];
                    int hN = (lz > 0) ? height[((lz - 1) << 4) | lx] : (north != null ? north.height[(15 << 4) | lx] : h);
                    int hW = (lx > 0) ? height[(lz << 4) | (lx - 1)] : (west != null ? west.height[(lz << 4) | 15] : h);

                    int slope = (h - hN) + (h - hW);
                    float shade = 1.0F + Math.max(-0.34F, Math.min(0.24F, slope * 0.075F));
                    int r = Math.min(255, Math.max(0, (int) (((rgb >> 16) & 0xFF) * shade)));
                    int g = Math.min(255, Math.max(0, (int) (((rgb >> 8) & 0xFF) * shade)));
                    int b = Math.min(255, Math.max(0, (int) ((rgb & 0xFF) * shade)));

                    boolean edge = (lz == 0 && north == null) || (lz == 15 && south == null)
                            || (lx == 0 && west == null) || (lx == 15 && east == null);
                    int alpha = edge ? 195 : 248;
                    styledArgb[idx] = (alpha << 24) | (r << 16) | (g << 8) | b;
                }
            }

            long r16 = 0, g16 = 0, b16 = 0, a16 = 0;
            for (int mz = 0; mz < 4; mz++) {
                for (int mx = 0; mx < 4; mx++) {
                    int r4 = 0, g4 = 0, b4 = 0, a4 = 0;
                    for (int dz = 0; dz < 4; dz++) {
                        for (int dx = 0; dx < 4; dx++) {
                            int c = styledArgb[((mz * 4 + dz) << 4) | (mx * 4 + dx)];
                            a4 += (c >>> 24) & 0xFF;
                            r4 += (c >> 16) & 0xFF;
                            g4 += (c >> 8) & 0xFF;
                            b4 += c & 0xFF;
                        }
                    }
                    int mVal = ((a4 / 16) << 24) | ((r4 / 16) << 16) | ((g4 / 16) << 8) | (b4 / 16);
                    mip4[(mz << 2) | mx] = mVal;
                    a16 += a4; r16 += r4; g16 += g4; b16 += b4;
                }
            }
            mip16 = ((int) (a16 / 256) << 24) | ((int) (r16 / 256) << 16) | ((int) (g16 / 256) << 8) | (int) (b16 / 256);
        }
    }

    private static final Map<Long, ChunkTile> CHUNKS = new HashMap<>();
    private static final Set<Long> EXPLORED_CHUNKS = new HashSet<>();
    private static String lastWorldDimKey = "";
    private static Path activeSaveFile = null;
    private static boolean dirtyDisk = false;
    private static long lastSaveMs = 0L;
    private static volatile boolean savingNow = false;

    public static final List<Waypoint> WAYPOINTS = new ArrayList<>();
    public static Waypoint followedWaypoint = null;

    private static long lastSampleMs = 0L;

    public static long packKey(int cx, int cz) {
        return (((long) cx) << 32) | (cz & 0xFFFFFFFFL);
    }

    public static void toggleMiniMap() {
        pinnedMiniMap = !pinnedMiniMap;
    }

    public static void onClientTick(Minecraft mc) {
        if (mc.level != null && mc.player != null && !mc.isPaused()) {
            tickExplore(mc.level, mc.player, 256, false);
        }
    }

    public static boolean tickExplore(Level level, Player player) {
        return tickExplore(level, player, 256, false);
    }

    public static boolean tickExplore(Level level, Player player, int budget) {
        return tickExplore(level, player, budget, false);
    }

    public static boolean tickExplore(Level level, Player player, int budget, boolean force) {
        if (level == null || player == null) return false;

        String worldDimKey = getWorldDimKey(level);
        if (!worldDimKey.equals(lastWorldDimKey)) {
            if (dirtyDisk && activeSaveFile != null) {
                saveToDiskSync();
            }
            CHUNKS.clear();
            EXPLORED_CHUNKS.clear();
            lastWorldDimKey = worldDimKey;
            activeSaveFile = resolveSaveFile(level);
            loadFromDisk(activeSaveFile);
            dirtyDisk = false;
        }

        long now = System.currentTimeMillis();
        if (!force && now - lastSampleMs < 100L) return false;
        lastSampleMs = now;

        int renderChunks = Math.max(4, Math.min(32, Minecraft.getInstance().options.getEffectiveRenderDistance()));
        int pChunkX = ((int) Math.floor(player.getX())) >> 4;
        int pChunkZ = ((int) Math.floor(player.getZ())) >> 4;
        int rSq = renderChunks * renderChunks;
        BlockPos.MutableBlockPos mut = new BlockPos.MutableBlockPos();

        int scanned = 0;
        for (int ring = 0; ring <= renderChunks && scanned < budget; ring++) {
            for (int cdz = -ring; cdz <= ring && scanned < budget; cdz++) {
                for (int cdx = -ring; cdx <= ring && scanned < budget; cdx++) {
                    if (Math.abs(cdx) != ring && Math.abs(cdz) != ring) continue;
                    int dSq = cdx * cdx + cdz * cdz;
                    if (dSq > rSq) continue;

                    int chX = pChunkX + cdx;
                    int chZ = pChunkZ + cdz;
                    long chunkKey = packKey(chX, chZ);
                    boolean nearPlayer = dSq <= 1;
                    if (!nearPlayer && EXPLORED_CHUNKS.contains(chunkKey)) continue;

                    LevelChunk chunk = level.getChunkSource().getChunkNow(chX, chZ);
                    if (chunk == null || chunk.isEmpty()) continue;
                    int probeY = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, 8, 8);
                    if (probeY <= level.getMinY()) continue;

                    if (!nearPlayer) {
                        scanned++;
                        EXPLORED_CHUNKS.add(chunkKey);
                    }

                    int baseX = chX << 4;
                    int baseZ = chZ << 4;
                    mut.set(baseX + 8, 64, baseZ + 8);
                    int grassCol = BiomeColors.getAverageGrassColor(level, mut);
                    if (grassCol == 0) grassCol = 0x6AA84F;
                    int leafCol = BiomeColors.getAverageFoliageColor(level, mut);
                    if (leafCol == 0) leafCol = 0x488C36;

                    ChunkTile tile = CHUNKS.computeIfAbsent(chunkKey, k -> new ChunkTile());
                    for (int lz = 0; lz < 16; lz++) {
                        for (int lx = 0; lx < 16; lx++) {
                            int wx = baseX + lx;
                            int wz = baseZ + lz;
                            int topY = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, lx, lz);
                            mut.set(wx, topY, wz);
                            BlockState bs = chunk.getBlockState(mut);
                            if (bs.isAir() && topY > level.getMinY()) {
                                topY--;
                                mut.set(wx, topY, wz);
                                bs = chunk.getBlockState(mut);
                            }
                            FluidState fs = bs.getFluidState();

                            int styledRgb;
                            if (fs.is(Fluids.WATER) || fs.is(Fluids.FLOWING_WATER)) {
                                int depth = 1;
                                for (int d = 1; d <= 10; d++) {
                                    mut.set(wx, topY - d, wz);
                                    if (!chunk.getFluidState(mut).is(Fluids.WATER) && !chunk.getFluidState(mut).is(Fluids.FLOWING_WATER)) break;
                                    depth++;
                                }
                                float t = Math.min(1.0F, depth / 10.0F);
                                int r = (int) (74 - t * 44);
                                int g = (int) (172 - t * 92);
                                int b = (int) (232 - t * 62);
                                styledRgb = (r << 16) | (g << 8) | b;
                                topY -= Math.min(depth - 1, 4);
                            } else if (bs.is(Blocks.GRASS_BLOCK) || bs.is(Blocks.SHORT_GRASS) || bs.is(Blocks.TALL_GRASS)) {
                                styledRgb = grassCol;
                            } else if (bs.getBlock() instanceof LeavesBlock) {
                                styledRgb = leafCol;
                            } else {
                                MapColor mcCol = bs.getMapColor(level, mut);
                                styledRgb = (mcCol != null && mcCol.col != 0) ? mcCol.col : 0x8C8C8C;
                            }

                            int idx = (lz << 4) | lx;
                            tile.rawRgb[idx] = styledRgb;
                            tile.height[idx] = (short) topY;
                        }
                    }
                    tile.bake(chX, chZ);
                }
            }
        }
        if (scanned > 0) {
            dirtyDisk = true;
        }
        if (dirtyDisk && (now - lastSaveMs > 6000L)) {
            saveToDiskAsync();
        }
        return scanned > 0;
    }

    public static void onClientLogout() {
        if (dirtyDisk && activeSaveFile != null) {
            saveToDiskSync();
        }
        lastWorldDimKey = "";
        activeSaveFile = null;
        dirtyDisk = false;
    }

    private static String getWorldDimKey(Level level) {
        Minecraft mc = Minecraft.getInstance();
        String worldId = "unknown";
        if (mc.hasSingleplayerServer() && mc.getSingleplayerServer() != null) {
            worldId = mc.getSingleplayerServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().toString();
        } else {
            ServerData sd = mc.getCurrentServer();
            if (sd != null && sd.ip != null) worldId = sd.ip;
        }
        return worldId + "|" + level.dimension().location();
    }

    private static Path resolveSaveFile(Level level) {
        Minecraft mc = Minecraft.getInstance();
        String dimSafe = level.dimension().location().toString().replace(':', '_').replace('/', '_');
        if (mc.hasSingleplayerServer() && mc.getSingleplayerServer() != null) {
            return mc.getSingleplayerServer().getWorldPath(LevelResource.ROOT)
                    .resolve("saoui_map")
                    .resolve(dimSafe + ".bin");
        }
        ServerData sd = mc.getCurrentServer();
        String srv = (sd != null && sd.ip != null) ? sd.ip.replaceAll("[^a-zA-Z0-9._-]", "_") : "multiplayer";
        return mc.gameDirectory.toPath().resolve("saoui_map").resolve(srv).resolve(dimSafe + ".bin");
    }

    private static void loadFromDisk(Path file) {
        if (file == null || !Files.exists(file)) return;
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(file))))) {
            int magic = in.readInt();
            int ver = in.readInt();
            if (magic != 0x53414F4D || ver != 1) return;
            int count = in.readInt();
            for (int i = 0; i < count; i++) {
                long key = in.readLong();
                ChunkTile tile = new ChunkTile();
                boolean allBlank = true;
                for (int j = 0; j < 256; j++) {
                    tile.rawRgb[j] = in.readInt();
                    if (tile.rawRgb[j] != 0x8C8C8C) allBlank = false;
                }
                for (int j = 0; j < 256; j++) tile.height[j] = in.readShort();
                if (!allBlank) {
                    CHUNKS.put(key, tile);
                    EXPLORED_CHUNKS.add(key);
                }
            }
            for (Map.Entry<Long, ChunkTile> e : CHUNKS.entrySet()) {
                long k = e.getKey();
                e.getValue().bake((int) (k >> 32), (int) (long) k);
            }
        } catch (Exception ignored) {
        }
    }

    public static void saveToDiskAsync() {
        if (!dirtyDisk || activeSaveFile == null || savingNow) return;
        savingNow = true;
        lastSaveMs = System.currentTimeMillis();
        dirtyDisk = false;
        final Path target = activeSaveFile;
        final List<Map.Entry<Long, ChunkTile>> snapshot = new ArrayList<>(CHUNKS.entrySet());
        Thread t = new Thread(() -> {
            writeSnapshot(target, snapshot);
            savingNow = false;
        }, "SAO-Map-Save");
        t.setDaemon(true);
        t.start();
    }

    public static void saveToDiskSync() {
        if (activeSaveFile == null || CHUNKS.isEmpty()) return;
        lastSaveMs = System.currentTimeMillis();
        dirtyDisk = false;
        writeSnapshot(activeSaveFile, new ArrayList<>(CHUNKS.entrySet()));
    }

    private static void writeSnapshot(Path target, List<Map.Entry<Long, ChunkTile>> snapshot) {
        try {
            Files.createDirectories(target.getParent());
            Path tmp = target.resolveSibling(target.getFileName() + ".tmp");
            try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(Files.newOutputStream(tmp))))) {
                out.writeInt(0x53414F4D);
                out.writeInt(1);
                out.writeInt(snapshot.size());
                for (Map.Entry<Long, ChunkTile> e : snapshot) {
                    out.writeLong(e.getKey());
                    ChunkTile tile = e.getValue();
                    for (int j = 0; j < 256; j++) out.writeInt(tile.rawRgb[j]);
                    for (int j = 0; j < 256; j++) out.writeShort(tile.height[j]);
                }
            }
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception ignored) {
        }
    }

    public static boolean isExplored(int cx, int cz) {
        return CHUNKS.containsKey(packKey(cx >> 4, cz >> 4));
    }

    public static int sampleStyledPixel(int cx, int cz) {
        return sampleFastPixel(cx, cz, 1.0);
    }

    public static int sampleFastPixel(int wx, int wz, double cellsPerPx) {
        ChunkTile tile = CHUNKS.get(packKey(wx >> 4, wz >> 4));
        if (tile == null) return 0x00000000;
        if (cellsPerPx >= 8.0) return tile.mip16;
        int lx = wx & 15;
        int lz = wz & 15;
        if (cellsPerPx >= 3.0) return tile.mip4[((lz >> 2) << 2) | (lx >> 2)];
        return tile.styledArgb[(lz << 4) | lx];
    }

    public static void addOrToggleWaypoint(int wx, int wz) {
        for (int i = 0; i < WAYPOINTS.size(); i++) {
            Waypoint wp = WAYPOINTS.get(i);
            if (Math.hypot(wp.x - wx, wp.z - wz) < 16) {
                if (followedWaypoint == wp) followedWaypoint = null;
                WAYPOINTS.remove(i);
                return;
            }
        }
        int[] palette = { 0xFF38D6FF, 0xFFF59E0B, 0xFF22C55E, 0xFFEF4444, 0xFFA855F7 };
        int col = palette[WAYPOINTS.size() % palette.length];
        WAYPOINTS.add(new Waypoint("WP " + (WAYPOINTS.size() + 1), wx, wz, col));
    }

    public static void loadFloor1Waypoints() {
        WAYPOINTS.clear();
        followedWaypoint = null;
        WAYPOINTS.add(new Waypoint("Town of Beginnings", 0, 0, 0xFF38D6FF));
        WAYPOINTS.add(new Waypoint("Black Iron Palace", 0, -58, 0xFFF59E0B));
        WAYPOINTS.add(new Waypoint("Starting Plains", -200, 0, 0xFF22C55E));
        WAYPOINTS.add(new Waypoint("Horunka Village", 0, 240, 0xFFFBBF24));
        WAYPOINTS.add(new Waypoint("Tolbana Amphitheater", 240, 0, 0xFFA855F7));
        WAYPOINTS.add(new Waypoint("Labyrinth: Illfang Boss", 220, -220, 0xFFEF4444));
    }
}
