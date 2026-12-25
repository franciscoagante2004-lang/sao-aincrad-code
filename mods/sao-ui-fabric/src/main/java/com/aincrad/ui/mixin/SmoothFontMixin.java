package com.aincrad.ui.mixin;

import com.aincrad.combat.client.SaoTextureHelper;
import net.minecraft.client.gui.font.GlyphRenderTypes;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Enables hardware bilinear anti-aliasing (GL_LINEAR) on Minecraft's TrueType font glyph atlases
 * instead of vanilla's GL_NEAREST pixel-snapping, eliminating stair-stepped edges on SAOUI letters!
 */
@Mixin(GlyphRenderTypes.class)
public abstract class SmoothFontMixin {
    @Inject(method = "createForIntensityTexture", at = @At("RETURN"), cancellable = true)
    private static void aincrad$smoothIntensityFont(ResourceLocation id, CallbackInfoReturnable<GlyphRenderTypes> cir) {
        cir.setReturnValue(new GlyphRenderTypes(
                SaoTextureHelper.smoothText(id),
                SaoTextureHelper.smoothTextSeeThrough(id),
                SaoTextureHelper.smoothTextPolygonOffset(id)
        ));
    }
}
