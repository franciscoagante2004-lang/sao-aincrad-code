package com.aincrad.ui.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.TriState;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Function;

/**
 * Custom Smooth GUI RenderType for Minecraft 1.21.4!
 *
 * Vanilla `RenderType.guiTextured(tex)` hardcodes `TextureStateShard(tex, TriState.FALSE, false)`,
 * which FORCES `GL_NEAREST` (pixel-art nearest-neighbor) and disables mipmaps on every frame!
 *
 * Our `SAO_GUI_SMOOTH` RenderType passes `(TriState.TRUE, true)` + generates GPU mipmaps via
 * `GL30.glGenerateMipmap`, unlocking true hardware Trilinear Filtering (`GL_LINEAR_MIPMAP_LINEAR`)
 * for 100% vector-smooth circles, rings, icons, and slanted bars!
 */
public final class SaoTextureHelper {
    private SaoTextureHelper() {}

    private static final Set<Integer> MIPMAPPED_TEX_IDS = new HashSet<>();

    private static final Function<ResourceLocation, RenderType> SAO_GUI_SMOOTH = Util.memoize(
            tex -> RenderType.create(
                    "sao_gui_smooth",
                    DefaultVertexFormat.POSITION_TEX_COLOR,
                    VertexFormat.Mode.QUADS,
                    786432,
                    RenderType.CompositeState.builder()
                            .setTextureState(new RenderStateShard.TextureStateShard(tex, TriState.TRUE, true))
                            .setShaderState(RenderStateShard.POSITION_TEXTURE_COLOR_SHADER)
                            .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                            .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
                            .createCompositeState(false)
            )
    );

    private static final Function<ResourceLocation, RenderType> SAO_TEXT_SMOOTH = Util.memoize(
            tex -> RenderType.create(
                    "sao_text_intensity_smooth",
                    DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP,
                    VertexFormat.Mode.QUADS,
                    786432,
                    false,
                    true,
                    RenderType.CompositeState.builder()
                            .setShaderState(RenderStateShard.RENDERTYPE_TEXT_INTENSITY_SHADER)
                            .setTextureState(new RenderStateShard.TextureStateShard(tex, TriState.TRUE, false))
                            .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                            .setLightmapState(RenderStateShard.LIGHTMAP)
                            .createCompositeState(false)
            )
    );

    private static final Function<ResourceLocation, RenderType> SAO_TEXT_SEE_THROUGH = Util.memoize(
            tex -> RenderType.create(
                    "sao_text_intensity_see_through_smooth",
                    DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP,
                    VertexFormat.Mode.QUADS,
                    786432,
                    false,
                    true,
                    RenderType.CompositeState.builder()
                            .setShaderState(RenderStateShard.RENDERTYPE_TEXT_INTENSITY_SEE_THROUGH_SHADER)
                            .setTextureState(new RenderStateShard.TextureStateShard(tex, TriState.TRUE, false))
                            .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                            .setLightmapState(RenderStateShard.LIGHTMAP)
                            .setDepthTestState(RenderStateShard.NO_DEPTH_TEST)
                            .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                            .createCompositeState(false)
            )
    );

    private static final Function<ResourceLocation, RenderType> SAO_TEXT_POLY_OFFSET = Util.memoize(
            tex -> RenderType.create(
                    "sao_text_intensity_poly_offset_smooth",
                    DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP,
                    VertexFormat.Mode.QUADS,
                    786432,
                    false,
                    true,
                    RenderType.CompositeState.builder()
                            .setShaderState(RenderStateShard.RENDERTYPE_TEXT_INTENSITY_SHADER)
                            .setTextureState(new RenderStateShard.TextureStateShard(tex, TriState.TRUE, false))
                            .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                            .setLightmapState(RenderStateShard.LIGHTMAP)
                            .setLayeringState(RenderStateShard.POLYGON_OFFSET_LAYERING)
                            .createCompositeState(false)
            )
    );

    public static RenderType smoothGui(ResourceLocation tex) {
        return SAO_GUI_SMOOTH.apply(tex);
    }

    public static RenderType smoothText(ResourceLocation tex) {
        return SAO_TEXT_SMOOTH.apply(tex);
    }

    public static RenderType smoothTextSeeThrough(ResourceLocation tex) {
        return SAO_TEXT_SEE_THROUGH.apply(tex);
    }

    public static RenderType smoothTextPolygonOffset(ResourceLocation tex) {
        return SAO_TEXT_POLY_OFFSET.apply(tex);
    }

    public static void ensureTrilinearMipmap(ResourceLocation tex) {
        AbstractTexture abstractTex = Minecraft.getInstance().getTextureManager().getTexture(tex);
        int glId = abstractTex.getId();
        if (glId <= 0 || MIPMAPPED_TEX_IDS.contains(glId)) return;

        RenderSystem.bindTexture(glId);
        // CRITICAL: Minecraft's TextureUtil.prepareImage hardcodes GL_TEXTURE_MAX_LEVEL = 0!
        // We MUST raise MAX_LEVEL before glGenerateMipmap so OpenGL actually builds all mip levels!
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_BASE_LEVEL, 0);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 10);
        GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        MIPMAPPED_TEX_IDS.add(glId);
    }

    public static void blitSmooth(GuiGraphics g, ResourceLocation tex, int x, int y, int w, int h) {
        ensureTrilinearMipmap(tex);
        g.blit(SaoTextureHelper::smoothGui, tex, x, y, 0.0F, 0.0F, w, h, w, h);
    }

    public static void blitSmoothTinted(GuiGraphics g, ResourceLocation tex, int x, int y, int w, int h, int argbColor) {
        ensureTrilinearMipmap(tex);
        g.blit(SaoTextureHelper::smoothGui, tex, x, y, 0.0F, 0.0F, w, h, w, h, argbColor);
    }

    public static void blitSmoothTinted(GuiGraphics g, ResourceLocation tex, int x, int y, int w, int h,
                                        float r, float gr, float b, float a) {
        int argb = ((int) (a * 255.0F) << 24)
                | ((int) (r * 255.0F) << 16)
                | ((int) (gr * 255.0F) << 8)
                | (int) (b * 255.0F);
        blitSmoothTinted(g, tex, x, y, w, h, argb);
    }

    public static void blitSmoothSubTinted(GuiGraphics g, ResourceLocation tex, int x, int y, int w, int h,
                                           float u, float v, int texW, int texH,
                                           float r, float gr, float b, float a) {
        ensureTrilinearMipmap(tex);
        int argb = ((int) (a * 255.0F) << 24)
                | ((int) (r * 255.0F) << 16)
                | ((int) (gr * 255.0F) << 8)
                | (int) (b * 255.0F);
        g.blit(SaoTextureHelper::smoothGui, tex, x, y, u, v, w, h, texW, texH, argb);
    }
}
