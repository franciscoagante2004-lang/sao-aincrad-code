package com.aincrad.ui;

import com.aincrad.engine.combat.SaoWeaponCapabilities;
import com.aincrad.engine.combat.WeaponCapability;
import com.aincrad.engine.skill.SaoEntityState;
import com.aincrad.ui.combat.FastFlyCommand;
import com.aincrad.ui.combat.SaoMobReactionManager;
import com.aincrad.ui.combat.SaoPlayerStatsManager;
import com.aincrad.ui.combat.SaoSheathManager;
import com.aincrad.ui.entity.SaoEntities;
import com.aincrad.ui.item.SaoClassWeapons;
import com.aincrad.ui.world.SaoArenaBuilder;
import com.aincrad.ui.world.SaoFloor1Builder;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.world.entity.Mob;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.component.CustomData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SaoUiFabricMod implements ModInitializer {
    public static final String MOD_ID = "saoui";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    private static final ResourceLocation GUARD_SLOW_ID = ResourceLocation.fromNamespaceAndPath(MOD_ID, "guard_slow");

    public record C2SCombatAction(int action, int param) implements CustomPacketPayload {
        public static final Type<C2SCombatAction> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(MOD_ID, "combat_action"));
        public static final StreamCodec<RegistryFriendlyByteBuf, C2SCombatAction> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, C2SCombatAction::action,
                ByteBufCodecs.VAR_INT, C2SCombatAction::param,
                C2SCombatAction::new
        );
        public static final int ACTION_ATTACK = 1;
        public static final int ACTION_INNATE = 2;
        public static final int ACTION_GUARD_START = 3;
        public static final int ACTION_GUARD_STOP = 4;
        public static final int ACTION_TOGGLE_ALT = 5;
        public static final int ACTION_DODGE = 6;
        public static final int ACTION_SHEATH = 7;
        public static final int ACTION_CHARGE_START = 8;
        public static final int ACTION_CHARGE_RELEASE = 9;

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record S2CKillResult(int entityId, double x, double y, double z, int exp, int col) implements CustomPacketPayload {
        public static final Type<S2CKillResult> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(MOD_ID, "kill_result"));
        public static final StreamCodec<RegistryFriendlyByteBuf, S2CKillResult> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.entityId());
                    buf.writeDouble(p.x());
                    buf.writeDouble(p.y());
                    buf.writeDouble(p.z());
                    buf.writeVarInt(p.exp());
                    buf.writeVarInt(p.col());
                },
                buf -> new S2CKillResult(buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readVarInt(), buf.readVarInt())
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    @Override
    public void onInitialize() {
        SaoUiSounds.init();
        SaoClassWeapons.init();
        SaoEntities.init();
        SaoWeaponCapabilities.init();

        PayloadTypeRegistry.playC2S().register(C2SCombatAction.TYPE, C2SCombatAction.CODEC);
        PayloadTypeRegistry.playC2S().register(SaoPlayerStatsManager.C2SAllocateStat.TYPE, SaoPlayerStatsManager.C2SAllocateStat.CODEC);
        PayloadTypeRegistry.playS2C().register(SaoSheathManager.S2CSheathSync.TYPE, SaoSheathManager.S2CSheathSync.CODEC);
        PayloadTypeRegistry.playS2C().register(S2CKillResult.TYPE, S2CKillResult.CODEC);
        PayloadTypeRegistry.playS2C().register(SaoMobReactionManager.S2CMobReaction.TYPE, SaoMobReactionManager.S2CMobReaction.CODEC);
        PayloadTypeRegistry.playS2C().register(SaoPlayerStatsManager.S2CStatsSync.TYPE, SaoPlayerStatsManager.S2CStatsSync.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(C2SCombatAction.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            context.server().execute(() -> handleCombatAction(player, payload.action(), payload.param()));
        });
        ServerPlayNetworking.registerGlobalReceiver(SaoPlayerStatsManager.C2SAllocateStat.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            context.server().execute(() -> SaoPlayerStatsManager.allocateStat(player, payload.statIdx()));
        });
        ServerLifecycleEvents.SERVER_STARTED.register(SaoPlayerStatsManager::onServerStarted);
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> SaoPlayerStatsManager.saveIfDirty());

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            SaoFloor1Builder.onServerTick();
            SaoMobReactionManager.tickServer();
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                SaoClassWeapons.tickPlayerOffhand(player);
                SaoPlayerStatsManager.tickPlayer(player);
                SaoEntityState state = SaoEntityState.get(player);
                state.tickServer(player);

                // Guard slowdown (-70% speed, no sprint)
                var spdAttr = player.getAttribute(Attributes.MOVEMENT_SPEED);
                if (spdAttr != null) {
                    if (state.guarding) {
                        player.setSprinting(false);
                        if (!spdAttr.hasModifier(GUARD_SLOW_ID)) {
                            spdAttr.addTransientModifier(new AttributeModifier(
                                    GUARD_SLOW_ID, -0.70, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                        }
                    } else if (spdAttr.hasModifier(GUARD_SLOW_ID)) {
                        spdAttr.removeModifier(GUARD_SLOW_ID);
                    }
                }

                // 1-block sprint auto-step
                var stepAttr = player.getAttribute(Attributes.STEP_HEIGHT);
                if (stepAttr != null) {
                    double targetStep = (player.isSprinting() && !player.isShiftKeyDown()) ? 1.05 : 0.6;
                    if (Math.abs(stepAttr.getBaseValue() - targetStep) > 0.01) {
                        stepAttr.setBaseValue(targetStep);
                    }
                }
            }
        });

        ServerLivingEntityEvents.ALLOW_DAMAGE.register(SaoUiFabricMod::onAllowDamage);
        net.fabricmc.fabric.api.event.player.AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) -> {
            if (!player.isShiftKeyDown() && SaoWeaponCapabilities.get(player.getMainHandItem().getItem()) != null) {
                return net.minecraft.world.InteractionResult.FAIL;
            }
            return net.minecraft.world.InteractionResult.PASS;
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!(entity instanceof net.minecraft.world.entity.player.Player)
                    && source.getEntity() instanceof ServerPlayer killer) {
                int baseExp = (entity instanceof Mob mob) ? mob.getExperienceReward(killer.serverLevel(), killer) : 0;
                int exp = Math.max(baseExp, Math.max(5, Math.round(entity.getMaxHealth() * 0.65F)));
                int col = Math.max(10, Math.round(entity.getMaxHealth() * 1.5F));
                killer.giveExperiencePoints(exp);
                SaoPlayerStatsManager.addCol(killer, col);
                double hy = entity.getY() + Math.max(1.15, entity.getBbHeight() * 0.65 + 0.45);
                ServerPlayNetworking.send(killer, new S2CKillResult(entity.getId(), entity.getX(), hy, entity.getZ(), exp, col));
            }
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer sp = handler.getPlayer();
            SaoArenaBuilder.onPlayerLoggedIn(sp);
            SaoFloor1Builder.onPlayerLoggedIn(sp);
            SaoPlayerStatsManager.applyAttributesAndStamina(sp, SaoPlayerStatsManager.get(sp.getUUID()));
            SaoPlayerStatsManager.syncToClient(sp);
            for (ServerPlayer other : server.getPlayerList().getPlayers()) {
                SaoSheathManager.syncToPlayer(sp, other);
            }
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            SaoEntityState.clear(handler.getPlayer().getUUID());
            SaoSheathManager.clearServer(handler.getPlayer());
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            FastFlyCommand.register(dispatcher);
            SaoArenaBuilder.registerCommands(dispatcher);
            SaoFloor1Builder.registerCommands(dispatcher);
        });

        LOGGER.info("SAO: Aincrad (Fabric 1.21.4) initialized with lightweight custom combat engine.");
    }

    private static boolean onAllowDamage(LivingEntity entity, DamageSource source, float amount) {
        if (source.getEntity() instanceof Mob attackerMob && SaoEntityState.get(attackerMob).stunTicks > 0) {
            return false; // Staggered/knocked-down mobs cannot deal damage
        }
        if (source.getEntity() instanceof ServerPlayer attackerPlayer) {
            SaoEntityState.get(attackerPlayer).combatTicks = 100;
        }
        if (!(entity instanceof ServerPlayer defender)) return true;
        SaoEntityState state = SaoEntityState.get(defender);
        state.combatTicks = 100;
        if (state.iframeTicks > 0) {
            // Perfect Dodge Reward!
            state.restoreStamina(3.5F);
            state.counterBuffTicks = 50;
            defender.level().playSound(null, defender.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.45F, 1.8F);
            return false;
        }
        if (state.guarding && source.getEntity() instanceof LivingEntity attacker) {
            // Horizontal frontal guard cone check (ignores pitch, generous during parry)
            double yawRad = Math.toRadians(defender.getYRot());
            double lookX = -Math.sin(yawRad);
            double lookZ = Math.cos(yawRad);
            double dx = attacker.getX() - defender.getX();
            double dz = attacker.getZ() - defender.getZ();
            double len = Math.max(0.001, Math.hypot(dx, dz));
            double dot = (lookX * (dx / len)) + (lookZ * (dz / len));
            double minDot = state.parryTicks > 0 ? -0.55 : -0.30;
            if (dot < minDot) {
                return true; // Hit from behind bypasses guard
            }

            if (state.parryTicks > 0) {
                // Perfect Parry + Reward (Epic Fight / Nightfall parry1..4 + clash)!
                float parryPitch = getWeaponSoundPitch(defender.getMainHandItem());
                defender.level().playSound(null, defender.blockPosition(), SaoUiSounds.EF_PARRY, SoundSource.PLAYERS, 0.90F, parryPitch);
                state.restoreStamina(4.0F);
                state.counterBuffTicks = 50;
                state.triggerReaction("ef/skill/guard_sword_hit_active1", 0.35F);
                SaoEntityState atkState = SaoEntityState.get(attacker);
                atkState.stunTicks = 30;
                atkState.triggerReaction("ef/combat/hit_long", 0.55F);
                SaoMobReactionManager.onMobHit(attacker, 30, false,
                        attacker.getX(), attacker.getY() + attacker.getBbHeight() * 0.55, attacker.getZ(),
                        0.0F, 0.0F, 0.0F, 0.0F, 0xFFD95A);
                return false;
            }
            // Standard Guard: consume stamina proportional to incoming hit; Guard Break if depleted
            state.consumeStamina(Math.max(1.5F, amount * 0.45F), true);
            if (state.stamina <= 0.01F) {
                state.stopGuard();
                state.stunTicks = 28;
                state.triggerReaction("ef/skill/guard_break1", 0.85F);
                defender.level().playSound(null, defender.blockPosition(), SoundEvents.SHIELD_BREAK, SoundSource.PLAYERS, 0.9F, 0.9F);
                return true;
            }
            float blockPitch = getWeaponSoundPitch(defender.getMainHandItem());
            state.triggerReaction("ef/skill/guard_sword_hit", 0.25F);
            defender.level().playSound(null, defender.blockPosition(), SaoUiSounds.EF_CLASH, SoundSource.PLAYERS, 0.85F, blockPitch);
            return false;
        }
        return true;
    }

    private static void handleCombatAction(ServerPlayer player, int action, int param) {
        SaoEntityState state = SaoEntityState.get(player);
        if (action == C2SCombatAction.ACTION_SHEATH) {
            SaoSheathManager.handleToggle(player, param != 0);
            return;
        }
        if (action == C2SCombatAction.ACTION_DODGE) {
            state.activePhase = null;
            state.activeClip = null;
            state.clearBuffer();
            state.guarding = false;
            state.consumeStamina(2.5F, true);
            state.iframeTicks = 6;
            return;
        }

        WeaponCapability cap = SaoWeaponCapabilities.get(player);
        if (cap == null) return;
        switch (action) {
            case C2SCombatAction.ACTION_ATTACK -> {
                if (state.canBasicAttack()) {
                    if (!player.onGround() && cap.airSlash != null) {
                        state.startPhase(cap.airSlash);
                    } else if (player.isSprinting() && cap.dashAttack != null) {
                        state.startPhase(cap.dashAttack);
                    } else if (!cap.combo.isEmpty()) {
                        state.startPhase(cap.combo.get(state.comboIndex % cap.combo.size()));
                        state.comboIndex = (state.comboIndex + 1) % cap.combo.size();
                    }
                } else if (state.activePhase != null) {
                    state.bufferBasicAttack(cap, player.isSprinting(), !player.onGround());
                }
            }
            case C2SCombatAction.ACTION_INNATE -> {
                if (!state.isInaction()) {
                    boolean alt = (param == 1);
                    if (alt && cap.altInnateSkill == null) break;
                    int cd = alt ? state.skill2CooldownTicks : state.skill1CooldownTicks;
                    if (cd <= 0) {
                        var phase = cap.getInnate(alt);
                        float cost = (phase != null && phase.staminaCost > 0.0F) ? phase.staminaCost : (alt ? 4.5F : 4.0F);
                        if (phase != null && state.consumeStamina(cost, false)) {
                            int nextCd = phase.cooldownTicks > 0 ? phase.cooldownTicks : (alt ? 160 : 120);
                            if (alt) state.skill2CooldownTicks = nextCd;
                            else state.skill1CooldownTicks = nextCd;
                            state.startPhase(phase);
                        }
                    }
                }
            }
            case C2SCombatAction.ACTION_GUARD_START -> state.startGuard();
            case C2SCombatAction.ACTION_GUARD_STOP -> state.stopGuard();
            case C2SCombatAction.ACTION_CHARGE_START -> {
                boolean alt = (param == 1);
                var phase = cap.getInnate(alt);
                int cd = alt ? state.skill2CooldownTicks : state.skill1CooldownTicks;
                if (!state.isInaction() && cd <= 0 && phase != null && phase.animPath.contains("steel_whirlwind")) {
                    state.startCharge("ef/skill/steel_whirlwind_charging");
                }
            }
            case C2SCombatAction.ACTION_CHARGE_RELEASE -> {
                if (state.chargingSkill) {
                    boolean alt = (param == 1);
                    var phase = cap.getInnate(alt);
                    float cost = (phase != null && phase.staminaCost > 0.0F) ? phase.staminaCost : 4.5F;
                    if (phase != null && state.consumeStamina(cost, false)) {
                        int nextCd = phase.cooldownTicks > 0 ? phase.cooldownTicks : 160;
                        if (alt) state.skill2CooldownTicks = nextCd;
                        else state.skill1CooldownTicks = nextCd;
                        state.releaseCharge(phase);
                    } else {
                        state.releaseCharge(null);
                    }
                }
            }
            default -> {}
        }
    }

    private static float getWeaponSoundPitch(net.minecraft.world.item.ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 1.0F;
        String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        if (id.contains("dagger") || id.contains("rapier")) return 1.32F;
        if (id.contains("greatsword") || id.contains("greataxe") || id.contains("scythe")) return 0.72F;
        return 1.0F;
    }
}
