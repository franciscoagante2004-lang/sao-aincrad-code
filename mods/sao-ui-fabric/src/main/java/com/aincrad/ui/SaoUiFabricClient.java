package com.aincrad.ui;

import com.aincrad.combat.client.ClientStatsCache;
import com.aincrad.combat.client.SaoFieldMapData;
import com.aincrad.combat.client.SaoFieldMapScreen;
import com.aincrad.combat.client.SaoPauseScreen;
import com.aincrad.combat.client.SaoUiEditScreen;
import com.aincrad.combat.client.SaoUiLayoutConfig;
import com.aincrad.ui.client.IllfangBossRenderer;
import com.aincrad.ui.client.SaoDummyRenderer;
import com.aincrad.ui.client.SaoHudOverlay;
import com.aincrad.ui.client.SaoMinimapRenderer;
import com.aincrad.ui.client.SaoSkillHudOverlay;
import com.aincrad.ui.client.SaoWorldVfxRenderer;
import com.aincrad.ui.client.anim.SaoDashVfxRenderer;
import com.aincrad.ui.combat.SaoSheathManager;
import com.aincrad.ui.entity.SaoEntities;
import com.aincrad.engine.combat.SaoWeaponCapabilities;
import com.aincrad.engine.skill.SaoEntityState;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import org.lwjgl.glfw.GLFW;

public class SaoUiFabricClient implements ClientModInitializer {
    public static final KeyMapping MINI_MAP_KEY = new KeyMapping("key.saoui.minimap", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_M, "category.saoui");
    public static final KeyMapping FULL_MAP_KEY = new KeyMapping("key.saoui.fullmap", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, "category.saoui");
    public static final KeyMapping UI_EDIT_KEY = new KeyMapping("key.saoui.uiedit", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_U, "category.saoui");
    public static final KeyMapping SKILL_1_KEY = new KeyMapping("key.saoui.skill_1", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, "category.saoui");
    public static final KeyMapping SKILL_2_KEY = new KeyMapping("key.saoui.skill_2", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, "category.saoui");
    public static final KeyMapping DASH_KEY = new KeyMapping("key.saoui.dash", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Q, "category.saoui");
    public static final KeyMapping CRAWL_KEY = new KeyMapping("key.saoui.crawl", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, "category.saoui");
    public static final KeyMapping LOCK_ON_KEY = new KeyMapping("key.saoui.lock_on", InputConstants.Type.MOUSE, GLFW.GLFW_MOUSE_BUTTON_MIDDLE, "category.saoui");
    public static final KeyMapping SHEATH_KEY = new KeyMapping("key.saoui.sheath", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, "category.saoui");

    private static boolean prevTabDown = false;
    private static boolean prevAttackDown = false;
    private static boolean prevGuardDown = false;

    @Override
    public void onInitializeClient() {
        KeyBindingHelper.registerKeyBinding(MINI_MAP_KEY);
        KeyBindingHelper.registerKeyBinding(FULL_MAP_KEY);
        KeyBindingHelper.registerKeyBinding(UI_EDIT_KEY);
        KeyBindingHelper.registerKeyBinding(SKILL_1_KEY);
        KeyBindingHelper.registerKeyBinding(SKILL_2_KEY);
        KeyBindingHelper.registerKeyBinding(DASH_KEY);
        KeyBindingHelper.registerKeyBinding(CRAWL_KEY);
        KeyBindingHelper.registerKeyBinding(LOCK_ON_KEY);
        KeyBindingHelper.registerKeyBinding(SHEATH_KEY);
        SaoUiLayoutConfig.ensureLoaded();

        EntityRendererRegistry.register(SaoEntities.ILLFANG_BOSS, IllfangBossRenderer::new);
        EntityRendererRegistry.register(SaoEntities.TARGET_DUMMY, SaoDummyRenderer::new);

        ClientPlayNetworking.registerGlobalReceiver(SaoSheathManager.S2CSheathSync.TYPE, (payload, context) ->
                context.client().execute(() -> {
                    var level = context.client().level;
                    if (level != null) {
                        var ent = level.getEntity(payload.entityId());
                        if (ent != null) {
                            SaoSheathManager.updateClientCache(ent.getUUID(), payload.main(), payload.off());
                        }
                    }
                }));
        ClientPlayNetworking.registerGlobalReceiver(SaoUiFabricMod.S2CKillResult.TYPE, (payload, context) ->
                context.client().execute(() ->
                        ClientStatsCache.recordKillResult(payload.entityId(), payload.x(), payload.y(), payload.z(), payload.exp(), payload.col())));
        ClientPlayNetworking.registerGlobalReceiver(com.aincrad.ui.combat.SaoMobReactionManager.S2CMobReaction.TYPE, (payload, context) ->
                context.client().execute(() ->
                        com.aincrad.ui.combat.SaoMobReactionManager.handleClientPacket(payload)));
        ClientPlayNetworking.registerGlobalReceiver(com.aincrad.ui.combat.SaoPlayerStatsManager.S2CStatsSync.TYPE, (payload, context) ->
                context.client().execute(() ->
                        ClientStatsCache.applyServerSync(payload.level(), payload.statPoints(),
                                payload.str(), payload.vit(), payload.agi(), payload.stam(),
                                payload.col(), payload.maxStamina())));

        HudRenderCallback.EVENT.register((g, tickCounter) -> {
            SaoHudOverlay.renderHud(g, tickCounter.getGameTimeDeltaPartialTick(false));
            SaoSkillHudOverlay.render(g);
        });
        WorldRenderEvents.AFTER_TRANSLUCENT.register(SaoMinimapRenderer::renderWorldVrMinimap);
        WorldRenderEvents.AFTER_TRANSLUCENT.register(SaoDashVfxRenderer::renderWorld);
        WorldRenderEvents.AFTER_TRANSLUCENT.register(SaoWorldVfxRenderer::renderWorld);
        WorldRenderEvents.AFTER_TRANSLUCENT.register(com.aincrad.engine.anim.BladeRibbonTrailManager::renderWorld);
        ClientTickEvents.END_CLIENT_TICK.register(SaoUiFabricClient::onClientTick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> SaoFieldMapData.onClientLogout());
    }

    private static void onClientTick(Minecraft mc) {
        SaoWorldVfxRenderer.tick();
        if (mc.level != null) {
            com.aincrad.ui.client.SaoCombatVfxRenderer.tick(mc.level);
        }
        if (mc.player == null) return;
        SaoFieldMapData.onClientTick(mc);
        SaoEntityState state = SaoEntityState.get(mc.player);
        state.tickClient(mc.player);
        com.aincrad.ui.client.anim.SaoMovementController.tick(mc, mc.player);
        com.aincrad.ui.client.SaoCameraController.tick(mc);

        while (LOCK_ON_KEY.consumeClick()) {
            if (mc.screen == null) {
                com.aincrad.ui.client.SaoCameraController.toggleLockOn(mc);
            }
        }
        while (SHEATH_KEY.consumeClick()) {
            if (mc.screen == null) {
                ClientPlayNetworking.send(new SaoUiFabricMod.C2SCombatAction(SaoUiFabricMod.C2SCombatAction.ACTION_SHEATH, 0));
            }
        }
        if (mc.screen == null && SaoSheathManager.isClientSheathed(mc.player.getUUID()) && mc.options.keyAttack.isDown()) {
            ClientPlayNetworking.send(new SaoUiFabricMod.C2SCombatAction(SaoUiFabricMod.C2SCombatAction.ACTION_SHEATH, 1));
        }

        while (MINI_MAP_KEY.consumeClick()) {
            if (mc.screen == null) {
                SaoFieldMapData.toggleMiniMap();
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SaoUiSounds.SAO_MENU_CLICK, 1.1F, 0.65F));
            }
        }
        while (FULL_MAP_KEY.consumeClick()) {
            if (mc.screen == null) {
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SaoUiSounds.SAO_MENU_OPEN, 1.0F, 0.65F));
                mc.setScreen(new SaoFieldMapScreen());
            }
        }
        while (UI_EDIT_KEY.consumeClick()) {
            if (mc.screen == null) {
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SaoUiSounds.SAO_MENU_OPEN, 1.05F, 0.65F));
                mc.setScreen(new SaoUiEditScreen());
            }
        }

        var cap = SaoWeaponCapabilities.get(mc.player);
        if (mc.screen == null && cap != null) {
            boolean atkDown = mc.options.keyAttack.isDown();
            if (atkDown && !prevAttackDown) {
                if (state.canBasicAttack()) {
                    if (!mc.player.onGround() && cap.airSlash != null) {
                        state.startPhase(cap.airSlash);
                    } else if (mc.player.isSprinting() && cap.dashAttack != null) {
                        state.startPhase(cap.dashAttack);
                    } else if (!cap.combo.isEmpty()) {
                        state.startPhase(cap.combo.get(state.comboIndex % cap.combo.size()));
                        state.comboIndex = (state.comboIndex + 1) % cap.combo.size();
                    }
                    ClientPlayNetworking.send(new SaoUiFabricMod.C2SCombatAction(SaoUiFabricMod.C2SCombatAction.ACTION_ATTACK, 0));
                } else if (state.activePhase != null) {
                    state.bufferBasicAttack(cap, mc.player.isSprinting(), !mc.player.onGround());
                    ClientPlayNetworking.send(new SaoUiFabricMod.C2SCombatAction(SaoUiFabricMod.C2SCombatAction.ACTION_ATTACK, 0));
                }
            }
            prevAttackDown = atkDown;

            boolean guardDown = mc.options.keyUse.isDown();
            if (guardDown) {
                if (!prevGuardDown) {
                    state.startGuard();
                    ClientPlayNetworking.send(new SaoUiFabricMod.C2SCombatAction(SaoUiFabricMod.C2SCombatAction.ACTION_GUARD_START, 0));
                }
            } else if (prevGuardDown || state.guarding || state.holdingGuard) {
                state.stopGuard();
                ClientPlayNetworking.send(new SaoUiFabricMod.C2SCombatAction(SaoUiFabricMod.C2SCombatAction.ACTION_GUARD_STOP, 0));
            }
            prevGuardDown = guardDown;

            while (SKILL_1_KEY.consumeClick()) {
                if (!state.isInaction() && state.skill1CooldownTicks <= 0) {
                    var phase = cap.getInnate(false);
                    float cost = (phase != null && phase.staminaCost > 0.0F) ? phase.staminaCost : 4.0F;
                    if (phase != null && state.consumeStamina(cost, false)) {
                        state.skill1CooldownTicks = phase.cooldownTicks > 0 ? phase.cooldownTicks : 120;
                        state.startPhase(phase);
                    }
                }
                ClientPlayNetworking.send(new SaoUiFabricMod.C2SCombatAction(SaoUiFabricMod.C2SCombatAction.ACTION_INNATE, 0));
            }
            while (SKILL_2_KEY.consumeClick()) {
                if (!state.isInaction() && state.skill2CooldownTicks <= 0 && cap.altInnateSkill != null) {
                    var phase = cap.getInnate(true);
                    float cost = (phase != null && phase.staminaCost > 0.0F) ? phase.staminaCost : 4.5F;
                    if (phase != null && state.consumeStamina(cost, false)) {
                        state.skill2CooldownTicks = phase.cooldownTicks > 0 ? phase.cooldownTicks : 160;
                        state.startPhase(phase);
                    }
                }
                ClientPlayNetworking.send(new SaoUiFabricMod.C2SCombatAction(SaoUiFabricMod.C2SCombatAction.ACTION_INNATE, 1));
            }
        } else {
            prevAttackDown = false;
            prevGuardDown = false;
        }

        boolean tabDown = InputConstants.isKeyDown(mc.getWindow().getWindow(), 258);
        if (tabDown && !prevTabDown && mc.screen == null
                && (System.currentTimeMillis() - SaoPauseScreen.lastMenuClosedAtMs) > 220L) {
            SaoPauseScreen.lastMenuOpenedAtMs = System.currentTimeMillis();
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SaoUiSounds.SAO_MENU_OPEN, 1.05F, 0.60F));
            mc.setScreen(SaoPauseScreen.openAtInventory());
        }
        prevTabDown = tabDown;
    }
}
