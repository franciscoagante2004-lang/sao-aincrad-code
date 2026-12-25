package com.aincrad.ui;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

public final class SaoUiSounds {
    public static final SoundEvent SAO_CONFIRM = reg("sao_confirm");
    public static final SoundEvent SAO_MENU_CLICK = reg("sao_menu_click");
    public static final SoundEvent SAO_MENU_CLOSE = reg("sao_menu_close");
    public static final SoundEvent SAO_MENU_OPEN = reg("sao_menu_open");
    public static final SoundEvent SAO_PANEL_OPEN = reg("sao_panel_open");
    public static final SoundEvent SAO_PARTICLES_DEATH = reg("sao_particles_death");
    public static final SoundEvent SAO_DASH = reg("sao_dash");

    public static final SoundEvent EF_WHOOSH = reg("ef_whoosh");
    public static final SoundEvent EF_WHOOSH_SMALL = reg("ef_whoosh_small");
    public static final SoundEvent EF_WHOOSH_SHARP = reg("ef_whoosh_sharp");
    public static final SoundEvent EF_WHOOSH_HARD = reg("ef_whoosh_hard");
    public static final SoundEvent EF_WHOOSH_ROD = reg("ef_whoosh_rod");
    public static final SoundEvent EF_WHOOSH_LIGHT = reg("ef_whoosh_light");
    public static final SoundEvent EF_WHOOSH_HEAVY = reg("ef_whoosh_heavy");
    public static final SoundEvent EF_TACHI_SWING = reg("ef_tachi_swing");
    public static final SoundEvent EF_YOTO_SWING = reg("ef_yoto_swing");
    public static final SoundEvent EF_GIANT_SCYTHE_SWING = reg("ef_giant_scythe_swing");

    public static final SoundEvent EF_BLADE_HIT = reg("ef_blade_hit");
    public static final SoundEvent EF_BLUNT_HIT = reg("ef_blunt_hit");
    public static final SoundEvent EF_BLUNT_HARD = reg("ef_blunt_hard");
    public static final SoundEvent EF_CLASH = reg("ef_clash");
    public static final SoundEvent EF_PARRY = reg("ef_parry");

    public static final SoundEvent EF_SWORD_IN = reg("ef_sword_in");
    public static final SoundEvent EF_KATANA_IN = reg("ef_katana_in");
    public static final SoundEvent EF_KATANA_OUT = reg("ef_katana_out");

    public static final SoundEvent EF_SLAM_HEAVY = reg("ef_slam_heavy");
    public static final SoundEvent EF_SLAM_LIGHT = reg("ef_slam_light");
    public static final SoundEvent EF_ARCSLASH = reg("ef_arcslash");
    public static final SoundEvent EF_EVISCERATE = reg("ef_eviscerate");
    public static final SoundEvent EF_BLADE_RUSH = reg("ef_blade_rush");
    public static final SoundEvent EF_NEUTRALIZE_MOBS = reg("ef_neutralize_mobs");
    public static final SoundEvent EF_NEUTRALIZE_BOSSES = reg("ef_neutralize_bosses");

    private static SoundEvent reg(String name) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("saoui", name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    public static void init() {}
}
