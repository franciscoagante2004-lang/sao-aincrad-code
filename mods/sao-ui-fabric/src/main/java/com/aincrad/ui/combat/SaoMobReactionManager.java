package com.aincrad.ui.combat;

import com.aincrad.engine.skill.SaoEntityState;
import com.aincrad.ui.SaoUiFabricMod;
import com.aincrad.ui.client.SaoCombatVfxRenderer;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Epic-Fight-style Mob Hitstun, Stagger & Knockdown manager (Server + Client).
 */
public final class SaoMobReactionManager {
    public record S2CMobReaction(int entityId, int stunTicks, boolean knockdown,
                                 double hitX, double hitY, double hitZ,
                                 float dirX, float dirY, float dirZ,
                                 float hitSize, int hitColor) implements CustomPacketPayload {
        public static final Type<S2CMobReaction> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(SaoUiFabricMod.MOD_ID, "mob_reaction"));
        public static final StreamCodec<RegistryFriendlyByteBuf, S2CMobReaction> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.entityId());
                    buf.writeVarInt(p.stunTicks());
                    buf.writeBoolean(p.knockdown());
                    buf.writeDouble(p.hitX());
                    buf.writeDouble(p.hitY());
                    buf.writeDouble(p.hitZ());
                    buf.writeFloat(p.dirX());
                    buf.writeFloat(p.dirY());
                    buf.writeFloat(p.dirZ());
                    buf.writeFloat(p.hitSize());
                    buf.writeInt(p.hitColor());
                },
                buf -> new S2CMobReaction(buf.readVarInt(), buf.readVarInt(), buf.readBoolean(),
                        buf.readDouble(), buf.readDouble(), buf.readDouble(),
                        buf.readFloat(), buf.readFloat(), buf.readFloat(),
                        buf.readFloat(), buf.readInt())
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static final class ClientReaction {
        public long startMs;
        public long untilMs;
        public long totalMs;
        public boolean knockdown;
        public String clipPath;
    }

    private static final Map<Integer, Mob> STUNNED_MOBS = new ConcurrentHashMap<>();
    private static final Map<Integer, ClientReaction> CLIENT_REACTIONS = new ConcurrentHashMap<>();
    private static final ThreadLocal<Integer> CURRENT_RENDER_ENTITY_ID = new ThreadLocal<>();

    public static void setCurrentRenderEntityId(int id) {
        CURRENT_RENDER_ENTITY_ID.set(id);
    }

    public static int getCurrentRenderEntityId() {
        Integer id = CURRENT_RENDER_ENTITY_ID.get();
        return id != null ? id : -1;
    }

    private SaoMobReactionManager() {}

    public static void onMobHit(LivingEntity target, int stunTicks, boolean knockdown,
                                double hitX, double hitY, double hitZ,
                                float dirX, float dirY, float dirZ,
                                float hitSize, int hitColor) {
        if (target instanceof Mob mob && stunTicks > 0) {
            STUNNED_MOBS.put(mob.getId(), mob);
            mob.getNavigation().stop();
            mob.setTarget(null);
        }
        S2CMobReaction pkt = new S2CMobReaction(target.getId(), stunTicks, knockdown, hitX, hitY, hitZ, dirX, dirY, dirZ, hitSize, hitColor);
        if (target instanceof ServerPlayer sp) {
            ServerPlayNetworking.send(sp, pkt);
        }
        for (ServerPlayer watcher : PlayerLookup.tracking(target)) {
            ServerPlayNetworking.send(watcher, pkt);
        }
    }

    public static void tickServer() {
        if (STUNNED_MOBS.isEmpty()) return;
        Iterator<Map.Entry<Integer, Mob>> it = STUNNED_MOBS.entrySet().iterator();
        while (it.hasNext()) {
            Mob mob = it.next().getValue();
            if (mob == null || !mob.isAlive() || mob.isRemoved()) {
                it.remove();
                continue;
            }
            SaoEntityState st = SaoEntityState.get(mob);
            if (st.stunTicks > 0) {
                st.stunTicks--;
                mob.getNavigation().stop();
                Vec3 dm = mob.getDeltaMovement();
                mob.setDeltaMovement(dm.x * 0.72, dm.y, dm.z * 0.72);
                if (st.stunTicks == 0) {
                    st.knockdown = false;
                    it.remove();
                }
            } else {
                st.knockdown = false;
                it.remove();
            }
        }
    }

    public static void handleClientPacket(S2CMobReaction pkt) {
        if (pkt.hitSize() > 0.0F) {
            SaoCombatVfxRenderer.spawnExactHitVfx(pkt.entityId(), pkt.hitX(), pkt.hitY(), pkt.hitZ(),
                    pkt.dirX(), pkt.dirY(), pkt.dirZ());
        }
        if (pkt.stunTicks() > 0) {
            ClientReaction cr = CLIENT_REACTIONS.computeIfAbsent(pkt.entityId(), id -> new ClientReaction());
            long ms = pkt.stunTicks() * 50L;
            long now = System.currentTimeMillis();
            cr.startMs = now;
            cr.totalMs = ms;
            cr.untilMs = now + ms;
            cr.knockdown = pkt.knockdown();
            cr.clipPath = pkt.knockdown() ? "ef/combat/knockdown"
                    : (pkt.stunTicks() >= 12 ? "ef/combat/hit_long" : "ef/combat/hit_short");
        }
    }

    public static ClientReaction getClientReaction(int entityId) {
        ClientReaction cr = CLIENT_REACTIONS.get(entityId);
        if (cr == null) return null;
        if (System.currentTimeMillis() >= cr.untilMs) {
            CLIENT_REACTIONS.remove(entityId);
            return null;
        }
        return cr;
    }

    public static float getClientReactionProgress01(ClientReaction cr) {
        if (cr == null || cr.totalMs <= 0L) return 0.0F;
        long elapsed = System.currentTimeMillis() - cr.startMs;
        return Math.max(0.0F, Math.min(1.0F, elapsed / (float) cr.totalMs));
    }

    public static float getClientStaggerTiltDeg(int entityId) {
        ClientReaction cr = CLIENT_REACTIONS.get(entityId);
        if (cr == null) return 0.0F;
        long rem = cr.untilMs - System.currentTimeMillis();
        if (rem <= 0L) {
            CLIENT_REACTIONS.remove(entityId);
            return 0.0F;
        }
        float frac = Math.min(1.0F, rem / (float) Math.max(50L, cr.totalMs));
        return cr.knockdown ? (75.0F * Math.min(1.0F, frac * 1.4F)) : (26.0F * frac);
    }
}
