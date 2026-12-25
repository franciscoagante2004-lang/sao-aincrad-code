package com.aincrad.ui.combat;

import com.aincrad.engine.skill.SaoEntityState;
import com.aincrad.ui.SaoUiFabricMod;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.storage.LevelResource;

import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-authoritative RPG Stats & Level Progression for SAO: Aincrad:
 * - +2 Max HP per Level (+2 per VIT)
 * - +1.5 Max Stamina per Level (+2.5 per STAM)
 * - Movement Speed & Attack Speed scale with both Level and AGI
 * - Attack Damage scales with STR (+0.5 per STR)
 * - Persists per-UUID in world save folder (`saoui_player_stats.json`)
 */
public final class SaoPlayerStatsManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Map<UUID, StatProfile> PROFILES = new ConcurrentHashMap<>();
    private static Path savePath = null;
    private static boolean dirty = false;

    private static final ResourceLocation MOD_HP_ID   = ResourceLocation.fromNamespaceAndPath(SaoUiFabricMod.MOD_ID, "sao_stat_hp");
    private static final ResourceLocation MOD_ATK_ID  = ResourceLocation.fromNamespaceAndPath(SaoUiFabricMod.MOD_ID, "sao_stat_atk");
    private static final ResourceLocation MOD_DEF_ID  = ResourceLocation.fromNamespaceAndPath(SaoUiFabricMod.MOD_ID, "sao_stat_def");
    private static final ResourceLocation MOD_SPD_ID  = ResourceLocation.fromNamespaceAndPath(SaoUiFabricMod.MOD_ID, "sao_stat_spd");
    private static final ResourceLocation MOD_ASPD_ID = ResourceLocation.fromNamespaceAndPath(SaoUiFabricMod.MOD_ID, "sao_stat_aspd");

    public static final class StatProfile {
        public int lastLevel = 1;
        public int statPoints = 0;
        public int str = 1;
        public int vit = 1;
        public int agi = 1;
        public int stam = 1;
        public int col = 0;
    }

    public record C2SAllocateStat(int statIdx) implements CustomPacketPayload {
        public static final Type<C2SAllocateStat> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(SaoUiFabricMod.MOD_ID, "allocate_stat"));
        public static final StreamCodec<RegistryFriendlyByteBuf, C2SAllocateStat> CODEC = StreamCodec.of(
                (buf, p) -> buf.writeVarInt(p.statIdx()),
                buf -> new C2SAllocateStat(buf.readVarInt())
        );
        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record S2CStatsSync(int level, int statPoints, int str, int vit, int agi, int stam, int col, float maxStamina) implements CustomPacketPayload {
        public static final Type<S2CStatsSync> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(SaoUiFabricMod.MOD_ID, "stats_sync"));
        public static final StreamCodec<RegistryFriendlyByteBuf, S2CStatsSync> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.level());
                    buf.writeVarInt(p.statPoints());
                    buf.writeVarInt(p.str());
                    buf.writeVarInt(p.vit());
                    buf.writeVarInt(p.agi());
                    buf.writeVarInt(p.stam());
                    buf.writeVarInt(p.col());
                    buf.writeFloat(p.maxStamina());
                },
                buf -> new S2CStatsSync(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                        buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readFloat())
        );
        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    private SaoPlayerStatsManager() {}

    public static void onServerStarted(MinecraftServer server) {
        PROFILES.clear();
        savePath = server.getWorldPath(LevelResource.ROOT).resolve("saoui_player_stats.json");
        if (Files.exists(savePath)) {
            try {
                Type mapType = new TypeToken<Map<UUID, StatProfile>>() {}.getType();
                Map<UUID, StatProfile> loaded = GSON.fromJson(Files.readString(savePath), mapType);
                if (loaded != null) PROFILES.putAll(loaded);
            } catch (Exception ignored) {}
        }
        dirty = false;
    }

    public static void saveIfDirty() {
        if (!dirty || savePath == null) return;
        dirty = false;
        try {
            Files.writeString(savePath, GSON.toJson(PROFILES));
        } catch (Exception ignored) {}
    }

    public static StatProfile get(UUID uuid) {
        return PROFILES.computeIfAbsent(uuid, k -> new StatProfile());
    }

    public static void addCol(ServerPlayer player, int amount) {
        if (amount <= 0) return;
        get(player.getUUID()).col += amount;
        dirty = true;
        syncToClient(player);
    }

    public static void allocateStat(ServerPlayer player, int statIdx) {
        StatProfile p = get(player.getUUID());
        if (p.statPoints <= 0) return;
        switch (statIdx) {
            case 0 -> p.str++;
            case 1 -> {
                p.vit++;
                player.heal(2.0F);
            }
            case 2 -> p.agi++;
            case 3 -> p.stam++;
            default -> { return; }
        }
        p.statPoints--;
        dirty = true;
        applyAttributesAndStamina(player, p);
        syncToClient(player);
    }

    public static void tickPlayer(ServerPlayer player) {
        StatProfile p = get(player.getUUID());
        int curLv = Math.max(1, player.experienceLevel + 1);
        boolean changed = false;
        if (curLv > p.lastLevel) {
            int gained = curLv - p.lastLevel;
            p.statPoints += gained * 3;
            p.lastLevel = curLv;
            dirty = true;
            changed = true;
            player.heal(gained * 2.0F);
        } else if (curLv < p.lastLevel) {
            p.lastLevel = curLv;
            dirty = true;
            changed = true;
        }
        applyAttributesAndStamina(player, p);

        // Out-of-battle-mode passive HP regeneration (5s without attacking, guarding, or taking damage)
        if (player.isAlive() && player.getHealth() < player.getMaxHealth() && player.tickCount % 10 == 0) {
            SaoEntityState st = SaoEntityState.get(player);
            boolean inCombat = st.combatTicks > 0 || st.activePhase != null || st.guarding || st.stunTicks > 0;
            if (!inCombat) {
                float regen = Math.max(0.75F, player.getMaxHealth() * 0.025F);
                player.heal(regen);
            }
        }

        if (changed) {
            syncToClient(player);
        }
        if (dirty && player.tickCount % 100 == 0) {
            saveIfDirty();
        }
    }

    public static void applyAttributesAndStamina(ServerPlayer player, StatProfile p) {
        int lv = Math.max(1, player.experienceLevel + 1);

        // +2 HP per level + 2 HP per VIT
        double hpBonus = (lv - 1) * 2.0 + (p.vit - 1) * 2.0;
        setModifier(player.getAttribute(Attributes.MAX_HEALTH), MOD_HP_ID, hpBonus, AttributeModifier.Operation.ADD_VALUE);

        // +0.5 ATK per STR
        double atkBonus = (p.str - 1) * 0.5;
        setModifier(player.getAttribute(Attributes.ATTACK_DAMAGE), MOD_ATK_ID, atkBonus, AttributeModifier.Operation.ADD_VALUE);

        // +0.35 Armor per VIT
        double defBonus = (p.vit - 1) * 0.35;
        setModifier(player.getAttribute(Attributes.ARMOR), MOD_DEF_ID, defBonus, AttributeModifier.Operation.ADD_VALUE);

        // Sprint-only Movement Speed scales with Level (+0.8%/lv) and AGI (+2.2%/pt)
        double spdBonus = player.isSprinting() ? ((lv - 1) * 0.008 + (p.agi - 1) * 0.022) : 0.0;
        setModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), MOD_SPD_ID, spdBonus, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

        // Remove any legacy Attack Speed modifier (AGI only boosts Movement Speed)
        setModifier(player.getAttribute(Attributes.ATTACK_SPEED), MOD_ASPD_ID, 0.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

        // Stamina scales with Level (+1.5/lv) and STAM (+2.5/pt)
        float maxStam = computeMaxStamina(lv, p.stam);
        SaoEntityState st = SaoEntityState.get(player);
        st.maxStamina = maxStam;
        st.staminaRegenBonus = (p.stam - 1) * 0.015F + (lv - 1) * 0.004F;
        if (st.stamina > maxStam) st.stamina = maxStam;
    }

    public static float computeMaxStamina(int level, int stamStat) {
        return 15.0F + Math.max(0, level - 1) * 1.5F + Math.max(0, stamStat - 1) * 2.5F;
    }

    public static void syncToClient(ServerPlayer player) {
        StatProfile p = get(player.getUUID());
        int lv = Math.max(1, player.experienceLevel + 1);
        float maxStam = computeMaxStamina(lv, p.stam);
        ServerPlayNetworking.send(player, new S2CStatsSync(lv, p.statPoints, p.str, p.vit, p.agi, p.stam, p.col, maxStam));
    }

    private static void setModifier(AttributeInstance inst, ResourceLocation id, double value, AttributeModifier.Operation op) {
        if (inst == null) return;
        AttributeModifier existing = inst.getModifier(id);
        if (Math.abs(value) < 1e-4) {
            if (existing != null) inst.removeModifier(id);
            return;
        }
        if (existing != null) {
            if (Math.abs(existing.amount() - value) < 1e-4 && existing.operation() == op) return;
            inst.removeModifier(id);
        }
        inst.addTransientModifier(new AttributeModifier(id, value, op));
    }
}
