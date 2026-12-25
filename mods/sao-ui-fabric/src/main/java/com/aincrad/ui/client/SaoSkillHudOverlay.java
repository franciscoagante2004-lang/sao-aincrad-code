package com.aincrad.ui.client;

import com.aincrad.engine.combat.SaoWeaponCapabilities;
import com.aincrad.engine.combat.WeaponCapability;
import com.aincrad.engine.skill.SaoEntityState;
import com.aincrad.ui.SaoUiFabricClient;
import com.aincrad.ui.SaoUiFabricMod;
import com.aincrad.ui.item.SaoClassWeapons;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

public final class SaoSkillHudOverlay {
    private static final ResourceLocation ICON_SWEEPING_EDGE    = tex("skill_sweeping_edge.png");
    private static final ResourceLocation ICON_STARBURST_STREAM = tex("skill_starburst_stream.png");
    private static final ResourceLocation ICON_EVISCERATE       = tex("skill_eviscerate.png");
    private static final ResourceLocation ICON_BLADE_RUSH       = tex("skill_blade_rush.png");
    private static final ResourceLocation ICON_SAKURA_DANCE     = tex("skill_sakura_dance.png");
    private static final ResourceLocation ICON_GUILLOTINE       = tex("skill_guillotine.png");
    private static final ResourceLocation ICON_STEEL_WHIRLWIND  = tex("skill_steel_whirlwind.png");
    private static final ResourceLocation ICON_RISING_EAGLE     = tex("skill_rising_eagle.png");
    private static final ResourceLocation ICON_CRIMSON_MOON     = tex("skill_crimson_moon.png");
    private static final ResourceLocation ICON_DANCING_EDGE     = tex("skill_dancing_edge.png");
    private static final ResourceLocation ICON_STAR_SPLASH      = tex("skill_star_splash.png");
    private static final ResourceLocation ICON_HEARTPIERCER     = tex("skill_heartpiercer.png");
    private static final ResourceLocation ICON_ETERNAL_NIGHT    = tex("skill_eternal_night.png");
    private static final ResourceLocation ICON_LINEAR           = tex("skill_linear.png");

    private static ResourceLocation tex(String file) {
        return ResourceLocation.fromNamespaceAndPath(SaoUiFabricMod.MOD_ID, "textures/gui/skills/" + file);
    }

    private SaoSkillHudOverlay() {}

    public static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.options.hideGui || mc.level == null) return;

        ItemStack main = player.getMainHandItem();
        WeaponCapability cap = SaoWeaponCapabilities.get(player);
        if (cap == null || cap.innateSkill == null) return;

        int screenW = mc.getWindow().getGuiScaledWidth();
        int screenH = mc.getWindow().getGuiScaledHeight();
        int box = 30;
        SaoEntityState state = SaoEntityState.get(player);
        boolean dualSwords = SaoClassWeapons.isDualWieldingSwords(player);

        // Skill 1 (rightmost)
        int x1 = screenW - box - 14;
        int y1 = screenH - box - 14;
        drawSkillSlot(g, mc.font, getSkillIcon(main.getItem(), dualSwords, false), x1, y1, box, state.skill1CooldownTicks, state.stamina >= 4.0F,
                SaoUiFabricClient.SKILL_1_KEY.getTranslatedKeyMessage().getString().toUpperCase(Locale.ROOT));

        // Skill 2 (to the left of Skill 1, if weapon has a 2nd skill)
        if (cap.altInnateSkill != null) {
            int x2 = x1 - box - 6;
            drawSkillSlot(g, mc.font, getSkillIcon(main.getItem(), dualSwords, true), x2, y1, box, state.skill2CooldownTicks, state.stamina >= 4.5F,
                    SaoUiFabricClient.SKILL_2_KEY.getTranslatedKeyMessage().getString().toUpperCase(Locale.ROOT));
        }
    }

    private static void drawSkillSlot(GuiGraphics g, Font font, ResourceLocation icon, int x, int y, int box,
                                      int cdTicks, boolean hasStamina, String keyLabel) {
        boolean onCooldown = cdTicks > 0;
        boolean ready = !onCooldown && hasStamina;
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(ready ? 1.0F : 0.45F, ready ? 1.0F : 0.45F, ready ? 1.0F : 0.45F, 0.92F);
        g.blit(RenderType::guiTextured, icon, x, y, 0.0F, 0.0F, box, box, box, box);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        String label = onCooldown ? String.format(Locale.ROOT, "%.1fs", cdTicks / 20.0F) : keyLabel;
        int lw = font.width(label);
        g.drawString(font, label, x + (box - lw) / 2, y + (box - font.lineHeight) / 2 + 1, ready ? 0xFFFFFFFF : 0xFFCBD5E1, true);
    }

    private static ResourceLocation getSkillIcon(Item item, boolean dualSwords, boolean alt) {
        if (dualSwords) return alt ? ICON_DANCING_EDGE : ICON_STARBURST_STREAM;
        if (item == SaoClassWeapons.SAO_ONE_HANDED_DAGGER) return ICON_EVISCERATE;
        if (item == SaoClassWeapons.SAO_KATANA) return ICON_SAKURA_DANCE;
        if (item == SaoClassWeapons.SAO_GREATAXE) return alt ? ICON_STEEL_WHIRLWIND : ICON_GUILLOTINE;
        if (item == SaoClassWeapons.SAO_GREATSWORD) return alt ? ICON_STEEL_WHIRLWIND : ICON_SWEEPING_EDGE;
        if (item == SaoClassWeapons.SAO_SPEAR) return alt ? ICON_HEARTPIERCER : ICON_RISING_EAGLE;
        if (item == SaoClassWeapons.SAO_SCYTHE) return alt ? ICON_ETERNAL_NIGHT : ICON_CRIMSON_MOON;
        if (item == SaoClassWeapons.SAO_RAPIER) return alt ? ICON_STAR_SPLASH : ICON_LINEAR;
        return ICON_SWEEPING_EDGE;
    }
}
