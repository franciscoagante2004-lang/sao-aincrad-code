package com.aincrad.ui.mixin;

import com.aincrad.combat.client.SaoPauseScreen;
import com.aincrad.engine.combat.SaoWeaponCapabilities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftClientMixin {

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void sao$interceptAttack(CallbackInfoReturnable<Boolean> cir) {
        Minecraft mc = (Minecraft) (Object) this;
        if (mc.player != null && SaoWeaponCapabilities.get(mc.player) != null) {
            cir.setReturnValue(false);
        }
    }

    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen sao$interceptPauseScreen(@Nullable Screen screen) {
        return SaoPauseScreen.interceptScreen(screen);
    }
}
