package com.aincrad.ui.world;

import com.aincrad.ui.entity.IllfangBossEntity;
import com.aincrad.ui.entity.SaoDummyEntity;
import com.aincrad.ui.entity.SaoEntities;
import com.aincrad.ui.item.SaoClassWeapons;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;

import java.util.Set;

/**
 * Builds the SAO: Aincrad Training Arena (Fabric 1.21.4):
 * - Humanoid Training Dummies, Parry Trainer, Target Dummy, Illfang the Kobold Lord Boss,
 *   and an Arsenal Chest containing all SAO class weapons.
 */
public final class SaoArenaBuilder {
    public static final int CENTER_X = 0;
    public static final int FLOOR_Y = 64;
    public static final int CENTER_Z = 0;
    public static final int RADIUS = 24;
    private static final String DUMMY_TAG = "sao_arena_dummy";

    private SaoArenaBuilder() {}

    public static void registerCommands(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("saoarena")
                .executes(ctx -> {
                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                    ServerLevel level = sp.serverLevel();
                    buildArena(level, CENTER_X, FLOOR_Y, CENTER_Z, true);
                    sp.teleportTo(level, CENTER_X + 0.5, FLOOR_Y + 1.0, CENTER_Z + 16.5, Set.of(), 180.0F, 0.0F, false);
                    sp.displayClientMessage(Component.literal("§6[SAO Arena] §fArena de Treino pronta! Baú com as armas à entrada."), false);
                    return 1;
                })
                .then(Commands.literal("dummies").executes(ctx -> {
                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                    ServerLevel level = sp.serverLevel();
                    respawnDummies(level, CENTER_X, FLOOR_Y, CENTER_Z);
                    sp.displayClientMessage(Component.literal("§6[SAO Arena] §fTraining Dummies repostos!"), false);
                    return 1;
                })));
    }

    public static void onPlayerLoggedIn(ServerPlayer sp) {
        ServerLevel level = sp.serverLevel();
        String worldName = level.getServer().getWorldData().getLevelName();
        if (!"SAO Training Arena".equalsIgnoreCase(worldName)) return;

        BlockPos centerBlock = new BlockPos(CENTER_X, FLOOR_Y, CENTER_Z);
        if (!level.getBlockState(centerBlock).is(Blocks.SEA_LANTERN)) {
            buildArena(level, CENTER_X, FLOOR_Y, CENTER_Z, true);
            level.setDefaultSpawnPos(new BlockPos(CENTER_X, FLOOR_Y + 1, CENTER_Z + 16), 180.0F);
            sp.teleportTo(level, CENTER_X + 0.5, FLOOR_Y + 1.0, CENTER_Z + 16.5, Set.of(), 180.0F, 0.0F, false);
            sp.displayClientMessage(Component.literal("§6[SAO: Aincrad] §fBem-vindo à Arena de Treino! Usa §e/saoarena dummies §fpara repor os dummies."), false);
        } else {
            AABB box = new AABB(CENTER_X - RADIUS - 5, FLOOR_Y - 4, CENTER_Z - RADIUS - 5,
                    CENTER_X + RADIUS + 5, FLOOR_Y + 20, CENTER_Z + RADIUS + 5);
            if (level.getEntitiesOfClass(IllfangBossEntity.class, box).isEmpty()) {
                spawnArenaIllfang(level, CENTER_X, FLOOR_Y, CENTER_Z);
            }
        }
    }

    public static void buildArena(ServerLevel level, int cx, int fy, int cz, boolean configureRules) {
        if (configureRules) {
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            level.setDayTime(6000L);
            level.setWeatherParameters(1000000, 0, false, false);
        }

        int clearR = RADIUS + 4;
        for (int dx = -clearR; dx <= clearR; dx++) {
            for (int dz = -clearR; dz <= clearR; dz++) {
                double dist = Math.hypot(dx, dz);
                if (dist > clearR) continue;
                int x = cx + dx;
                int z = cz + dz;

                for (int y = fy + 1; y <= fy + 26; y++) {
                    level.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 2);
                }

                if (dist <= RADIUS + 2) {
                    level.setBlock(new BlockPos(x, fy - 1, z), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 2);
                    level.setBlock(new BlockPos(x, fy - 2, z), Blocks.STONE.defaultBlockState(), 2);
                }

                if (dist <= RADIUS) {
                    var floorState = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
                    if (dx == 0 && dz == 0) {
                        floorState = Blocks.SEA_LANTERN.defaultBlockState();
                    } else if (dist <= 2.2) {
                        floorState = Blocks.GOLD_BLOCK.defaultBlockState();
                    } else if (dist <= 5.5) {
                        floorState = Blocks.SMOOTH_QUARTZ.defaultBlockState();
                    } else if (Math.abs(dist - 12.0) < 0.75 || Math.abs(dist - 20.0) < 0.75) {
                        floorState = Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState();
                    } else if (Math.abs(dx) == 0 || Math.abs(dz) == 0) {
                        floorState = (Math.abs(dx + dz) % 4 == 0)
                                ? Blocks.SEA_LANTERN.defaultBlockState()
                                : Blocks.SMOOTH_QUARTZ.defaultBlockState();
                    } else if (((x + z) & 1) == 0 && dist < 19.5) {
                        floorState = Blocks.STONE_BRICKS.defaultBlockState();
                    }
                    level.setBlock(new BlockPos(x, fy, z), floorState, 2);
                }

                if (dist > RADIUS && dist <= RADIUS + 1.2) {
                    level.setBlock(new BlockPos(x, fy, z), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 2);
                    level.setBlock(new BlockPos(x, fy + 1, z), Blocks.POLISHED_DEEPSLATE.defaultBlockState(), 2);
                    level.setBlock(new BlockPos(x, fy + 2, z), Blocks.DEEPSLATE_BRICK_WALL.defaultBlockState(), 2);
                } else if (dist > RADIUS + 1.2 && dist <= RADIUS + 2.5) {
                    level.setBlock(new BlockPos(x, fy, z), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 2);
                    level.setBlock(new BlockPos(x, fy + 1, z), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 2);
                    level.setBlock(new BlockPos(x, fy + 2, z), Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState(), 2);
                }
            }
        }

        for (int i = 0; i < 12; i++) {
            double ang = i * (Math.PI * 2.0 / 12.0);
            int px = cx + (int) Math.round(Math.cos(ang) * (RADIUS + 1.0));
            int pz = cz + (int) Math.round(Math.sin(ang) * (RADIUS + 1.0));
            for (int y = fy + 1; y <= fy + 8; y++) {
                level.setBlock(new BlockPos(px, y, pz), Blocks.QUARTZ_PILLAR.defaultBlockState(), 2);
            }
            level.setBlock(new BlockPos(px, fy + 9, pz), Blocks.GOLD_BLOCK.defaultBlockState(), 2);
            level.setBlock(new BlockPos(px, fy + 10, pz), Blocks.SEA_LANTERN.defaultBlockState(), 2);
            level.setBlock(new BlockPos(px, fy + 11, pz), Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState(), 2);
        }

        BlockPos chestPos = new BlockPos(cx, fy + 1, cz + 19);
        level.setBlock(new BlockPos(cx - 1, fy + 1, cz + 19), Blocks.QUARTZ_PILLAR.defaultBlockState(), 2);
        level.setBlock(new BlockPos(cx + 1, fy + 1, cz + 19), Blocks.QUARTZ_PILLAR.defaultBlockState(), 2);
        level.setBlock(new BlockPos(cx - 1, fy + 2, cz + 19), Blocks.LANTERN.defaultBlockState(), 2);
        level.setBlock(new BlockPos(cx + 1, fy + 2, cz + 19), Blocks.LANTERN.defaultBlockState(), 2);
        level.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), 3);
        if (level.getBlockEntity(chestPos) instanceof ChestBlockEntity chest) {
            ItemStack[] weapons = new ItemStack[] {
                    new ItemStack(SaoClassWeapons.SAO_ONE_HANDED_SWORD),
                    new ItemStack(SaoClassWeapons.SAO_DARK_REPULSER),
                    new ItemStack(SaoClassWeapons.SAO_ONE_HANDED_DAGGER),
                    new ItemStack(SaoClassWeapons.SAO_KATANA),
                    new ItemStack(SaoClassWeapons.SAO_GREATSWORD),
                    new ItemStack(SaoClassWeapons.SAO_GREATAXE),
                    new ItemStack(SaoClassWeapons.SAO_SPEAR),
                    new ItemStack(SaoClassWeapons.SAO_SCYTHE),
                    new ItemStack(SaoClassWeapons.SAO_RAPIER)
            };
            for (int i = 0; i < weapons.length; i++) {
                chest.setItem(i, weapons[i]);
            }
            chest.setChanged();
        }

        respawnDummies(level, cx, fy, cz);
    }

    public static void respawnDummies(ServerLevel level, int cx, int fy, int cz) {
        AABB box = new AABB(cx - RADIUS - 5, fy - 4, cz - RADIUS - 5, cx + RADIUS + 5, fy + 20, cz + RADIUS + 5);
        for (Entity e : level.getEntities((Entity) null, box, ent -> ent.getTags().contains(DUMMY_TAG))) {
            e.discard();
        }

        spawnHumanoidDummy(level, cx + 0.5, fy + 1.0, cz + 0.5, 0.0F,
                "§6§lSAO Training Dummy", false, Items.IRON_HELMET);
        spawnHumanoidDummy(level, cx - 10.5, fy + 1.0, cz - 2.5, -90.0F,
                "§eAoE Dummy #1", false, Items.CHAINMAIL_HELMET);
        spawnHumanoidDummy(level, cx - 10.5, fy + 1.0, cz + 0.5, -90.0F,
                "§eAoE Dummy #2", false, Items.CHAINMAIL_HELMET);
        spawnHumanoidDummy(level, cx - 10.5, fy + 1.0, cz + 3.5, -90.0F,
                "§eAoE Dummy #3", false, Items.CHAINMAIL_HELMET);
        spawnHumanoidDummy(level, cx + 10.5, fy + 1.0, cz + 0.5, 90.0F,
                "§c§lParry Trainer", true, Items.GOLDEN_HELMET);

        SaoDummyEntity dps = new SaoDummyEntity(SaoEntities.TARGET_DUMMY, level);
        dps.moveTo(cx + 0.5, fy + 1.0, cz - 10.5, 0.0F, 0.0F);
        dps.addTag(DUMMY_TAG);
        level.addFreshEntity(dps);

        spawnArenaIllfang(level, cx, fy, cz);
    }

    private static void spawnArenaIllfang(ServerLevel level, int cx, int fy, int cz) {
        IllfangBossEntity illfang = new IllfangBossEntity(SaoEntities.ILLFANG_BOSS, level);
        illfang.moveTo(cx + 0.5, fy + 1.0, cz - 15.5, 0.0F, 0.0F);
        illfang.setCustomName(Component.literal("§4§l[Boss] Illfang the Kobold Lord"));
        illfang.setCustomNameVisible(true);
        illfang.setPersistenceRequired();
        illfang.addTag(DUMMY_TAG);
        level.addFreshEntity(illfang);
    }

    private static void spawnHumanoidDummy(ServerLevel level, double x, double y, double z, float yaw,
                                           String name, boolean parryTrainer, net.minecraft.world.item.Item helmet) {
        Husk dummy = new Husk(EntityType.HUSK, level);
        dummy.moveTo(x, y, z, yaw, 0.0F);
        dummy.setYHeadRot(yaw);
        dummy.setYBodyRot(yaw);
        dummy.setCustomName(Component.literal(name));
        dummy.setCustomNameVisible(true);
        dummy.setPersistenceRequired();
        dummy.addTag(DUMMY_TAG);

        if (dummy.getAttribute(Attributes.MAX_HEALTH) != null) {
            dummy.getAttribute(Attributes.MAX_HEALTH).setBaseValue(10000.0);
        }
        dummy.setHealth(10000.0F);

        if (parryTrainer) {
            if (dummy.getAttribute(Attributes.MOVEMENT_SPEED) != null) {
                dummy.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.16);
            }
            if (dummy.getAttribute(Attributes.FOLLOW_RANGE) != null) {
                dummy.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(10.0);
            }
            if (dummy.getAttribute(Attributes.ATTACK_DAMAGE) != null) {
                dummy.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(1.0);
            }
            dummy.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            dummy.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
        } else {
            if (dummy.getAttribute(Attributes.MOVEMENT_SPEED) != null) {
                dummy.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
            }
            if (dummy.getAttribute(Attributes.FOLLOW_RANGE) != null) {
                dummy.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(0.0);
            }
            if (dummy.getAttribute(Attributes.ATTACK_DAMAGE) != null) {
                dummy.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(0.0);
            }
        }

        dummy.setItemSlot(EquipmentSlot.HEAD, new ItemStack(helmet));
        dummy.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        dummy.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
        dummy.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
        dummy.setDropChance(EquipmentSlot.HEAD, 0.0F);
        dummy.setDropChance(EquipmentSlot.CHEST, 0.0F);
        dummy.setDropChance(EquipmentSlot.LEGS, 0.0F);
        dummy.setDropChance(EquipmentSlot.FEET, 0.0F);

        dummy.addEffect(new MobEffectInstance(MobEffects.REGENERATION, Integer.MAX_VALUE, 5, false, false));
        level.addFreshEntity(dummy);
    }
}
