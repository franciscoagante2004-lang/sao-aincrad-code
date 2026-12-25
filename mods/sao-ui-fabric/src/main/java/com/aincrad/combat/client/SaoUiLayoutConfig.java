package com.aincrad.combat.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Persistent in-game SAO UI & HUD Layout Configuration.
 * Saved to `config/aincrad_ui_layout.json` whenever the player edits positions, scales, or visibility in-game (F8).
 */
public final class SaoUiLayoutConfig {
    private SaoUiLayoutConfig() {}

    public static final String ID_HP         = "hud_hp";
    public static final String ID_TARGET     = "hud_target";
    public static final String ID_COMBO      = "hud_combo";
    public static final String ID_SKILLS     = "hud_skills";
    public static final String ID_QUICKSLOTS = "hud_quickslots";
    public static final String ID_ZONE_COL   = "hud_zone_col";
    public static final String ID_LOOT       = "hud_loot";
    public static final String ID_MINIMAP    = "hud_minimap";

    // Pause Menu (ESC) editable groups
    public static final String ID_MENU_WHEEL   = "menu_wheel";
    public static final String ID_MENU_PROFILE = "menu_profile";
    public static final String ID_MENU_BROWSER = "menu_browser";
    public static final String ID_MENU_TEXT    = "menu_text";

    public static class Entry {
        public float offsetX = 0.0F;
        public float offsetY = 0.0F;
        public float scale = 1.0F;
        public float textOffsetX = 0.0F;
        public float textOffsetY = 0.0F;
        public float textScale = 1.0F;
        public boolean visible = true;

        public Entry() {}

        public Entry(float offsetX, float offsetY, float scale, boolean visible) {
            this.offsetX = offsetX;
            this.offsetY = offsetY;
            this.scale = scale;
            this.visible = visible;
        }
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH =
            FabricLoader.getInstance().getConfigDir().resolve("aincrad_ui_layout.json");
    private static final Map<String, Entry> ENTRIES = new LinkedHashMap<>();
    private static boolean loaded = false;

    public static void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        initDefaults();
        try {
            if (Files.exists(CONFIG_PATH)) {
                String json = Files.readString(CONFIG_PATH);
                Type type = new TypeToken<Map<String, Entry>>() {}.getType();
                Map<String, Entry> parsed = GSON.fromJson(json, type);
                if (parsed != null) {
                    for (Map.Entry<String, Entry> e : parsed.entrySet()) {
                        if (e.getValue() != null) {
                            Entry en = e.getValue();
                            en.scale = Mth.clamp(en.scale, 0.5F, 2.0F);
                            ENTRIES.put(e.getKey(), en);
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }
    }

    private static void initDefaults() {
        ENTRIES.clear();
        ENTRIES.put(ID_HP, new Entry(0, 0, 1.0F, true));
        ENTRIES.put(ID_TARGET, new Entry(0, 0, 1.0F, true));
        ENTRIES.put(ID_COMBO, new Entry(0, 0, 1.0F, true));
        ENTRIES.put(ID_SKILLS, new Entry(0, 0, 1.0F, true));
        ENTRIES.put(ID_QUICKSLOTS, new Entry(0, 0, 1.0F, true));
        ENTRIES.put(ID_ZONE_COL, new Entry(0, 0, 1.0F, true));
        ENTRIES.put(ID_LOOT, new Entry(0, 0, 1.0F, true));
        ENTRIES.put(ID_MINIMAP, new Entry(0, 0, 1.0F, true));
        ENTRIES.put(ID_MENU_WHEEL, new Entry(0, 0, 1.0F, true));
        ENTRIES.put(ID_MENU_PROFILE, new Entry(0, 0, 1.0F, true));
        ENTRIES.put(ID_MENU_BROWSER, new Entry(0, 0, 1.0F, true));
        ENTRIES.put(ID_MENU_TEXT, new Entry(0, 0, 1.0F, true));
    }

    public static Entry get(String id) {
        ensureLoaded();
        return ENTRIES.computeIfAbsent(id, k -> new Entry());
    }

    public static void resetAll() {
        initDefaults();
        save();
    }

    public static void save() {
        ensureLoaded();
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            Files.writeString(CONFIG_PATH, GSON.toJson(ENTRIES));
        } catch (Exception ignored) {
        }
    }

    /**
     * Pushes pose and applies the element's user offset + scale around (pivotX, pivotY).
     */
    public static void pushTransform(GuiGraphics g, String id, float pivotX, float pivotY) {
        Entry e = get(id);
        g.pose().pushPose();
        g.pose().translate(pivotX + e.offsetX, pivotY + e.offsetY, 0.0F);
        g.pose().scale(e.scale, e.scale, 1.0F);
        g.pose().translate(-pivotX, -pivotY, 0.0F);
    }

    public static void popTransform(GuiGraphics g) {
        g.pose().popPose();
    }
}
