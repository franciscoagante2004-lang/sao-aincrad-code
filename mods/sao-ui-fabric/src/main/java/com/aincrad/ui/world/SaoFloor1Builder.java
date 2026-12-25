package com.aincrad.ui.world;

import com.aincrad.ui.entity.IllfangBossEntity;
import com.aincrad.ui.entity.SaoEntities;
import com.aincrad.ui.item.SaoClassWeapons;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.WitherSkeleton;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;

import java.util.ArrayDeque;
import java.util.Queue;

/**
 * Builds an authentic, playable SAO: Aincrad Floor 1 map in Minecraft 1.20.1:
 *  - Town of Beginnings (Fountain Plaza, Black Iron Palace, Medieval District, Arsenal)
 *  - West Starting Plains & Ancient Ruins (Frenzy Boars, Ruin Kobolds, Training Dummies)
 *  - Horunka Village (Cottages, Wheat/Carrot Farms, Well, Windmill)
 *  - Tolbana Amphitheater (Tiered Floor 1 Boss Strategy Meeting Arena)
 *  - Floor 1 Labyrinth Tower & Illfang the Kobold Lord's Boss Chamber
 *
 * Summoned via /saofloor1 (or /sao floor1), or auto-built in worlds named "SAO Floor 1" / "Aincrad Floor 1".
 */
public final class SaoFloor1Builder {
    public static final int GROUND_Y = 64;

    // Monumental Floor 1 landmark centers (matching pre-built SAO Floor 1 .mca world)
    public static final int TOWN_X = 0, TOWN_Z = 0, TOWN_R = 148;
    public static final int PALACE_X = 0, PALACE_Z = -58;
    public static final int PLAINS_X = -200, PLAINS_Z = 0, PLAINS_R = 45;
    public static final int HORUNKA_X = 0, HORUNKA_Z = 240, HORUNKA_R = 75;
    public static final int TOLBANA_X = 240, TOLBANA_Z = 0, TOLBANA_R = 44;
    public static final int LABYRINTH_X = 220, LABYRINTH_Z = -220, LABYRINTH_R = 34;

    private static final String FLOOR1_MOB_TAG = "sao_floor1_mob";
    private static final String FLOOR1_BOSS_TAG = "sao_floor1_boss";

    private record PendingStage(ServerLevel level, int stage, ServerPlayer player) {}
    private static final Queue<PendingStage> PENDING_STAGES = new ArrayDeque<>();

    private SaoFloor1Builder() {}

    public static void registerCommands(CommandDispatcher<CommandSourceStack> d) {
        var root = Commands.literal("saofloor1")
                .executes(ctx -> startBuild(ctx.getSource().getPlayerOrException()))
                .then(Commands.literal("boss").executes(ctx -> {
                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                    respawnBoss(sp.serverLevel());
                    sp.displayClientMessage(Component.literal("§4[Floor 1] §cIllfang the Kobold Lord §fe os Sentinelas foram repostos na Sala do Boss!"), false);
                    return 1;
                }))
                .then(Commands.literal("tp").then(Commands.argument("zone", StringArgumentType.word())
                        .executes(ctx -> teleportToZone(
                                ctx.getSource().getPlayerOrException(),
                                StringArgumentType.getString(ctx, "zone")))));
        d.register(root);

        d.register(Commands.literal("sao")
                .then(Commands.literal("floor1")
                        .executes(ctx -> startBuild(ctx.getSource().getPlayerOrException()))
                        .then(Commands.literal("boss").executes(ctx -> {
                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                            respawnBoss(sp.serverLevel());
                            sp.displayClientMessage(Component.literal("§4[Floor 1] §cIllfang the Kobold Lord §fe os Sentinelas foram repostos na Sala do Boss!"), false);
                            return 1;
                        }))
                        .then(Commands.literal("tp").then(Commands.argument("zone", StringArgumentType.word())
                                .executes(ctx -> teleportToZone(
                                        ctx.getSource().getPlayerOrException(),
                                        StringArgumentType.getString(ctx, "zone")))))));

        d.register(Commands.literal("fastfly")
                .executes(ctx -> toggleFastFly(ctx.getSource().getPlayerOrException(), -1.0F))
                .then(Commands.argument("multiplicador", FloatArgumentType.floatArg(0.5F, 20.0F))
                        .executes(ctx -> toggleFastFly(
                                ctx.getSource().getPlayerOrException(),
                                FloatArgumentType.getFloat(ctx, "multiplicador")))));

        d.register(Commands.literal("flyspeed")
                .executes(ctx -> toggleFastFly(ctx.getSource().getPlayerOrException(), -1.0F))
                .then(Commands.argument("multiplicador", FloatArgumentType.floatArg(0.5F, 20.0F))
                        .executes(ctx -> toggleFastFly(
                                ctx.getSource().getPlayerOrException(),
                                FloatArgumentType.getFloat(ctx, "multiplicador")))));
    }

    private static int toggleFastFly(ServerPlayer sp, float multiplier) {
        var abilities = sp.getAbilities();
        float targetSpeed;
        if (multiplier > 0.0F) {
            targetSpeed = 0.05F * multiplier;
        } else {
            boolean currentlyFast = abilities.getFlyingSpeed() > 0.08F;
            targetSpeed = currentlyFast ? 0.05F : 0.30F; // 1x normal vs 6x exploração rápida
        }
        abilities.mayfly = true;
        abilities.flying = true;
        abilities.setFlyingSpeed(targetSpeed);
        sp.onUpdateAbilities();
        float multDisplay = targetSpeed / 0.05F;
        sp.displayClientMessage(Component.literal(
                String.format("§b[SAO Fly] §fVelocidade de voo: §e%.1fx §7(use /fastfly <1..20> para ajustar)", multDisplay)), true);
        return 1;
    }

    public static void onPlayerLoggedIn(ServerPlayer sp) {
        ServerLevel level = sp.serverLevel();
        String worldName = level.getServer().getWorldData().getLevelName();
        if ("SAO Floor 1".equalsIgnoreCase(worldName)
                || "Aincrad Floor 1".equalsIgnoreCase(worldName)
                || "Floor 1".equalsIgnoreCase(worldName)) {
            configureWorldRules(level);
                        // Spawn Illfang + Sentinels in the pre-built Labyrinth Boss Room if not yet spawned
            AABB bossBox = new AABB(LABYRINTH_X - 30, GROUND_Y - 2, LABYRINTH_Z - 30,
                    LABYRINTH_X + 30, GROUND_Y + 26, LABYRINTH_Z + 30);
            if (level.getEntities((Entity) null, bossBox, ent -> ent.getTags().contains(FLOOR1_BOSS_TAG)).isEmpty()) {
                respawnBoss(level);
            }
        }
    }

    public static void onServerTick() {
        if (PENDING_STAGES.isEmpty()) return;
        PendingStage next = PENDING_STAGES.poll();
        if (next == null) return;
        ServerLevel level = next.level();
        switch (next.stage()) {
            case 1 -> buildRoads(level);
            case 2 -> buildStartingPlains(level);
            case 3 -> buildHorunkaVillage(level);
            case 4 -> buildTolbanaAmphitheater(level);
            case 5 -> {
                buildLabyrinthAndBoss(level);
                if (next.player() != null) {
                    next.player().displayClientMessage(Component.literal(
                            "§6[SAO: Floor 1] §aMapa completo! §fUsa §eN §f(Field Map) para ver os waypoints: " +
                            "§bTown of Beginnings§f, §eBlack Iron Palace§f, §aStarting Plains§f, §6Horunka§f, §dTolbana§f e §cLabyrinth Boss§f."), false);
                }
            }
        }
    }

    private static int startBuild(ServerPlayer sp) {
        ServerLevel level = sp.serverLevel();
        configureWorldRules(level);

        // Build Town of Beginnings immediately so spawn is 100% solid before teleporting
        buildTownOfBeginnings(level);

        level.setDefaultSpawnPos(new BlockPos(TOWN_X, GROUND_Y + 1, TOWN_Z + 14), 180.0F);
        sp.teleportTo(level, TOWN_X + 0.5, GROUND_Y + 1.0, TOWN_Z + 14.5, java.util.Set.of(), 180.0F, 0.0F, false);
        
        sp.displayClientMessage(Component.literal(
                "§6[SAO: Floor 1] §fTown of Beginnings construída! A gerar Horunka, Tolbana, Planícies e Torre do Labirinto..."), false);

        PENDING_STAGES.clear();
        for (int s = 1; s <= 5; s++) {
            PENDING_STAGES.add(new PendingStage(level, s, s == 5 ? sp : null));
        }
        return 1;
    }

    private static int teleportToZone(ServerPlayer sp, String zone) {
        ServerLevel level = sp.serverLevel();
        switch (zone.toLowerCase()) {
            case "town", "beginnings" -> sp.teleportTo(level, TOWN_X + 0.5, GROUND_Y + 1.0, TOWN_Z + 4.5, java.util.Set.of(), 180.0F, 0.0F, false);
            case "palace", "iron" -> sp.teleportTo(level, PALACE_X + 0.5, GROUND_Y + 1.0, PALACE_Z + 22.5, java.util.Set.of(), 180.0F, 0.0F, false);
            case "plains", "west" -> sp.teleportTo(level, PLAINS_X + 0.5, GROUND_Y + 1.0, PLAINS_Z + 0.5, java.util.Set.of(), 90.0F, 0.0F, false);
            case "horunka", "village" -> sp.teleportTo(level, HORUNKA_X + 0.5, GROUND_Y + 1.0, HORUNKA_Z - 14.5, java.util.Set.of(), 0.0F, 0.0F, false);
            case "tolbana", "amphitheater" -> sp.teleportTo(level, TOLBANA_X - 4.5, GROUND_Y - 3.0, TOLBANA_Z + 0.5, java.util.Set.of(), -90.0F, 0.0F, false);
            case "boss", "labyrinth", "illfang" -> sp.teleportTo(level, LABYRINTH_X - 18.5, GROUND_Y + 1.0, LABYRINTH_Z + 18.5, java.util.Set.of(), -135.0F, 0.0F, false);
            default -> {
                sp.displayClientMessage(Component.literal("§c[Floor 1] §fZonas válidas: §etown, palace, plains, horunka, tolbana, boss"), false);
                return 0;
            }
        }
                sp.displayClientMessage(Component.literal("§6[Floor 1] §fTeleportado para §b" + zone + "§f."), false);
        return 1;
    }

    private static void configureWorldRules(ServerLevel level) {
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(true, level.getServer());
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
        level.setDayTime(6000L);
        level.setWeatherParameters(1000000, 0, false, false);
    }

    // -------------------------------------------------------------------------
    // STAGE 0: TOWN OF BEGINNINGS (Fountain Plaza, Black Iron Palace, Houses, Wall)
    // -------------------------------------------------------------------------
    private static void buildTownOfBeginnings(ServerLevel level) {
        int clearR = TOWN_R + 7;
        for (int dx = -clearR; dx <= clearR; dx++) {
            for (int dz = -clearR; dz <= clearR; dz++) {
                double dist = Math.hypot(dx, dz);
                if (dist > clearR) continue;
                int x = TOWN_X + dx;
                int z = TOWN_Z + dz;

                clearAir(level, x, z, GROUND_Y + 1, GROUND_Y + 34);
                setFoundation(level, x, z, GROUND_Y, Blocks.STONE_BRICKS.defaultBlockState(), Blocks.STONE.defaultBlockState());

                if (dist <= TOWN_R) {
                    BlockState floor = Blocks.COBBLESTONE.defaultBlockState();
                    if (dx == 0 && dz == 0) {
                        floor = Blocks.SEA_LANTERN.defaultBlockState();
                    } else if (dist <= 6.5) {
                        floor = Blocks.PRISMARINE_BRICKS.defaultBlockState();
                    } else if (dist <= 19.5) {
                        if (Math.abs(dist - 12.5) < 0.8 || Math.abs(dist - 19.0) < 0.8) {
                            floor = Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState();
                        } else if (((x + z) & 1) == 0) {
                            floor = Blocks.SMOOTH_QUARTZ.defaultBlockState();
                        } else {
                            floor = Blocks.POLISHED_DIORITE.defaultBlockState();
                        }
                    } else if (Math.abs(dx) <= 2 || Math.abs(dz) <= 2) {
                        floor = (Math.abs(dx) == 2 || Math.abs(dz) == 2)
                                ? Blocks.STONE_BRICKS.defaultBlockState()
                                : Blocks.POLISHED_ANDESITE.defaultBlockState();
                    } else if (((x * 3 + z * 5) & 7) == 0) {
                        floor = Blocks.STONE_BRICKS.defaultBlockState();
                    } else if (((x + z) & 3) == 0) {
                        floor = Blocks.ANDESITE.defaultBlockState();
                    }
                    set(level, x, GROUND_Y, z, floor);
                } else if (dist >= TOWN_R + 1.5 && dist <= TOWN_R + 4.5) {
                    // Outer city defensive moat with stone bridges at the 4 gates
                    boolean onBridge = Math.abs(dx) <= 2 || Math.abs(dz) <= 2;
                    if (onBridge) {
                        set(level, x, GROUND_Y, z, (Math.abs(dx) == 2 || Math.abs(dz) == 2)
                                ? Blocks.STONE_BRICKS.defaultBlockState()
                                : Blocks.POLISHED_ANDESITE.defaultBlockState());
                    } else {
                        set(level, x, GROUND_Y - 1, z, Blocks.STONE_BRICKS.defaultBlockState());
                        set(level, x, GROUND_Y, z, Blocks.WATER.defaultBlockState());
                    }
                } else {
                    set(level, x, GROUND_Y, z, Blocks.GRASS_BLOCK.defaultBlockState());
                }
            }
        }
        // V2 version marker under the central fountain
        set(level, TOWN_X, GROUND_Y - 2, TOWN_Z, Blocks.LODESTONE.defaultBlockState());

        // Central 3-Tier Teleport Reflection Fountain
        buildCentralFountain(level, TOWN_X, GROUND_Y, TOWN_Z);

        // Plaza trees around the Log-In Square (Ep. 1)
        for (int i = 0; i < 8; i++) {
            double ang = i * (Math.PI * 2.0 / 8.0) + (Math.PI / 8.0);
            int tx = TOWN_X + (int) Math.round(Math.cos(ang) * 16.5);
            int tz = TOWN_Z + (int) Math.round(Math.sin(ang) * 16.5);
            plantSimpleTree(level, tx, GROUND_Y, tz, true);
        }

        // Iconic Clock Tower on Plaza NW Edge (Ep. 1 Kayaba broadcast)
        buildClockTower(level, -18, GROUND_Y, -18);

        // Floating red/blue SAO System Warning Panels above the plaza (Ep. 1)
        buildFloatingSystemBanners(level, TOWN_X, GROUND_Y + 20, TOWN_Z);

        // Perimeter Town Wall (8 blocks high) with Battlements & 4 Gates
        for (int dx = -TOWN_R; dx <= TOWN_R; dx++) {
            for (int dz = -TOWN_R; dz <= TOWN_R; dz++) {
                double dist = Math.hypot(dx, dz);
                if (dist >= TOWN_R - 1.5 && dist <= TOWN_R + 0.5) {
                    boolean inGate = Math.abs(dx) <= 3 || Math.abs(dz) <= 3;
                    int x = TOWN_X + dx;
                    int z = TOWN_Z + dz;
                    if (!inGate) {
                        for (int y = GROUND_Y + 1; y <= GROUND_Y + 8; y++) {
                            BlockState b = (y == GROUND_Y + 8)
                                    ? (((x + z) & 1) == 0 ? Blocks.DEEPSLATE_BRICK_WALL.defaultBlockState() : Blocks.STONE_BRICK_SLAB.defaultBlockState())
                                    : (y == GROUND_Y + 1 || y == GROUND_Y + 7)
                                    ? Blocks.POLISHED_ANDESITE.defaultBlockState()
                                    : Blocks.STONE_BRICKS.defaultBlockState();
                            set(level, x, y, z, b);
                        }
                    }
                }
            }
        }
        buildTownGateArch(level, TOWN_X, GROUND_Y, TOWN_Z - TOWN_R + 1, false);
        buildTownGateArch(level, TOWN_X, GROUND_Y, TOWN_Z + TOWN_R - 1, false);
        buildTownGateArch(level, TOWN_X - TOWN_R + 1, GROUND_Y, TOWN_Z, true);
        buildTownGateArch(level, TOWN_X + TOWN_R - 1, GROUND_Y, TOWN_Z, true);

        // Street Lanterns along the 4 main avenues
        for (int d = 22; d <= 46; d += 8) {
            placeLanternPost(level, TOWN_X - 3, GROUND_Y, TOWN_Z + d);
            placeLanternPost(level, TOWN_X + 3, GROUND_Y, TOWN_Z + d);
            placeLanternPost(level, TOWN_X - 3, GROUND_Y, TOWN_Z - d);
            placeLanternPost(level, TOWN_X + 3, GROUND_Y, TOWN_Z - d);
            placeLanternPost(level, TOWN_X + d, GROUND_Y, TOWN_Z - 3);
            placeLanternPost(level, TOWN_X + d, GROUND_Y, TOWN_Z + 3);
            placeLanternPost(level, TOWN_X - d, GROUND_Y, TOWN_Z - 3);
            placeLanternPost(level, TOWN_X - d, GROUND_Y, TOWN_Z + 3);
        }

        // Black Iron Palace (North of plaza)
        buildBlackIronPalace(level, PALACE_X, GROUND_Y, PALACE_Z);

        // Medieval Town Houses
        buildMedievalHouse(level, -24, GROUND_Y, 18, 9, 8, 6, Direction.EAST, false);
        buildMedievalHouse(level, -36, GROUND_Y, 16, 9, 9, 7, Direction.SOUTH, false);
        buildMedievalHouse(level, -24, GROUND_Y, -20, 9, 8, 6, Direction.EAST, false);
        buildMedievalHouse(level, -36, GROUND_Y, -18, 8, 8, 6, Direction.NORTH, false);
        buildMedievalHouse(level, 22, GROUND_Y, 18, 10, 8, 6, Direction.WEST, true); // Smithy + Arsenal Chest!
        buildMedievalHouse(level, 35, GROUND_Y, 16, 9, 8, 6, Direction.SOUTH, false);
        buildMedievalHouse(level, 22, GROUND_Y, -20, 9, 8, 6, Direction.WEST, false);
        buildMedievalHouse(level, 35, GROUND_Y, -18, 8, 8, 6, Direction.NORTH, false);

        // Market Stalls near the South-West and North-East plaza edges
        buildMarketStall(level, -14, GROUND_Y, 15, Blocks.RED_WOOL.defaultBlockState());
        buildMarketStall(level, 14, GROUND_Y, -15, Blocks.CYAN_WOOL.defaultBlockState());
    }

    private static void buildCentralFountain(ServerLevel level, int cx, int fy, int cz) {
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                double dist = Math.hypot(dx, dz);
                if (dist > 6.3) continue;
                int x = cx + dx, z = cz + dz;
                if (dist >= 5.2) {
                    set(level, x, fy + 1, z, Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState());
                } else if (dist >= 1.8) {
                    set(level, x, fy + 1, z, Blocks.WATER.defaultBlockState());
                }
            }
        }
        // Central Spire
        for (int y = fy + 1; y <= fy + 5; y++) {
            set(level, cx, y, cz, y == fy + 4 ? Blocks.SEA_LANTERN.defaultBlockState() : Blocks.QUARTZ_PILLAR.defaultBlockState());
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                set(level, cx + dx, fy + 2, cz + dz, Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState());
            }
        }
        set(level, cx, fy + 6, cz, Blocks.WATER.defaultBlockState());
        set(level, cx, fy + 6, cz, Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
        set(level, cx, fy + 5, cz, Blocks.SEA_LANTERN.defaultBlockState());
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            set(level, cx + dir.getStepX(), fy + 3, cz + dir.getStepZ(), Blocks.WATER.defaultBlockState());
        }
    }

    private static void buildTownGateArch(ServerLevel level, int gx, int fy, int gz, boolean northSouthOpen) {
        for (int o = -4; o <= 4; o++) {
            int x = northSouthOpen ? gx : gx + o;
            int z = northSouthOpen ? gz + o : gz;
            if (Math.abs(o) >= 3) {
                for (int y = fy + 1; y <= fy + 7; y++) {
                    set(level, x, y, z, Blocks.DEEPSLATE_BRICKS.defaultBlockState());
                }
                set(level, x, fy + 8, z, Blocks.LANTERN.defaultBlockState());
            } else {
                set(level, x, fy + 6, z, Blocks.STONE_BRICKS.defaultBlockState());
                set(level, x, fy + 7, z, Blocks.DEEPSLATE_BRICK_SLAB.defaultBlockState());
            }
        }
    }

    private static void buildClockTower(ServerLevel level, int cx, int fy, int cz) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                boolean corner = Math.abs(dx) == 2 && Math.abs(dz) == 2;
                boolean edge = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                if (!edge) continue;
                for (int y = fy + 1; y <= fy + 20; y++) {
                    if (y >= fy + 16 && y <= fy + 18 && !corner) {
                        // Clock faces on all 4 sides
                        set(level, cx + dx, y, cz + dz, (dx == 0 || dz == 0) && y == fy + 17
                                ? Blocks.GLOWSTONE.defaultBlockState()
                                : Blocks.GOLD_BLOCK.defaultBlockState());
                    } else if (corner) {
                        set(level, cx + dx, y, cz + dz, Blocks.POLISHED_DEEPSLATE.defaultBlockState());
                    } else {
                        set(level, cx + dx, y, cz + dz, Blocks.STONE_BRICKS.defaultBlockState());
                    }
                }
            }
        }
        // Pointed Spire Roof
        for (int step = 0; step < 3; step++) {
            int r = 2 - step;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    set(level, cx + dx, fy + 21 + step * 2, cz + dz, Blocks.DEEPSLATE_TILES.defaultBlockState());
                    set(level, cx + dx, fy + 22 + step * 2, cz + dz, Blocks.DEEPSLATE_TILES.defaultBlockState());
                }
            }
        }
        set(level, cx, fy + 27, cz, Blocks.GOLD_BLOCK.defaultBlockState());
        set(level, cx, fy + 28, cz, Blocks.LANTERN.defaultBlockState());
    }

    private static void buildFloatingSystemBanners(ServerLevel level, int cx, int yBase, int cz) {
        int[][] banners = { { -10, -8, 1 }, { 10, -8, 0 }, { -11, 9, 0 }, { 11, 9, 1 } };
        for (int[] b : banners) {
            int bx = cx + b[0], bz = cz + b[1];
            BlockState pane = b[2] == 1 ? Blocks.RED_STAINED_GLASS.defaultBlockState() : Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState();
            BlockState trim = b[2] == 1 ? Blocks.REDSTONE_BLOCK.defaultBlockState() : Blocks.SEA_LANTERN.defaultBlockState();
            for (int dx = -2; dx <= 2; dx++) {
                for (int dy = 0; dy <= 2; dy++) {
                    boolean border = Math.abs(dx) == 2 && (dy == 0 || dy == 2);
                    set(level, bx + dx, yBase + dy, bz, border ? trim : pane);
                }
            }
        }
    }

    private static void buildBlackIronPalace(ServerLevel level, int px, int fy, int pz) {
        // Anime/Manga faithful Black Iron Palace: Hagia Sophia-inspired dark iron cathedral + dome + Monument of Life
        int halfW = 15;
        int halfD = 10;
        int wallH = 14;

        // Surrounding shallow Palace Moat + Stone Bridge
        for (int dx = -halfW - 3; dx <= halfW + 3; dx++) {
            for (int dz = -halfD - 3; dz <= halfD + 3; dz++) {
                int x = px + dx, z = pz + dz;
                boolean inMoat = (Math.abs(dx) > halfW || Math.abs(dz) > halfD)
                        && (Math.abs(dx) <= halfW + 2 && Math.abs(dz) <= halfD + 2);
                if (inMoat) {
                    boolean bridge = dz > halfD && Math.abs(dx) <= 2;
                    if (bridge) {
                        set(level, x, fy, z, Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
                    } else {
                        set(level, x, fy - 1, z, Blocks.DEEPSLATE_BRICKS.defaultBlockState());
                        set(level, x, fy, z, Blocks.WATER.defaultBlockState());
                    }
                }
            }
        }

        // Main Cathedral Hall & Dark Iron Walls
        for (int dx = -halfW; dx <= halfW; dx++) {
            for (int dz = -halfD; dz <= halfD; dz++) {
                int x = px + dx, z = pz + dz;
                set(level, x, fy, z, ((dx + dz) & 1) == 0
                        ? Blocks.POLISHED_DEEPSLATE.defaultBlockState()
                        : Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
                boolean border = Math.abs(dx) == halfW || Math.abs(dz) == halfD;
                boolean frontGate = dz == halfD && Math.abs(dx) <= 3;

                if (border) {
                    for (int y = fy + 1; y <= fy + wallH; y++) {
                        if (frontGate && y <= fy + 7) {
                            if (y == fy + 7) set(level, x, y, z, Blocks.IRON_BARS.defaultBlockState());
                            continue;
                        }
                        boolean window = (y >= fy + 4 && y <= fy + 9) && (Math.abs(dx) % 5 == 2 || Math.abs(dz) % 5 == 2);
                        BlockState wall = window
                                ? Blocks.IRON_BARS.defaultBlockState()
                                : (y == fy + 1 || y == fy + wallH)
                                ? Blocks.POLISHED_BLACKSTONE.defaultBlockState()
                                : (Math.abs(dx) % 5 == 0 || Math.abs(dz) % 5 == 0)
                                ? Blocks.IRON_BLOCK.defaultBlockState()
                                : Blocks.DEEPSLATE_BRICKS.defaultBlockState();
                        set(level, x, y, z, wall);
                    }
                    if ((dx + dz) % 2 == 0) {
                        set(level, x, fy + wallH + 1, z, Blocks.DEEPSLATE_BRICK_WALL.defaultBlockState());
                    }
                } else {
                    set(level, x, fy + wallH, z, Blocks.POLISHED_BLACKSTONE.defaultBlockState());
                }
            }
        }

        // Hagia Sophia-style Grand Central Dome (above the hall)
        double domeR = 9.5;
        for (int dx = -10; dx <= 10; dx++) {
            for (int dz = -10; dz <= 10; dz++) {
                double d = Math.hypot(dx, dz);
                if (d > domeR) continue;
                int x = px + dx, z = pz + dz;
                int domeTop = fy + wallH + (int) Math.round(Math.sqrt(Math.max(0.0, domeR * domeR - d * d)) * 0.85);
                // Clear interior under dome for dramatic vaulted ceiling
                for (int y = fy + wallH; y < domeTop; y++) {
                    set(level, x, y, z, Blocks.AIR.defaultBlockState());
                }
                boolean rib = Math.abs(dx) <= 0 || Math.abs(dz) <= 0 || Math.abs(Math.abs(dx) - Math.abs(dz)) <= 0;
                set(level, x, domeTop, z, rib ? Blocks.IRON_BLOCK.defaultBlockState() : Blocks.DEEPSLATE_TILES.defaultBlockState());
            }
        }
        set(level, px, fy + wallH + 9, pz, Blocks.GOLD_BLOCK.defaultBlockState());
        set(level, px, fy + wallH + 10, pz, Blocks.SOUL_LANTERN.defaultBlockState());

        // 4 Tall Corner Spires / Minarets
        for (int sx : new int[] { -halfW, halfW }) {
            for (int sz : new int[] { -halfD, halfD }) {
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        if (Math.abs(dx) == 2 || Math.abs(dz) == 2) {
                            for (int y = fy + 1; y <= fy + 21; y++) {
                                set(level, px + sx + dx, y, pz + sz + dz, (y % 5 == 0)
                                        ? Blocks.IRON_BLOCK.defaultBlockState()
                                        : Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
                            }
                        }
                    }
                }
                for (int y = fy + 22; y <= fy + 25; y++) {
                    set(level, px + sx, y, pz + sz, Blocks.DEEPSLATE_TILES.defaultBlockState());
                }
                set(level, px + sx, fy + 26, pz + sz, Blocks.SOUL_LANTERN.defaultBlockState());
            }
        }

        // Interior Colonnade Pillars with Soul Lanterns (cool solemn atmosphere)
        for (int sx : new int[] { -7, 7 }) {
            for (int sz : new int[] { -5, 1, 6 }) {
                for (int y = fy + 1; y < fy + wallH; y++) {
                    set(level, px + sx, y, pz + sz, (y == fy + 6)
                            ? Blocks.SOUL_LANTERN.defaultBlockState()
                            : Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
                }
            }
        }

        // Monument of Life (Towering Obsidian/Gold/Emerald Player Registry Tablet)
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                set(level, px + dx, fy + 1, pz - 5 + dz,
                        (Math.abs(dx) <= 2 && Math.abs(dz) <= 1) ? Blocks.POLISHED_BLACKSTONE.defaultBlockState() : Blocks.GOLD_BLOCK.defaultBlockState());
            }
        }
        for (int dx = -3; dx <= 3; dx++) {
            for (int y = fy + 2; y <= fy + 11; y++) {
                boolean frame = Math.abs(dx) == 3 || y == fy + 2 || y == fy + 11;
                set(level, px + dx, y, pz - 6, frame
                        ? Blocks.GOLD_BLOCK.defaultBlockState()
                        : ((y + dx) % 2 == 0 ? Blocks.SEA_LANTERN.defaultBlockState() : Blocks.OBSIDIAN.defaultBlockState()));
            }
        }
    }

    private static void buildMedievalHouse(ServerLevel level, int hx, int fy, int hz,
                                           int w, int d, int wallH, Direction doorDir, boolean isWeaponShop) {
        int x0 = hx - w / 2, z0 = hz - d / 2;
        int x1 = x0 + w - 1, z1 = z0 + d - 1;

        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                set(level, x, fy, z, Blocks.SPRUCE_PLANKS.defaultBlockState());
                boolean corner = (x == x0 || x == x1) && (z == z0 || z == z1);
                boolean wall = (x == x0 || x == x1 || z == z0 || z == z1);
                if (wall) {
                    for (int y = fy + 1; y <= fy + wallH; y++) {
                        BlockState bs;
                        if (corner) {
                            bs = Blocks.SPRUCE_LOG.defaultBlockState();
                        } else if (y == fy + 1) {
                            bs = Blocks.COBBLESTONE.defaultBlockState();
                        } else if (y == fy + 3 && !corner && ((x == hx && (z == z0 || z == z1)) || (z == hz && (x == x0 || x == x1)))) {
                            bs = Blocks.GLASS_PANE.defaultBlockState();
                        } else {
                            bs = Blocks.WHITE_TERRACOTTA.defaultBlockState();
                        }
                        set(level, x, y, z, bs);
                    }
                }
            }
        }

        // Pitched Roof along X or Z
        int roofLayers = Math.min(w, d) / 2 + 1;
        for (int layer = 0; layer < roofLayers; layer++) {
            int y = fy + wallH + 1 + layer;
            for (int x = x0 - 1 + layer; x <= x1 + 1 - layer; x++) {
                for (int z = z0 - 1 + layer; z <= z1 + 1 - layer; z++) {
                    if (x == x0 - 1 + layer || x == x1 + 1 - layer || z == z0 - 1 + layer || z == z1 + 1 - layer) {
                        set(level, x, y, z, Blocks.DARK_OAK_PLANKS.defaultBlockState());
                    }
                }
            }
        }

        // Doorway
        int dx = hx + (doorDir == Direction.EAST ? w / 2 : doorDir == Direction.WEST ? -w / 2 : 0);
        int dz = hz + (doorDir == Direction.SOUTH ? d / 2 : doorDir == Direction.NORTH ? -d / 2 : 0);
        if (dx < x0) dx = x0;
        if (dx > x1) dx = x1;
        if (dz < z0) dz = z0;
        if (dz > z1) dz = z1;
        set(level, dx, fy + 1, dz, Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, doorDir).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        set(level, dx, fy + 2, dz, Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, doorDir).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        set(level, dx + doorDir.getStepX(), fy + 3, dz + doorDir.getStepZ(), Blocks.LANTERN.defaultBlockState());

        if (isWeaponShop) {
            // Smithy interior + SAO Arsenal Chest
            set(level, hx - 2, fy + 1, hz, Blocks.ANVIL.defaultBlockState());
            set(level, hx - 2, fy + 1, hz - 1, Blocks.BLAST_FURNACE.defaultBlockState());
            set(level, hx - 2, fy + 1, hz + 1, Blocks.GRINDSTONE.defaultBlockState());
            BlockPos chestPos = new BlockPos(hx + 1, fy + 1, hz);
            set(level, chestPos.getX(), chestPos.getY(), chestPos.getZ(), Blocks.CHEST.defaultBlockState());
            if (level.getBlockEntity(chestPos) instanceof ChestBlockEntity chest) {
                ItemStack[] weapons = new ItemStack[] {
                        new ItemStack(SaoClassWeapons.SAO_ONE_HANDED_SWORD),
                        new ItemStack(SaoClassWeapons.SAO_DARK_REPULSER),
                        new ItemStack(SaoClassWeapons.SAO_RAPIER),
                        new ItemStack(SaoClassWeapons.SAO_ONE_HANDED_DAGGER),
                        new ItemStack(SaoClassWeapons.SAO_KATANA),
                        new ItemStack(SaoClassWeapons.SAO_GREATSWORD),
                        new ItemStack(SaoClassWeapons.SAO_GREATAXE),
                        new ItemStack(SaoClassWeapons.SAO_SPEAR),
                        new ItemStack(SaoClassWeapons.SAO_SCYTHE)
                };
                for (int i = 0; i < weapons.length; i++) {
                    chest.setItem(i, weapons[i]);
                }
                chest.setChanged();
            }
        }
    }

    private static void buildMarketStall(ServerLevel level, int sx, int fy, int sz, BlockState wool) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                boolean post = (Math.abs(dx) == 2 && Math.abs(dz) == 1);
                if (post) {
                    set(level, sx + dx, fy + 1, sz + dz, Blocks.OAK_FENCE.defaultBlockState());
                    set(level, sx + dx, fy + 2, sz + dz, Blocks.OAK_FENCE.defaultBlockState());
                }
                set(level, sx + dx, fy + 3, sz + dz, ((dx + dz) & 1) == 0 ? wool : Blocks.WHITE_WOOL.defaultBlockState());
            }
        }
        set(level, sx - 1, fy + 1, sz, Blocks.BARREL.defaultBlockState());
        set(level, sx + 1, fy + 1, sz, Blocks.BARREL.defaultBlockState());
        set(level, sx, fy + 1, sz, Blocks.CRAFTING_TABLE.defaultBlockState());
    }

    // -------------------------------------------------------------------------
    // STAGE 1: CONNECTING ROADS BETWEEN FLOOR 1 LANDMARKS
    // -------------------------------------------------------------------------
    private static void buildRoads(ServerLevel level) {
        // West Road: Town West Gate -> Starting Plains
        layStraightRoad(level, -TOWN_R + 2, 0, PLAINS_X + PLAINS_R - 4, 0);
        // South Road: Town South Gate -> Horunka Village
        layStraightRoad(level, 0, TOWN_R - 2, 0, HORUNKA_Z - HORUNKA_R + 4);
        // East Road: Town East Gate -> Tolbana Amphitheater
        layStraightRoad(level, TOWN_R - 2, 0, TOLBANA_X - TOLBANA_R + 4, 0);
        // Northeast Road: Town NE -> Labyrinth Tower
        layDiagonalRoad(level, 38, -38, LABYRINTH_X - 22, LABYRINTH_Z + 22);
    }

    private static void layStraightRoad(ServerLevel level, int x0, int z0, int x1, int z1) {
        int minX = Math.min(x0, x1), maxX = Math.max(x0, x1);
        int minZ = Math.min(z0, z1), maxZ = Math.max(z0, z1);
        boolean alongX = (maxX - minX) >= (maxZ - minZ);
        int len = alongX ? (maxX - minX) : (maxZ - minZ);
        for (int i = 0; i <= len; i++) {
            int cx = alongX ? minX + i : x0;
            int cz = alongX ? z0 : minZ + i;
            for (int w = -3; w <= 3; w++) {
                int x = alongX ? cx : cx + w;
                int z = alongX ? cz + w : cz;
                clearAir(level, x, z, GROUND_Y + 1, GROUND_Y + 8);
                setFoundation(level, x, z, GROUND_Y, Blocks.DIRT.defaultBlockState(), Blocks.STONE.defaultBlockState());
                if (Math.abs(w) <= 2) {
                    set(level, x, GROUND_Y, z, Math.abs(w) == 2
                            ? Blocks.STONE_BRICKS.defaultBlockState()
                            : (((x + z) & 2) == 0 ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.GRAVEL.defaultBlockState()));
                } else {
                    set(level, x, GROUND_Y, z, Blocks.GRASS_BLOCK.defaultBlockState());
                }
            }
            if (i % 12 == 0) {
                if (alongX) placeLanternPost(level, cx, GROUND_Y, cz - 3);
                else placeLanternPost(level, cx + 3, GROUND_Y, cz);
            }
        }
    }

    private static void layDiagonalRoad(ServerLevel level, int x0, int z0, int x1, int z1) {
        int steps = Math.max(Math.abs(x1 - x0), Math.abs(z1 - z0));
        for (int i = 0; i <= steps; i++) {
            double t = steps == 0 ? 0.0 : (double) i / steps;
            int cx = (int) Math.round(x0 + (x1 - x0) * t);
            int cz = (int) Math.round(z0 + (z1 - z0) * t);
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    int x = cx + dx, z = cz + dz;
                    clearAir(level, x, z, GROUND_Y + 1, GROUND_Y + 8);
                    setFoundation(level, x, z, GROUND_Y, Blocks.DIRT.defaultBlockState(), Blocks.STONE.defaultBlockState());
                    set(level, x, GROUND_Y, z, (Math.abs(dx) == 2 || Math.abs(dz) == 2)
                            ? Blocks.STONE_BRICKS.defaultBlockState()
                            : Blocks.COBBLESTONE.defaultBlockState());
                }
            }
            if (i % 14 == 0) {
                placeLanternPost(level, cx - 3, GROUND_Y, cz - 3);
            }
        }
    }

    // -------------------------------------------------------------------------
    // STAGE 2: WEST STARTING PLAINS & RUINS
    // -------------------------------------------------------------------------
    private static void buildStartingPlains(ServerLevel level) {
        for (int dx = -PLAINS_R; dx <= PLAINS_R; dx++) {
            for (int dz = -PLAINS_R; dz <= PLAINS_R; dz++) {
                double dist = Math.hypot(dx, dz);
                if (dist > PLAINS_R) continue;
                int x = PLAINS_X + dx, z = PLAINS_Z + dz;
                clearAir(level, x, z, GROUND_Y + 1, GROUND_Y + 16);
                setFoundation(level, x, z, GROUND_Y, Blocks.DIRT.defaultBlockState(), Blocks.STONE.defaultBlockState());

                if (Math.abs(dz) <= 2 && dx > -12) {
                    set(level, x, GROUND_Y, z, Blocks.DIRT_PATH.defaultBlockState());
                } else {
                    set(level, x, GROUND_Y, z, Blocks.GRASS_BLOCK.defaultBlockState());
                    int h = Math.abs((x * 73856093) ^ (z * 19349663)) % 40;
                    if (h == 0) set(level, x, GROUND_Y + 1, z, Blocks.POPPY.defaultBlockState());
                    else if (h == 1) set(level, x, GROUND_Y + 1, z, Blocks.DANDELION.defaultBlockState());
                    else if (h == 2) set(level, x, GROUND_Y + 1, z, Blocks.CORNFLOWER.defaultBlockState());
                    else if (h == 3 || h == 4) set(level, x, GROUND_Y + 1, z, Blocks.SHORT_GRASS.defaultBlockState());
                }
            }
        }

        // Weathered Aincrad Ruins & Broken Pillars
        buildRuinArch(level, PLAINS_X - 10, GROUND_Y, PLAINS_Z - 14);
        buildRuinArch(level, PLAINS_X - 16, GROUND_Y, PLAINS_Z + 12);
        buildRuinArch(level, PLAINS_X + 8, GROUND_Y, PLAINS_Z + 16);

        // Trees
        plantSimpleTree(level, PLAINS_X - 20, GROUND_Y, PLAINS_Z - 8, true);
        plantSimpleTree(level, PLAINS_X - 24, GROUND_Y, PLAINS_Z + 14, false);
        plantSimpleTree(level, PLAINS_X + 12, GROUND_Y, PLAINS_Z - 18, true);
        plantSimpleTree(level, PLAINS_X + 14, GROUND_Y, PLAINS_Z + 18, false);

        // Clear & Spawn Floor 1 Starter Mobs (Frenzy Boars + Ruin Kobold Troopers)
        AABB box = new AABB(PLAINS_X - PLAINS_R, GROUND_Y - 2, PLAINS_Z - PLAINS_R,
                PLAINS_X + PLAINS_R, GROUND_Y + 16, PLAINS_Z + PLAINS_R);
        for (Entity e : level.getEntities((Entity) null, box, ent -> ent.getTags().contains(FLOOR1_MOB_TAG))) {
            e.discard();
        }
        spawnFrenzyBoar(level, PLAINS_X - 6, GROUND_Y + 1, PLAINS_Z - 6);
        spawnFrenzyBoar(level, PLAINS_X - 14, GROUND_Y + 1, PLAINS_Z + 5);
        spawnFrenzyBoar(level, PLAINS_X + 4, GROUND_Y + 1, PLAINS_Z + 10);
        spawnKobold(level, PLAINS_X - 18, GROUND_Y + 1, PLAINS_Z - 10, "§eRuin Kobold Trooper", 40.0);
        spawnKobold(level, PLAINS_X - 20, GROUND_Y + 1, PLAINS_Z + 8, "§eRuin Kobold Trooper", 40.0);
    }

    private static void buildRuinArch(ServerLevel level, int rx, int fy, int rz) {
        for (int y = fy + 1; y <= fy + 5; y++) {
            set(level, rx - 2, y, rz, Blocks.MOSSY_STONE_BRICKS.defaultBlockState());
            if (y <= fy + 4) set(level, rx + 2, y, rz, Blocks.STONE_BRICKS.defaultBlockState());
        }
        for (int dx = -2; dx <= 1; dx++) {
            set(level, rx + dx, fy + 5, rz, Blocks.MOSSY_STONE_BRICKS.defaultBlockState());
        }
        set(level, rx, fy + 1, rz + 1, Blocks.MOSSY_COBBLESTONE.defaultBlockState());
    }

    private static void plantSimpleTree(ServerLevel level, int tx, int fy, int tz, boolean oak) {
        BlockState log = oak ? Blocks.OAK_LOG.defaultBlockState() : Blocks.BIRCH_LOG.defaultBlockState();
        BlockState leaves = oak ? Blocks.OAK_LEAVES.defaultBlockState() : Blocks.BIRCH_LEAVES.defaultBlockState();
        for (int y = fy + 1; y <= fy + 4; y++) {
            set(level, tx, y, tz, log);
        }
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = 3; dy <= 5; dy++) {
                    if (dy == 5 && (Math.abs(dx) > 1 || Math.abs(dz) > 1)) continue;
                    if (Math.abs(dx) == 2 && Math.abs(dz) == 2) continue;
                    if (dx == 0 && dz == 0 && dy <= 4) continue;
                    set(level, tx + dx, fy + dy, tz + dz, leaves);
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // STAGE 3: HORUNKA VILLAGE (Cottages, Farms, Well, Windmill)
    // -------------------------------------------------------------------------
    private static void buildHorunkaVillage(ServerLevel level) {
        for (int dx = -HORUNKA_R; dx <= HORUNKA_R; dx++) {
            for (int dz = -HORUNKA_R; dz <= HORUNKA_R; dz++) {
                double dist = Math.hypot(dx, dz);
                if (dist > HORUNKA_R) continue;
                int x = HORUNKA_X + dx, z = HORUNKA_Z + dz;
                clearAir(level, x, z, GROUND_Y + 1, GROUND_Y + 22);
                setFoundation(level, x, z, GROUND_Y, Blocks.DIRT.defaultBlockState(), Blocks.STONE.defaultBlockState());
                if (Math.abs(dx) <= 2 || Math.abs(dz) <= 2 || dist <= 5.5) {
                    set(level, x, GROUND_Y, z, Blocks.DIRT_PATH.defaultBlockState());
                } else {
                    set(level, x, GROUND_Y, z, Blocks.GRASS_BLOCK.defaultBlockState());
                }
            }
        }

        // Village Well at center
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                set(level, HORUNKA_X + dx, GROUND_Y + 1, HORUNKA_Z + dz,
                        (dx == 0 && dz == 0) ? Blocks.WATER.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState());
            }
        }
        set(level, HORUNKA_X - 1, GROUND_Y + 2, HORUNKA_Z - 1, Blocks.OAK_FENCE.defaultBlockState());
        set(level, HORUNKA_X + 1, GROUND_Y + 2, HORUNKA_Z - 1, Blocks.OAK_FENCE.defaultBlockState());
        set(level, HORUNKA_X - 1, GROUND_Y + 2, HORUNKA_Z + 1, Blocks.OAK_FENCE.defaultBlockState());
        set(level, HORUNKA_X + 1, GROUND_Y + 2, HORUNKA_Z + 1, Blocks.OAK_FENCE.defaultBlockState());
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                set(level, HORUNKA_X + dx, GROUND_Y + 3, HORUNKA_Z + dz, Blocks.SPRUCE_SLAB.defaultBlockState());
            }
        }

        // Cottages
        buildMedievalHouse(level, HORUNKA_X - 13, GROUND_Y, HORUNKA_Z - 12, 8, 7, 5, Direction.SOUTH, false);
        buildMedievalHouse(level, HORUNKA_X + 13, GROUND_Y, HORUNKA_Z - 12, 8, 7, 5, Direction.SOUTH, false);
        buildMedievalHouse(level, HORUNKA_X + 13, GROUND_Y, HORUNKA_Z + 13, 8, 8, 5, Direction.NORTH, false);

        // Wheat Farm Plot (South-West)
        for (int dx = -18; dx <= -8; dx++) {
            for (int dz = 7; dz <= 17; dz++) {
                int x = HORUNKA_X + dx, z = HORUNKA_Z + dz;
                if (dx == -13) {
                    set(level, x, GROUND_Y, z, Blocks.WATER.defaultBlockState());
                } else {
                    set(level, x, GROUND_Y, z, Blocks.FARMLAND.defaultBlockState());
                    set(level, x, GROUND_Y + 1, z, Blocks.WHEAT.defaultBlockState());
                }
            }
        }

        // Windmill Tower (South-West hill edge)
        buildWindmill(level, HORUNKA_X - 21, GROUND_Y, HORUNKA_Z + 18);
    }

    private static void buildWindmill(ServerLevel level, int wx, int fy, int wz) {
        for (int y = fy + 1; y <= fy + 13; y++) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (Math.abs(dx) == 2 || Math.abs(dz) == 2) {
                        set(level, wx + dx, y, wz + dz, y <= fy + 4
                                ? Blocks.COBBLESTONE.defaultBlockState()
                                : Blocks.SPRUCE_PLANKS.defaultBlockState());
                    }
                }
            }
        }
        // Windmill sails facing North
        int sy = fy + 10;
        int sz = wz - 3;
        set(level, wx, sy, sz, Blocks.OAK_LOG.defaultBlockState());
        for (int i = 1; i <= 5; i++) {
            set(level, wx, sy + i, sz, Blocks.OAK_FENCE.defaultBlockState());
            set(level, wx + 1, sy + i, sz, Blocks.WHITE_WOOL.defaultBlockState());
            set(level, wx, sy - i, sz, Blocks.OAK_FENCE.defaultBlockState());
            set(level, wx - 1, sy - i, sz, Blocks.WHITE_WOOL.defaultBlockState());
            set(level, wx + i, sy, sz, Blocks.OAK_FENCE.defaultBlockState());
            set(level, wx + i, sy - 1, sz, Blocks.WHITE_WOOL.defaultBlockState());
            set(level, wx - i, sy, sz, Blocks.OAK_FENCE.defaultBlockState());
            set(level, wx - i, sy + 1, sz, Blocks.WHITE_WOOL.defaultBlockState());
        }
    }

    // -------------------------------------------------------------------------
    // STAGE 4: TOLBANA AMPHITHEATER (Tiered Floor 1 Strategy Meeting Arena)
    // -------------------------------------------------------------------------
    private static void buildTolbanaAmphitheater(ServerLevel level) {
        // 1. Tolbana Semi-Circular Open-Air Amphitheater (Ep. 2 & Progressive)
        for (int dx = -TOLBANA_R; dx <= TOLBANA_R; dx++) {
            for (int dz = -TOLBANA_R; dz <= TOLBANA_R; dz++) {
                double dist = Math.hypot(dx, dz);
                if (dist > TOLBANA_R) continue;
                int x = TOLBANA_X + dx, z = TOLBANA_Z + dz;
                clearAir(level, x, z, GROUND_Y + 1, GROUND_Y + 20);
                setFoundation(level, x, z, GROUND_Y, Blocks.STONE_BRICKS.defaultBlockState(), Blocks.STONE.defaultBlockState());

                if (dist <= 9.0) {
                    set(level, x, GROUND_Y, z, dist <= 2.5
                            ? Blocks.GOLD_BLOCK.defaultBlockState()
                            : (((x + z) & 1) == 0 ? Blocks.SMOOTH_QUARTZ.defaultBlockState() : Blocks.POLISHED_DEEPSLATE.defaultBlockState()));
                } else if (dist <= 24.5) {
                    boolean westEntrance = dx < -8 && Math.abs(dz) <= 4;
                    if (westEntrance) {
                        set(level, x, GROUND_Y, z, Blocks.STONE_BRICKS.defaultBlockState());
                    } else {
                        int tier = (int) ((dist - 9.0) / 3.0) + 1;
                        set(level, x, GROUND_Y, z, Blocks.STONE_BRICKS.defaultBlockState());
                        for (int y = GROUND_Y + 1; y <= GROUND_Y + tier; y++) {
                            set(level, x, y, z, y == GROUND_Y + tier
                                    ? Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState()
                                    : Blocks.STONE_BRICKS.defaultBlockState());
                        }
                    }
                } else {
                    set(level, x, GROUND_Y, z, Blocks.GRASS_BLOCK.defaultBlockState());
                }
            }
        }

        // Arched Colonnade Rim (12 Quartz Pillars + Stone Brick Arches + Braziers)
        int colCount = 12;
        int prevPx = 0, prevPz = 0;
        for (int i = 0; i <= colCount; i++) {
            double ang = -Math.PI * 0.78 + i * (Math.PI * 1.56 / colCount);
            int px = TOLBANA_X + (int) Math.round(Math.cos(ang) * 24.5);
            int pz = TOLBANA_Z + (int) Math.round(Math.sin(ang) * 24.5);
            for (int y = GROUND_Y + 1; y <= GROUND_Y + 11; y++) {
                set(level, px, y, pz, Blocks.QUARTZ_PILLAR.defaultBlockState());
            }
            set(level, px, GROUND_Y + 12, pz, Blocks.LANTERN.defaultBlockState());
            if (i > 0) {
                int steps = Math.max(Math.abs(px - prevPx), Math.abs(pz - prevPz));
                for (int s = 1; s < steps; s++) {
                    int ax = (int) Math.round(prevPx + (px - prevPx) * (s / (double) steps));
                    int az = (int) Math.round(prevPz + (pz - prevPz) * (s / (double) steps));
                    set(level, ax, GROUND_Y + 11, az, Blocks.STONE_BRICKS.defaultBlockState());
                    set(level, ax, GROUND_Y + 12, az, Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState());
                }
            }
            prevPx = px;
            prevPz = pz;
        }

        // Diavel's Speaker Podium & Strategy Brazier
        set(level, TOLBANA_X, GROUND_Y + 1, TOLBANA_Z, Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState());
        set(level, TOLBANA_X, GROUND_Y + 2, TOLBANA_Z, Blocks.LECTERN.defaultBlockState());

        // 2. Tolbana Lakeside & Wooden Pier (South-East of Amphitheater)
        int lakeX = TOLBANA_X + 18, lakeZ = TOLBANA_Z + 38;
        for (int dx = -18; dx <= 18; dx++) {
            for (int dz = -14; dz <= 14; dz++) {
                double ld = Math.hypot(dx / 1.25, dz);
                if (ld > 13.5) continue;
                int x = lakeX + dx, z = lakeZ + dz;
                clearAir(level, x, z, GROUND_Y + 1, GROUND_Y + 12);
                if (ld <= 11.5) {
                    set(level, x, GROUND_Y - 2, z, Blocks.SAND.defaultBlockState());
                    set(level, x, GROUND_Y - 1, z, Blocks.WATER.defaultBlockState());
                    set(level, x, GROUND_Y, z, Blocks.WATER.defaultBlockState());
                } else {
                    set(level, x, GROUND_Y, z, Blocks.SAND.defaultBlockState());
                }
            }
        }
        for (int dz = -13; dz <= -4; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                set(level, lakeX + dx, GROUND_Y + 1, lakeZ + dz, Blocks.SPRUCE_PLANKS.defaultBlockState());
            }
        }
        set(level, lakeX - 1, GROUND_Y + 2, lakeZ - 4, Blocks.OAK_FENCE.defaultBlockState());
        set(level, lakeX - 1, GROUND_Y + 3, lakeZ - 4, Blocks.LANTERN.defaultBlockState());

        // 3. Tolbana Inn & Town Houses (North-West of Amphitheater)
        buildMedievalHouse(level, TOLBANA_X - 24, GROUND_Y, TOLBANA_Z - 28, 12, 9, 7, Direction.SOUTH, true);
        buildMedievalHouse(level, TOLBANA_X - 8, GROUND_Y, TOLBANA_Z - 34, 9, 8, 6, Direction.SOUTH, false);
    }

    // -------------------------------------------------------------------------
    // STAGE 5: FLOOR 1 LABYRINTH TOWER & ILLFANG THE KOBOLD LORD BOSS ROOM
    // -------------------------------------------------------------------------
    private static void buildLabyrinthAndBoss(ServerLevel level) {
        int arenaR = 26;
        int roofY = GROUND_Y + 24;
        for (int dx = -LABYRINTH_R; dx <= LABYRINTH_R; dx++) {
            for (int dz = -LABYRINTH_R; dz <= LABYRINTH_R; dz++) {
                double dist = Math.hypot(dx, dz);
                if (dist > LABYRINTH_R) continue;
                int x = LABYRINTH_X + dx, z = LABYRINTH_Z + dz;
                clearAir(level, x, z, GROUND_Y + 1, roofY + 14);
                setFoundation(level, x, z, GROUND_Y, Blocks.DEEPSLATE_BRICKS.defaultBlockState(), Blocks.OBSIDIAN.defaultBlockState());

                if (dist <= arenaR) {
                    boolean redCarpet = (dx + dz == 0 || Math.abs(dx - dz) <= 1) && dx <= 0 && dz >= 0;
                    BlockState floor = redCarpet
                            ? Blocks.RED_GLAZED_TERRACOTTA.defaultBlockState()
                            : (dist <= 4.0 ? Blocks.GOLD_BLOCK.defaultBlockState()
                            : (((x + z) & 1) == 0 ? Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState() : Blocks.DEEPSLATE_BRICKS.defaultBlockState()));
                    set(level, x, GROUND_Y, z, floor);

                    // Vaulted Ceiling with Crossed Stone Ribs & Central Oculus
                    boolean rib = Math.abs(dx) <= 1 || Math.abs(dz) <= 1 || Math.abs(Math.abs(dx) - Math.abs(dz)) <= 1;
                    int archLift = (int) Math.round(Math.max(0.0, (arenaR - dist) * 0.18));
                    if (dist > 5.5) {
                        set(level, x, roofY + archLift, z, rib
                                ? Blocks.POLISHED_BLACKSTONE.defaultBlockState()
                                : (((x + z) & 3) == 0 ? Blocks.CRYING_OBSIDIAN.defaultBlockState() : Blocks.DEEPSLATE_TILES.defaultBlockState()));
                    }
                } else if (dist <= arenaR + 2.5) {
                    // Heavy Double Boss Gate facing the Southwest Labyrinth Road
                    boolean swGate = (dx <= -14 && dz >= 14);
                    for (int y = GROUND_Y + 1; y <= roofY + 3; y++) {
                        if (swGate && y <= GROUND_Y + 9) {
                            if (y == GROUND_Y + 9) set(level, x, y, z, Blocks.IRON_BLOCK.defaultBlockState());
                            continue;
                        }
                        BlockState w = (y == roofY + 3 && ((x + z) & 1) == 0)
                                ? Blocks.DEEPSLATE_BRICK_WALL.defaultBlockState()
                                : (y % 6 == 0 ? Blocks.POLISHED_BLACKSTONE.defaultBlockState() : Blocks.DEEPSLATE_BRICKS.defaultBlockState());
                        set(level, x, y, z, w);
                    }
                } else {
                    set(level, x, GROUND_Y, z, Blocks.COBBLESTONE.defaultBlockState());
                }
            }
        }

        // 4 Towering Outer Gothic Spires around the Labyrinth Tower
        for (int i = 0; i < 4; i++) {
            double ang = i * (Math.PI / 2.0) + (Math.PI / 4.0);
            int sx = LABYRINTH_X + (int) Math.round(Math.cos(ang) * (arenaR + 2));
            int sz = LABYRINTH_Z + (int) Math.round(Math.sin(ang) * (arenaR + 2));
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (Math.abs(dx) == 2 || Math.abs(dz) == 2) {
                        for (int y = GROUND_Y + 1; y <= roofY + 10; y++) {
                            set(level, sx + dx, y, sz + dz, Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
                        }
                    }
                }
            }
            set(level, sx, roofY + 11, sz, Blocks.SOUL_LANTERN.defaultBlockState());
        }

        // 8 Massive 2x2 Gothic Boss Chamber Pillars with Soul Lantern Sconces
        for (int i = 0; i < 8; i++) {
            double ang = i * (Math.PI * 2.0 / 8.0);
            int px = LABYRINTH_X + (int) Math.round(Math.cos(ang) * 16.5);
            int pz = LABYRINTH_Z + (int) Math.round(Math.sin(ang) * 16.5);
            for (int ox = 0; ox <= 1; ox++) {
                for (int oz = 0; oz <= 1; oz++) {
                    for (int y = GROUND_Y + 1; y < roofY + 2; y++) {
                        set(level, px + ox, y, pz + oz, (y == GROUND_Y + 10)
                                ? Blocks.SOUL_LANTERN.defaultBlockState()
                                : Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
                    }
                }
            }
        }

        // Illfang's Raised Boss Throne Dais & Floor 2 Teleport Gate (North-East side)
        int daisX = LABYRINTH_X + 12, daisZ = LABYRINTH_Z - 12;
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                set(level, daisX + dx, GROUND_Y + 1, daisZ + dz,
                        (Math.abs(dx) <= 1 && Math.abs(dz) <= 1)
                                ? Blocks.GOLD_BLOCK.defaultBlockState()
                                : Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
            }
        }
        // Floor 2 Teleport Gate Arch behind the Boss Dais
        for (int o = -3; o <= 3; o++) {
            int gx = daisX + o, gz = daisZ - 5;
            if (Math.abs(o) == 3) {
                for (int y = GROUND_Y + 2; y <= GROUND_Y + 9; y++) {
                    set(level, gx, y, gz, Blocks.QUARTZ_PILLAR.defaultBlockState());
                }
            } else {
                set(level, gx, GROUND_Y + 9, gz, Blocks.SEA_LANTERN.defaultBlockState());
                for (int y = GROUND_Y + 2; y <= GROUND_Y + 8; y++) {
                    set(level, gx, y, gz, Blocks.LIGHT_BLUE_STAINED_GLASS_PANE.defaultBlockState());
                }
            }
        }

        // Spawn Illfang the Kobold Lord + 2 Ruin Kobold Sentinels
        respawnBoss(level);
    }

    public static void respawnBoss(ServerLevel level) {
        AABB box = new AABB(LABYRINTH_X - 30, GROUND_Y - 2, LABYRINTH_Z - 30,
                LABYRINTH_X + 30, GROUND_Y + 26, LABYRINTH_Z + 30);
        for (Entity e : level.getEntities((Entity) null, box, ent -> ent.getTags().contains(FLOOR1_BOSS_TAG))) {
            e.discard();
        }

        IllfangBossEntity illfang = new IllfangBossEntity(SaoEntities.ILLFANG_BOSS, level);
        if (illfang != null) {
            illfang.moveTo(LABYRINTH_X + 6.5, GROUND_Y + 1.0, LABYRINTH_Z - 6.5, 135.0F, 0.0F);
            illfang.setCustomName(Component.literal("§4§l[Boss] Illfang the Kobold Lord"));
            illfang.setCustomNameVisible(true);
            illfang.setPersistenceRequired();
            illfang.addTag(FLOOR1_BOSS_TAG);
            level.addFreshEntity(illfang);
        }

        spawnKobold(level, LABYRINTH_X + 10.5, GROUND_Y + 1.0, LABYRINTH_Z - 1.5, "§cRuin Kobold Sentinel", 80.0);
        spawnKobold(level, LABYRINTH_X + 1.5, GROUND_Y + 1.0, LABYRINTH_Z - 10.5, "§cRuin Kobold Sentinel", 80.0);
    }

    // -------------------------------------------------------------------------
    // HELPERS
    // -------------------------------------------------------------------------
    private static void spawnFrenzyBoar(ServerLevel level, double x, double y, double z) {
        Pig boar = new Pig(EntityType.PIG, level);
        if (boar == null) return;
        boar.moveTo(x, y, z, 0.0F, 0.0F);
        boar.setCustomName(Component.literal("§cFrenzy Boar"));
        boar.setCustomNameVisible(true);
        boar.setPersistenceRequired();
        boar.addTag(FLOOR1_MOB_TAG);
        level.addFreshEntity(boar);
    }

    private static void spawnKobold(ServerLevel level, double x, double y, double z, String name, double hp) {
        Husk kobold = new Husk(EntityType.HUSK, level);
        if (kobold == null) return;
        kobold.moveTo(x, y, z, 0.0F, 0.0F);
        kobold.setCustomName(Component.literal(name));
        kobold.setCustomNameVisible(true);
        kobold.setPersistenceRequired();
        kobold.addTag(hp >= 80.0 ? FLOOR1_BOSS_TAG : FLOOR1_MOB_TAG);
        if (kobold.getAttribute(Attributes.MAX_HEALTH) != null) {
            kobold.getAttribute(Attributes.MAX_HEALTH).setBaseValue(hp);
        }
        kobold.setHealth((float) hp);
        kobold.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
        kobold.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        kobold.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.CHAINMAIL_CHESTPLATE));
        kobold.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
        level.addFreshEntity(kobold);
    }

    private static void placeLanternPost(ServerLevel level, int x, int fy, int z) {
        set(level, x, fy + 1, z, Blocks.STONE_BRICK_WALL.defaultBlockState());
        set(level, x, fy + 2, z, Blocks.OAK_FENCE.defaultBlockState());
        set(level, x, fy + 3, z, Blocks.OAK_FENCE.defaultBlockState());
        set(level, x, fy + 4, z, Blocks.LANTERN.defaultBlockState());
    }

    private static void clearAir(ServerLevel level, int x, int z, int yFrom, int yTo) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = yFrom; y <= yTo; y++) {
            pos.set(x, y, z);
            if (!level.getBlockState(pos).isAir()) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }

    private static void setFoundation(ServerLevel level, int x, int z, int fy, BlockState sub1, BlockState sub2) {
        set(level, x, fy - 1, z, sub1);
        set(level, x, fy - 2, z, sub2);
    }

    private static void set(ServerLevel level, int x, int y, int z, BlockState state) {
        level.setBlock(new BlockPos(x, y, z), state, 2);
    }
}
