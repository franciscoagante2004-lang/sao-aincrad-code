package com.aincrad.ui.mixin;

import com.aincrad.ui.client.SaoHudOverlay;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces vanilla Minecraft HUD elements (hearts, armor, food, XP bar, square hotbar)
 * with our authentic SAO HUD & Circular Hotbar (exact match to reference video).
 */
@Mixin(Gui.class)
public abstract class GuiHeartsMixin {

    private static boolean useSaoUi() {
        return true;
    }

    @Inject(method = "renderHearts", at = @At("HEAD"), cancellable = true)
    private void aincrad$hideVanillaHearts(GuiGraphics guiGraphics, Player player, int x, int y,
                                           int height, int offsetHeartIndex, float maxHealth,
                                           int currentHealth, int displayHealth, int absorptionAmount,
                                           boolean renderHighlight, CallbackInfo ci) {
        if (useSaoUi()) ci.cancel();
    }

    @Inject(method = "renderFood", at = @At("HEAD"), cancellable = true)
    private void aincrad$hideVanillaFood(GuiGraphics guiGraphics, Player player, int y, int x, CallbackInfo ci) {
        if (useSaoUi()) ci.cancel();
    }

    @Inject(method = "renderArmor", at = @At("HEAD"), cancellable = true)
    private static void aincrad$hideVanillaArmor(GuiGraphics guiGraphics, Player player, int y, int heartRows,
                                                 int rowHeight, int x, CallbackInfo ci) {
        if (useSaoUi()) ci.cancel();
    }

    @Inject(method = "renderExperienceBar", at = @At("HEAD"), cancellable = true)
    private void aincrad$hideVanillaXpBar(GuiGraphics guiGraphics, int x, CallbackInfo ci) {
        if (useSaoUi()) ci.cancel();
    }

    @Inject(method = "renderExperienceLevel", at = @At("HEAD"), cancellable = true)
    private void aincrad$hideVanillaXpLevel(GuiGraphics guiGraphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        if (useSaoUi()) ci.cancel();
    }

    @Inject(method = "renderItemHotbar", at = @At("HEAD"), cancellable = true)
    private void aincrad$hideHotbarForRpgMode(GuiGraphics guiGraphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        if (!useSaoUi()) return;
        // Pure SAO RPG HUD: no bottom hotbar! Weapons & items are equipped via the SAO Menu/Inventory.
        ci.cancel();
    }
}
