package com.aincrad.combat.client;

import com.aincrad.combat.AincradCombatMod;
import com.aincrad.combat.ModSounds;
import com.aincrad.combat.inventory.SaoItemCategory;
import com.aincrad.combat.item.SaoWeaponItem;
import com.aincrad.combat.item.SaoWeaponStyle;
import com.aincrad.combat.client.ClientVaultCache;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.ShareToLanScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.achievement.StatsScreen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SwordItem;

import java.util.ArrayList;
import java.util.List;

/**
 * Native 1:1 Physical-Pixel (1080p/1440p/4K) SAO VR Floating Menu!
 *
 * Bypasses Minecraft's chunky GUI Scale multiplier by scaling the pose matrix by (1 / guiScale),
 * rendering every orb, 1px hairline border, holographic scanline, and 84px-oversampled FreeType
 * SAOUI glyph at true native monitor resolution â€” matching Chromium/MCEF visual sharpness!
 */
public class SaoPauseScreen extends Screen {
    public static long lastClosedAtMs = 0L;

    private static final ResourceLocation CIRCLE_INACTIVE     = id("textures/gui/sao/menu_circle.png");
    private static final ResourceLocation CIRCLE_HOVER        = id("textures/gui/sao/menu_circle_hover.png");
    private static final ResourceLocation CIRCLE_ACTIVE       = id("textures/gui/sao/menu_circle_active.png");
    private static final ResourceLocation ROW_BADGE           = id("textures/gui/sao/row_badge.png");
    private static final ResourceLocation ROW_BADGE_ACTIVE    = id("textures/gui/sao/row_badge_active.png");
    private static final ResourceLocation MENU_POINTER        = id("textures/gui/sao/menu_pointer.png");
    private static final ResourceLocation MENU_POINTER_ACTIVE = id("textures/gui/sao/menu_pointer_active.png");
    private static final ResourceLocation MENU_POINTER_RIGHT  = id("textures/gui/sao/menu_pointer_right.png");
    private static final ResourceLocation BTN_CONFIRM_O       = id("textures/gui/sao/btn_confirm_o.png");
    private static final ResourceLocation BTN_CANCEL_X        = id("textures/gui/sao/btn_cancel_x.png");

    private static final ResourceLocation ICON_HELMET         = id("textures/gui/sao/icon_equip_helmet.png");
    private static final ResourceLocation ICON_CHESTPLATE     = id("textures/gui/sao/icon_equip_chest.png");
    private static final ResourceLocation ICON_LEGGINGS       = id("textures/gui/sao/icon_equip_legs.png");
    private static final ResourceLocation ICON_BOOTS          = id("textures/gui/sao/icon_equip_boots.png");
    private static final ResourceLocation ICON_EQUIP_SWORD    = id("textures/gui/sao/icon_equip_sword.png");
    private static final ResourceLocation ICON_EQUIP_SHIELD   = id("textures/gui/sao/icon_equip_shield.png");
    private static final ResourceLocation ICON_EQUIP_AMULET   = id("textures/gui/sao/icon_equip_amulet.png");
    private static final ResourceLocation ICON_EQUIP_CLOAK    = id("textures/gui/sao/icon_equip_cloak.png");
    private static final ResourceLocation ICON_EQUIP_RING     = id("textures/gui/sao/icon_equip_ring.png");

    private static final ResourceLocation ICON_PERSON         = id("textures/gui/sao/icon_person.png");
    private static final ResourceLocation ICON_PARTY          = id("textures/gui/sao/icon_party.png");
    private static final ResourceLocation ICON_INFO           = id("textures/gui/sao/icon_info.png");
    private static final ResourceLocation ICON_MAIL           = id("textures/gui/sao/icon_mail.png");
    private static final ResourceLocation ICON_GEAR           = id("textures/gui/sao/icon_gear.png");
    private static final ResourceLocation ICON_TOOLS          = id("textures/gui/sao/icon_tools.png");
    private static final ResourceLocation ICON_HELP           = id("textures/gui/sao/icon_help.png");
    private static final ResourceLocation ICON_LOGOUT         = id("textures/gui/sao/icon_logout.png");

    private static final ResourceLocation ICON_PERSON_WHITE   = id("textures/gui/sao/icon_person_active.png");
    private static final ResourceLocation ICON_PARTY_WHITE    = id("textures/gui/sao/icon_party_active.png");
    private static final ResourceLocation ICON_INFO_WHITE     = id("textures/gui/sao/icon_info_active.png");
    private static final ResourceLocation ICON_MAIL_WHITE     = id("textures/gui/sao/icon_mail_active.png");
    private static final ResourceLocation ICON_GEAR_WHITE     = id("textures/gui/sao/icon_gear_active.png");
    private static final ResourceLocation ICON_TOOLS_WHITE    = id("textures/gui/sao/icon_tools_active.png");
    private static final ResourceLocation ICON_HELP_WHITE     = id("textures/gui/sao/icon_help_active.png");
    private static final ResourceLocation ICON_LOGOUT_WHITE   = id("textures/gui/sao/icon_logout_active.png");

    private static final ResourceLocation ICON_PERSON_AMBER   = id("textures/gui/sao/icon_person_amber.png");
    private static final ResourceLocation ICON_PARTY_AMBER    = id("textures/gui/sao/icon_party_amber.png");
    private static final ResourceLocation ICON_INFO_AMBER     = id("textures/gui/sao/icon_info_amber.png");
    private static final ResourceLocation ICON_MAIL_AMBER     = id("textures/gui/sao/icon_mail_amber.png");
    private static final ResourceLocation ICON_GEAR_AMBER     = id("textures/gui/sao/icon_gear_amber.png");
    private static final ResourceLocation ICON_TOOLS_AMBER    = id("textures/gui/sao/icon_tools_amber.png");
    private static final ResourceLocation ICON_HELP_AMBER     = id("textures/gui/sao/icon_help_amber.png");
    private static final ResourceLocation ICON_LOGOUT_AMBER   = id("textures/gui/sao/icon_logout_amber.png");

    // Exact 5-orb vertical order from reference video: Info (i), Profile/Inv, Social/Party, Messages, Settings (Gear)
    private static final ResourceLocation[] TAB_ICONS_DARK  = { ICON_INFO, ICON_PERSON, ICON_PARTY, ICON_MAIL, ICON_GEAR };
    private static final ResourceLocation[] TAB_ICONS_WHITE = { ICON_INFO_WHITE, ICON_PERSON_WHITE, ICON_PARTY_WHITE, ICON_MAIL_WHITE, ICON_GEAR_WHITE };
    private static final ResourceLocation[] TAB_ICONS_AMBER = { ICON_INFO_AMBER, ICON_PERSON_AMBER, ICON_PARTY_AMBER, ICON_MAIL_AMBER, ICON_GEAR_AMBER };

    private static final String[][] SUB_ROWS = {
            { "News", "Trophies", "Statistics" },
            { "Inventory", "Items", "Equipment", "Pouch", "Skills", "Status" },
            { "Friends", "Party", "Guild" },
            { "Mailbox", "Messages", "System Log" },
            { "Settings", "Help", "Lobby", "Logout", "Quit Game" }
    };

    private static final String[][][] CASCADE_ROWS = {
            { null, null, null },
            { null, null, null, null, null, null },
            { { "Add Friend", "Friend List", "Friend Requests", "Requests Open" }, { "Create Party", "Invite Player", "Duel (/duel)" }, { "Guild Info", "Guild Members" } },
            { null, null, null },
            { { "SAO Options", "MC Options", "Video & Shaders", "Controls" }, null, null, null, null }
    };

    private static boolean bypassToVanilla = false;
    public static long lastMenuOpenedAtMs = 0L;
    public static long lastMenuClosedAtMs = 0L;
    private static final boolean HAS_EXTERNAL_SAOUI = false;

    private int activeTab = 2;
    private float visualWheelOffset = 2.0F;
    private boolean menuExpanded = false;
    private int selectedSubRow = -1;
    private int selectedCasRow = -1;
    private int subScrollCenter = 0;
    private float visualSubScroll = 0.0F;
    private int casScrollCenter = 0;
    private float visualCasScroll = 0.0F;
    private int itemScrollOffset = 0;
    private int skillScrollOffset = 0;
    private int selectedSkillIdx = 0;
    private SaoItemCategory browserCategory = SaoItemCategory.ALL;
    private String searchQuery = "";
    private boolean menuEditMode = false;
    private String draggingMenuGroup = null;
    private double menuDragStartX, menuDragStartY;
    private float menuDragOrigX, menuDragOrigY;
    private boolean searchFocused = false;
    private boolean sortAscending = true;
    private int sortMode = 0; // 0 = Name, 1 = Class, 2 = Count
    private int selectedItemIdx = -1;
    private int selectedEquipSlot = -1; // 0=Weapon, 1=Off Hand, 2=Head, 3=Chest, 4=Legs, 5=Feet
    private int dialogMode = 0; // 0=none, 1=Help/Controls, 2=Confirm Logout
    private long openedAtMs;
    private long closingAtMs = 0L;
    private long subOpenedAtMs;
    private long cascadeOpenedAtMs;
    private long itemPanelOpenedAtMs;

    private record InlineItem(int vaultIdx, int invSlot, ItemStack stack, int count, String tag) {}
    private long lastFrameNs = 0L;
    private float smoothGazeX = 0.0F;
    private float smoothGazeY = 0.0F;

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(AincradCombatMod.MOD_ID, path);
    }

    private static java.util.List<ItemStack> cachedCreativeCatalog = null;

    public SaoPauseScreen() {
        super(Component.literal("SAO System Menu"));
        this.openedAtMs = System.currentTimeMillis();
        this.subOpenedAtMs = this.openedAtMs;
        this.cascadeOpenedAtMs = this.openedAtMs;
        this.activeTab = 2;
        this.visualWheelOffset = 2.0F;
        this.subScrollCenter = 2;
        this.visualSubScroll = 2.0F;
    }

    /**
     * Opens the SAO System Menu directly expanded on Profile -> Inventory
     * (identical to clicking the Profile orb + Inventory row!).
     */
    public static SaoPauseScreen openAtInventory() {
        SaoPauseScreen screen = new SaoPauseScreen();
        screen.activeTab = 1;
        screen.visualWheelOffset = 1.0F;
        screen.menuExpanded = true;
        screen.selectedSubRow = 0; // "Inventory" (all items + equipment)
        screen.subScrollCenter = 0;
        screen.visualSubScroll = 0.0F;
        screen.browserCategory = SaoItemCategory.ALL;
        screen.itemScrollOffset = 0;
        screen.selectedItemIdx = -1;
        screen.itemPanelOpenedAtMs = System.currentTimeMillis();
        ClientVaultCache.sendAction(4, 0);
        return screen;
    }

    public static Screen interceptScreen(Screen newScreen) {
        if (bypassToVanilla) {
            bypassToVanilla = false;
            return newScreen;
        }
        if (HAS_EXTERNAL_SAOUI) {
            if (newScreen != null && Minecraft.getInstance().player != null
                    && (newScreen instanceof PauseScreen || newScreen instanceof InventoryScreen
                        || newScreen.getClass().getName().startsWith("fr.sao."))) {
                lastMenuOpenedAtMs = System.currentTimeMillis();
            }
            return newScreen;
        }
        if (newScreen instanceof TitleScreen) {
            return new SaoTitleScreen();
        }
        if (newScreen instanceof PauseScreen && Minecraft.getInstance().player != null) {
            lastMenuOpenedAtMs = System.currentTimeMillis();
            Minecraft.getInstance().getSoundManager().play(
                    SimpleSoundInstance.forUI(com.aincrad.ui.SaoUiSounds.SAO_MENU_CLOSE, 1.0F, 0.65F));
            return new SaoPauseScreen();
        }
        if ((newScreen instanceof InventoryScreen || newScreen instanceof CreativeModeInventoryScreen)
                && true
                && Minecraft.getInstance().player != null) {
            if (System.currentTimeMillis() - lastMenuClosedAtMs < 200L) {
                return null;
            }
            lastMenuOpenedAtMs = System.currentTimeMillis();
            Minecraft.getInstance().getSoundManager().play(
                    SimpleSoundInstance.forUI(com.aincrad.ui.SaoUiSounds.SAO_MENU_CLOSE, 1.0F, 0.65F));
            return openAtInventory();
        }
        return newScreen;
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }

    @Override
    public void onClose() {
        if (closingAtMs == 0L) {
            closingAtMs = System.currentTimeMillis();
            lastMenuClosedAtMs = closingAtMs;
            lastClosedAtMs = closingAtMs;
            if (this.minecraft != null) {
                while (this.minecraft.options.keyInventory.consumeClick()) {}
                this.minecraft.getSoundManager().play(
                        SimpleSoundInstance.forUI(com.aincrad.ui.SaoUiSounds.SAO_MENU_CLOSE, 1.0F, 0.65F));
            }
        }
    }

    private float getOutQuart(long sinceMs, float durationMs) {
        float t = Mth.clamp((System.currentTimeMillis() - sinceMs) / durationMs, 0.0F, 1.0F);
        float inv = 1.0F - t;
        return 1.0F - inv * inv * inv * inv;
    }

    private void playSound(net.minecraft.sounds.SoundEvent sound, float pitch) {
        if (this.minecraft != null) {
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, 0.65F));
        }
    }

    private static float cyclicDelta(int idx, float centerPos) {
        return cyclicDeltaN(idx, centerPos, 5);
    }

    private static float cyclicDeltaN(int idx, float centerPos, int n) {
        if (n <= 0) return 0.0F;
        float half = n * 0.5F;
        float d = (idx - centerPos) % n;
        if (d > half) d -= n;
        if (d < -half) d += n;
        return d;
    }

    /** Layout metrics in true physical framebuffer pixels (1920x1080 baseline). */
    private record Layout(
            int fbW, int fbH, float uiScale,
            int centerX, int centerY,
            int orbSize, int stepY,
            int subX, int subW, int rowH, int rowGap,
            int casX, int casW
    ) {}

    private Layout computeLayout() {
        int fbW = this.minecraft != null ? this.minecraft.getWindow().getWidth() : 1920;
        int fbH = this.minecraft != null ? this.minecraft.getWindow().getHeight() : 1080;
        SaoUiLayoutConfig.Entry wheelCfg = SaoUiLayoutConfig.get(SaoUiLayoutConfig.ID_MENU_WHEEL);
        float s = Math.max(0.55F, (fbH / 1080.0F) * wheelCfg.scale);
        int orbSize = Math.round(82 * s);
        int stepY = Math.round(94 * s);
        int centerX = fbW / 2 - (menuExpanded ? Math.round(112 * s) : 0) + Math.round(wheelCfg.offsetX);
        int centerY = fbH / 2 + Math.round(wheelCfg.offsetY);
        int subW = Math.round(224 * s);
        int rowH = Math.round(58 * s);
        int rowGap = Math.max(3, Math.round(4 * s));
        int subX = centerX + orbSize / 2 + Math.round(28 * s);
        int casW = Math.round(232 * s);
        int casX = subX + subW + Math.round(18 * s);
        return new Layout(fbW, fbH, s, centerX, centerY, orbSize, stepY, subX, subW, rowH, rowGap, casX, casW);
    }

    private boolean isProfileBrowserOpen() {
        return menuExpanded && activeTab == 1 && (selectedSubRow == 0 || selectedSubRow == 1 || selectedSubRow == 3);
    }

    private boolean isProfileEquipmentOpen() {
        return menuExpanded && activeTab == 1 && selectedSubRow == 2;
    }

    private boolean isProfileStatusOpen() {
        return menuExpanded && activeTab == 1 && selectedSubRow == 5;
    }

    private boolean isProfileSkillsOpen() {
        return menuExpanded && activeTab == 1 && selectedSubRow == 4;
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (isProfileBrowserOpen() && searchFocused && !Character.isISOControl(codePoint)) {
            if (searchQuery.length() < 24) {
                searchQuery += codePoint;
                itemScrollOffset = 0;
                selectedItemIdx = -1;
            }
            return true;
        }
        return super.charTyped(codePoint, modifiers);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (isProfileBrowserOpen() && searchFocused) {
            if (keyCode == 259 && !searchQuery.isEmpty()) { // Backspace (Ctrl+Backspace clears all)
                searchQuery = (modifiers & 2) != 0 ? "" : searchQuery.substring(0, searchQuery.length() - 1);
                itemScrollOffset = 0;
                selectedItemIdx = -1;
                return true;
            }
            if (keyCode == 256) { // Escape unfocuses search first
                searchFocused = false;
                return true;
            }
            if (keyCode != 257 && keyCode != 335) return true; // Consume typing keys
        } else if (isProfileBrowserOpen() && (keyCode == 47 || (keyCode == 70 && (modifiers & 2) != 0))) {
            // '/' or Ctrl+F focuses search bar immediately
            searchFocused = true;
            return true;
        }
        if (dialogMode != 0 && keyCode == 256) {
            dialogMode = 0;
            playSound(com.aincrad.ui.SaoUiSounds.SAO_MENU_CLOSE, 1.0F);
            return true;
        }
        if (keyCode == 258 || (this.minecraft != null && this.minecraft.options.keyInventory.matches(keyCode, scanCode))) {
            this.onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY == 0 || this.minecraft == null) return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        double gs = this.minecraft.getWindow().getGuiScale();
        double px = mouseX * gs;
        double py = mouseY * gs;
        Layout L = computeLayout();
        int step = scrollY > 0 ? -1 : 1;

        if (dialogMode != 0) return true;
        if (menuExpanded) {
            String[] rows = SUB_ROWS[activeTab];
            boolean hasCascade = selectedSubRow >= 0 && selectedSubRow < rows.length
                    && CASCADE_ROWS[activeTab][selectedSubRow] != null && dialogMode == 0;

            // 0. Scroll Right Item Browser panel (when Items / Equipment / Pouch is open on Profile!)
            int browserX = L.subX + L.subW + Math.round(24 * L.uiScale);
            int browserW = Math.round(350 * L.uiScale);
            if (isProfileBrowserOpen() && px >= browserX - 10 && px <= browserX + browserW + 10) {
                int maxScroll = Math.max(0, buildInlineItems().size() - 5);
                itemScrollOffset = Mth.clamp(itemScrollOffset + step, 0, maxScroll);
                playSound(com.aincrad.ui.SaoUiSounds.SAO_MENU_CLICK, 1.12F);
                return true;
            }
            if (isProfileSkillsOpen() && px >= browserX - 10 && px <= browserX + browserW + 10) {
                int maxScroll = Math.max(0, buildSaoSkillEntries().size() - 6);
                skillScrollOffset = Mth.clamp(skillScrollOffset + step, 0, maxScroll);
                playSound(com.aincrad.ui.SaoUiSounds.SAO_MENU_CLICK, 1.12F);
                return true;
            }

            // 1. Scroll 2nd cascading sub-menu if cursor is over it!
            if (hasCascade && px >= L.casX - 10 && px <= L.casX + L.casW + 10) {
                String[] casRows = CASCADE_ROWS[activeTab][selectedSubRow];
                if (casRows.length >= 4) {
                    casScrollCenter = (casScrollCenter + step + casRows.length) % casRows.length;
                } else {
                    casScrollCenter = Mth.clamp(casScrollCenter + step, 0, casRows.length - 1);
                }
                playSound(com.aincrad.ui.SaoUiSounds.SAO_MENU_CLICK, 1.08F);
                return true;
            }
            // 2. Scroll 1st sub-menu if cursor is over it (infinite cyclic wrap when >= 4 rows!)
            if (px >= L.subX - 10 && px <= L.subX + L.subW + 10) {
                if (rows.length >= 4) {
                    subScrollCenter = (subScrollCenter + step + rows.length) % rows.length;
                } else {
                    subScrollCenter = Mth.clamp(subScrollCenter + step, 0, rows.length - 1);
                }
                playSound(com.aincrad.ui.SaoUiSounds.SAO_MENU_CLICK, 1.04F);
                return true;
            }
        }

        // 3. Otherwise rotate the 5-orb vertical carousel!
        activeTab = (activeTab + step + 5) % 5;
        selectedSubRow = -1;
        dialogMode = 0;
        subScrollCenter = SUB_ROWS[activeTab].length / 2;
        visualSubScroll = subScrollCenter;
        if (menuExpanded && dialogMode == 0) {
            subOpenedAtMs = System.currentTimeMillis();
        }
        playSound(com.aincrad.ui.SaoUiSounds.SAO_MENU_CLICK, 1.0F);
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (this.minecraft == null) return;
        double guiScale = this.minecraft.getWindow().getGuiScale();
        float invScale = (float) (1.0 / guiScale);
        int pmx = (int) Math.round(mouseX * guiScale);
        int pmy = (int) Math.round(mouseY * guiScale);

        int fbW = this.minecraft.getWindow().getWidth();
        int fbH = this.minecraft.getWindow().getHeight();

        // Frame-rate-independent delta time (smooth at 60Hz, 144Hz, or 240Hz!)
        long nowNs = System.nanoTime();
        float dt = lastFrameNs == 0L ? 0.016F : Mth.clamp((nowNs - lastFrameNs) / 1_000_000_000.0F, 0.001F, 0.05F);
        lastFrameNs = nowNs;
        float gazeAlpha = 1.0F - (float) Math.exp(-8.5 * dt);
        float wheelAlpha = 1.0F - (float) Math.exp(-14.0 * dt);

        // Buttery sub-pixel forward cursor follow (uses float translate, zero integer snapping!)
        float targetGazeX = ((pmx / (float) Math.max(1, fbW)) - 0.5F) * 14.0F;
        float targetGazeY = ((pmy / (float) Math.max(1, fbH)) - 0.5F) * 10.0F;
        smoothGazeX = Mth.lerp(gazeAlpha, smoothGazeX, targetGazeX);
        smoothGazeY = Mth.lerp(gazeAlpha, smoothGazeY, targetGazeY);

        // Smooth cyclic wheel & sub-menu scroll interpolation
        float diff = cyclicDelta(activeTab, visualWheelOffset);
        visualWheelOffset = (visualWheelOffset + diff * wheelAlpha + 5.0F) % 5.0F;

        int subLen = SUB_ROWS[activeTab].length;
        if (subLen >= 4) {
            float sDiff = cyclicDeltaN(subScrollCenter, visualSubScroll, subLen);
            visualSubScroll = (visualSubScroll + sDiff * wheelAlpha + subLen) % subLen;
        } else {
            visualSubScroll = Mth.lerp(wheelAlpha, visualSubScroll, subScrollCenter);
        }

        if (selectedSubRow >= 0 && selectedSubRow < subLen && CASCADE_ROWS[activeTab][selectedSubRow] != null) {
            int casLen = CASCADE_ROWS[activeTab][selectedSubRow].length;
            if (casLen >= 4) {
                float cDiff = cyclicDeltaN(casScrollCenter, visualCasScroll, casLen);
                visualCasScroll = (visualCasScroll + cDiff * wheelAlpha + casLen) % casLen;
            } else {
                visualCasScroll = Mth.lerp(wheelAlpha, visualCasScroll, casScrollCenter);
            }
        } else {
            visualCasScroll = Mth.lerp(wheelAlpha, visualCasScroll, casScrollCenter);
        }

        Layout L = computeLayout();

        // Smooth open/close hologram animation for ESC / Inventory menu!
        float menuAnimT;
        if (closingAtMs > 0L) {
            float cp = Mth.clamp((System.currentTimeMillis() - closingAtMs) / 160.0F, 0.0F, 1.0F);
            if (cp >= 1.0F) {
                lastMenuClosedAtMs = System.currentTimeMillis();
                lastClosedAtMs = lastMenuClosedAtMs;
                super.onClose();
                return;
            }
            float inv = 1.0F - cp;
            menuAnimT = inv * inv * inv;
        } else {
            float op = Mth.clamp((System.currentTimeMillis() - openedAtMs) / 190.0F, 0.0F, 1.0F);
            float inv = 1.0F - op;
            menuAnimT = 1.0F - inv * inv * inv;
        }
        float menuScaleX = 0.92F + 0.08F * menuAnimT;
        float menuScaleY = 0.08F + 0.92F * menuAnimT;

        // =========================================================================
        // ENTER TRUE 1:1 NATIVE PHYSICAL MONITOR PIXEL SPACE (1920x1080 / 1440p / 4K)!
        // =========================================================================
        g.pose().pushPose();
        g.pose().scale(invScale, invScale, 1.0F);

        // Subtle dark vignette keeping the 3D world crisp behind floating holographic glass
        int vigA = Math.round(0x1A * menuAnimT);
        g.fill(0, 0, L.fbW, L.fbH, (vigA << 24) | 0x080E18);

        // Snap gaze offset to whole physical pixels so text & borders stay razor-sharp while moving the mouse
        int gazeX = Math.round(smoothGazeX);
        int gazeY = Math.round(smoothGazeY);
        g.pose().translate(gazeX, gazeY, 0.0F);
        if (menuAnimT < 0.999F) {
            g.pose().translate(L.centerX, L.centerY, 0.0F);
            g.pose().scale(menuScaleX, menuScaleY, 1.0F);
            g.pose().translate(-L.centerX, -L.centerY, 0.0F);
        }
        int adjPmx = pmx - gazeX;
        int adjPmy = pmy - gazeY;

        // =========================================================================
        // 1. ROTATING VERTICAL 5-ORB FROSTED GLASS WHEEL (NO hover zoom!)
        //    - Idle: translucent frosted grey glass
        //    - Hover: luminous frosted-white highlight (NOT orange yet!)
        //    - Clicked / Active: radiant golden-amber glow (#F5A800) + white icon!
        // =========================================================================
        int hitR = L.orbSize / 2 + 4;
        for (int i = 0; i < 5; i++) {
            float itemAppear = getOutQuart(openedAtMs + i * 24L, 220.0F);
            float rel = cyclicDelta(i, visualWheelOffset);
            float midXf = L.centerX;
            float midYf = L.centerY + rel * L.stepY - (1.0F - itemAppear) * 20.0F * L.uiScale;

            boolean hovered = distSq(adjPmx, adjPmy, Math.round(midXf), Math.round(midYf)) <= hitR * hitR;
            boolean isCenterActive = menuExpanded && (i == activeTab);

            int drawSize = L.orbSize;
            int iconSize = Math.round(42 * L.uiScale);

            ResourceLocation bgTex = isCenterActive ? CIRCLE_ACTIVE : (hovered ? CIRCLE_HOVER : CIRCLE_INACTIVE);
            ResourceLocation icTex = isCenterActive ? TAB_ICONS_WHITE[i] : TAB_ICONS_DARK[i];

            g.pose().pushPose();
            g.pose().translate(midXf, midYf, 0.0F);
            SaoTextureHelper.blitSmooth(g, bgTex, -drawSize / 2, -drawSize / 2, drawSize, drawSize);
            SaoTextureHelper.blitSmooth(g, icTex, -iconSize / 2, -iconSize / 2, iconSize, iconSize);
            g.pose().popPose();
        }

        // Apply user's live menu text nudge & font scale!
        SaoUiLayoutConfig.Entry txtCfg = SaoUiLayoutConfig.get(SaoUiLayoutConfig.ID_MENU_TEXT);
        SaoFont.setActiveTextNudge(txtCfg.textOffsetX, txtCfg.textOffsetY, txtCfg.textScale);

        if (menuExpanded) {
            if (dialogMode != 0) {
                renderConfirmationDialog(g, L, adjPmx, adjPmy);
            } else {
                renderSubMenus(g, L, adjPmx, adjPmy);
                if (activeTab == 1 && this.minecraft.player != null) {
                    InlineItem inspected = getSelectedInlineItem();
                    if (isProfileBrowserOpen() && inspected != null) {
                        renderLeftItemInspectorCard(g, L, inspected, adjPmx, adjPmy);
                    } else if (isProfileEquipmentOpen() && selectedEquipSlot >= 0) {
                        renderLeftEquippedSlotCard(g, L, this.minecraft.player, adjPmx, adjPmy);
                    } else if (isProfileSkillsOpen()) {
                        List<SaoSkillEntry> skList = buildSaoSkillEntries();
                        int skIdx = Mth.clamp(selectedSkillIdx, 0, Math.max(0, skList.size() - 1));
                        if (!skList.isEmpty()) {
                            renderLeftSkillDetailCard(g, L, skList.get(skIdx), adjPmx, adjPmy);
                        }
                    } else {
                        renderCharacterProfileCard(g, L, this.minecraft.player, adjPmx, adjPmy);
                    }
                }
            }
        }
        SaoFont.clearTextNudge();

        // Top-Center "FIELD TIME" + Bottom-Right Live SAO Clock (1:1 with reference video!)
        int screenPhysW = (int) Math.round(this.width * guiScale);
        int screenPhysH = (int) Math.round(this.height * guiScale);
        java.time.LocalDateTime nowTime = java.time.LocalDateTime.now();
        String fieldClock = String.format("FIELD TIME  %02d:%02d:%02d", nowTime.getHour(), nowTime.getMinute(), nowTime.getSecond());
        var fieldComp = SaoFont.hdText(fieldClock);
        int fieldW = this.font.width(fieldComp);
        g.drawString(this.font, fieldComp, (screenPhysW - fieldW) / 2, Math.round(18 * L.uiScale), 0xFFF8FAFC, true);

        String hm = String.format("%02d:%02d", nowTime.getHour(), nowTime.getMinute());
        String ymd = String.format("%04d/%02d/%02d", nowTime.getYear(), nowTime.getMonthValue(), nowTime.getDayOfMonth());
        int clockRightX = screenPhysW - Math.round(28 * L.uiScale);
        int clockY = screenPhysH - Math.round(52 * L.uiScale);
        var hmComp = SaoFont.hdText(hm);
        var ymdComp = SaoFont.hdText(ymd);
        g.drawString(this.font, hmComp, clockRightX - this.font.width(hmComp), clockY, 0xFFF8FAFC, true);
        g.drawString(this.font, ymdComp, clockRightX - this.font.width(ymdComp), clockY + Math.round(20 * L.uiScale), 0xCC94A3B8, true);

        // Undo gaze translate before drawing fixed Top-Right "[Editar Menu]" toolbar!
        g.pose().translate(-gazeX, -gazeY, 0.0F);
        renderMenuEditToolbar(g, screenPhysW, Math.max(0.65F, screenPhysH / 1080.0F), pmx, pmy);

        g.pose().popPose();

        // Render LIVE 3D animated player inside the Left Character Profile Card (only when NOT inspecting an item!)
        if (menuExpanded && activeTab == 1 && this.minecraft.player != null
                && !(isProfileBrowserOpen() && getSelectedInlineItem() != null)
                && !(isProfileEquipmentOpen() && selectedEquipSlot >= 0)
                && !isProfileSkillsOpen()) {
            renderProfileCard3DAvatar(g, L, guiScale, mouseX, mouseY);
        }
    }

    private void renderCharacterProfileCard(GuiGraphics g, Layout L, Player player, int pmx, int pmy) {
        float cardT = getOutQuart(subOpenedAtMs, 260.0F);
        int cardW = Math.round(308 * L.uiScale);
        int cardH = Math.round(476 * L.uiScale);
        int cardX = L.centerX - L.orbSize / 2 - Math.round(28 * L.uiScale) - cardW;
        int cardY = Mth.clamp(L.centerY - cardH / 2, 24, L.fbH - cardH - 24);
        int curH = Math.max(20, Math.round(cardH * cardT));

        // Soft holographic drop shadow + clean frosted-white SAO card
        g.fill(cardX + 4, cardY + 4, cardX + cardW + 4, cardY + curH + 4, (Math.round(52 * cardT) << 24) | 0x000000);
        g.fillGradient(cardX, cardY, cardX + cardW, cardY + curH,
                (Math.round(244 * cardT) << 24) | 0xF5F7FA,
                (Math.round(238 * cardT) << 24) | 0xE6EAEF);
        g.fill(cardX, cardY, cardX + cardW, cardY + 1, (Math.round(245 * cardT) << 24) | 0xFFFFFF);

        // Right-pointing white triangle pointing straight at the glowing Profile orb!
        int ptrW = Math.round(16 * L.uiScale);
        int ptrH = Math.round(24 * L.uiScale);
        if (cardT > 0.25F) {
            SaoTextureHelper.blitSmooth(g, MENU_POINTER_RIGHT, cardX + cardW - 1, L.centerY - ptrH / 2, ptrW, ptrH);
        }

        if (cardT < 0.35F) return;
        int alpha = Math.round(255 * cardT);

        // 1. Header: UPPERCASE player name + underline + Class & Level subtitle (generous spacing for 20px HD font!)
        String playerName = ClientStatsCache.getDisplayName(player.getName().getString()).toUpperCase();
        var nameComp = SaoFont.hdText(playerName);
        SaoFont.drawCenteredFitted(g, this.font, nameComp, cardX, cardY + Math.round(12 * L.uiScale), cardW, Math.round(30 * L.uiScale), Math.round(16 * L.uiScale), (alpha << 24) | 0x2A3038, false);

        int divY = cardY + Math.round(48 * L.uiScale);
        g.fill(cardX + Math.round(22 * L.uiScale), divY, cardX + cardW - Math.round(22 * L.uiScale), divY + 2, (Math.round(180 * cardT) << 24) | 0x646D78);

        boolean mainSword = player.getMainHandItem().getItem() instanceof SwordItem || player.getMainHandItem().getItem() instanceof SaoWeaponItem;
        boolean offSword = player.getOffhandItem().getItem() instanceof SwordItem || player.getOffhandItem().getItem() instanceof SaoWeaponItem;
        String role = (mainSword && offSword) ? "Dual Blades" : (mainSword || offSword ? "Swordsman" : "Adventurer");
        String subTitle = role + " LV " + ClientStatsCache.level;
        var subComp = SaoFont.hdText(subTitle);
        SaoFont.drawCenteredFitted(g, this.font, subComp, cardX, divY + Math.round(6 * L.uiScale), cardW, Math.round(26 * L.uiScale), Math.round(16 * L.uiScale), (alpha << 24) | 0x6B7280, false);

        // 2. Curved arcs of circular equipment slots around the 3D character!
        int slotSz = Math.round(42 * L.uiScale);
        int iconSz = Math.round(22 * L.uiScale);
        int midX = cardX + cardW / 2;
        int midY = cardY + Math.round(222 * L.uiScale);
        int tint = (alpha << 24) | 0xFFFFFF;

        // Left Arc (5 slots): Helmet, Guard/Shield, Chestplate, Leggings, Boots
        ItemStack[] leftStacks = {
                player.getItemBySlot(EquipmentSlot.HEAD),
                ItemStack.EMPTY,
                player.getItemBySlot(EquipmentSlot.CHEST),
                player.getItemBySlot(EquipmentSlot.LEGS),
                player.getItemBySlot(EquipmentSlot.FEET)
        };
        ResourceLocation[] leftIcons = { ICON_HELMET, ICON_EQUIP_SHIELD, ICON_CHESTPLATE, ICON_LEGGINGS, ICON_BOOTS };
        float[] leftAngles = { -58.0F, -29.0F, 0.0F, 29.0F, 58.0F };
        float rx = 108.0F * L.uiScale;
        float ry = 132.0F * L.uiScale;

        for (int i = 0; i < 5; i++) {
            double rad = Math.toRadians(leftAngles[i]);
            int sx = midX - Math.round((float) Math.cos(rad) * rx);
            int sy = midY + Math.round((float) Math.sin(rad) * ry);
            drawProfileEquipSlot(g, sx, sy, slotSz, iconSz, leftStacks[i], leftIcons[i], tint);
        }

        // Right Arc (6 slots): Amulet, Cloak, Main Weapon, Sub Weapon, Shield, Ring
        ItemStack[] rightStacks = {
                ItemStack.EMPTY,
                ItemStack.EMPTY,
                player.getMainHandItem(),
                offSword ? player.getOffhandItem() : ItemStack.EMPTY,
                !offSword ? player.getOffhandItem() : ItemStack.EMPTY,
                ItemStack.EMPTY
        };
        ResourceLocation[] rightIcons = { ICON_EQUIP_AMULET, ICON_EQUIP_CLOAK, ICON_EQUIP_SWORD, ICON_EQUIP_SWORD, ICON_EQUIP_SHIELD, ICON_EQUIP_RING };
        float[] rightAngles = { -62.0F, -37.0F, -12.0F, 12.0F, 37.0F, 62.0F };

        for (int i = 0; i < 6; i++) {
            double rad = Math.toRadians(rightAngles[i]);
            int sx = midX + Math.round((float) Math.cos(rad) * rx);
            int sy = midY + Math.round((float) Math.sin(rad) * ry);
            drawProfileEquipSlot(g, sx, sy, slotSz, iconSz, rightStacks[i], rightIcons[i], tint);
        }

        // 3. Bottom HP & LV/EXP Bars (clean generous spacing for 20px HD font, zero overlap!)
        int barX = cardX + Math.round(22 * L.uiScale);
        int barW = cardW - Math.round(44 * L.uiScale);
        int barH = Math.round(10 * L.uiScale);

        // HP row
        int hpLabelY = cardY + cardH - Math.round(112 * L.uiScale);
        int curHp = Math.max(0, Math.round(player.getHealth()));
        int maxHp = Math.max(1, Math.round(player.getMaxHealth()));
        float hpRatio = Mth.clamp(player.getHealth() / Math.max(1.0F, player.getMaxHealth()), 0.0F, 1.0F);
        int hpColor = hpRatio > 0.50F ? 0x4ADE80 : (hpRatio > 0.25F ? 0xEAB308 : 0xEF4444);

        g.drawString(this.font, SaoFont.hdText("HP"), barX, hpLabelY, (alpha << 24) | 0x2A3038, false);
        var hpVal = SaoFont.hdText(curHp + " / " + maxHp);
        g.drawString(this.font, hpVal, barX + barW - this.font.width(hpVal), hpLabelY, (alpha << 24) | 0x6B7280, false);

        int hpBarY = hpLabelY + Math.round(16 * L.uiScale);
        g.fill(barX - 1, hpBarY - 1, barX + barW + 1, hpBarY + barH + 1, (alpha << 24) | 0x262B32);
        g.fill(barX, hpBarY, barX + barW, hpBarY + barH, (alpha << 24) | 0x3E444D);
        g.fill(barX, hpBarY, barX + Math.round(barW * hpRatio), hpBarY + barH, (alpha << 24) | hpColor);

        // LV / EXP row (generous 34px gap below HP bar so 20px HD glyphs NEVER touch the HP bar!)
        int lvLabelY = hpBarY + barH + Math.round(28 * L.uiScale);
        int xpNeeded = Math.max(1, ClientStatsCache.xpNeeded);
        int curXp = ClientStatsCache.xp;
        float xpRatio = Mth.clamp((float) curXp / xpNeeded, 0.0F, 1.0F);

        g.drawString(this.font, SaoFont.hdText("LV " + ClientStatsCache.level), barX, lvLabelY, (alpha << 24) | 0x2A3038, false);
        var xpVal = SaoFont.hdText(curXp + " / " + xpNeeded);
        g.drawString(this.font, xpVal, barX + barW - this.font.width(xpVal), lvLabelY, (alpha << 24) | 0x6B7280, false);

        int xpBarY = lvLabelY + Math.round(16 * L.uiScale);
        g.fill(barX - 1, xpBarY - 1, barX + barW + 1, xpBarY + barH + 1, (alpha << 24) | 0x262B32);
        g.fill(barX, xpBarY, barX + barW, xpBarY + barH, (alpha << 24) | 0x3E444D);
        g.fill(barX, xpBarY, barX + Math.round(barW * xpRatio), xpBarY + barH, (alpha << 24) | 0x5BC0EB);
    }

    private void drawProfileEquipSlot(GuiGraphics g, int cx, int cy, int slotSz, int iconSz,
                                      ItemStack stack, ResourceLocation placeholderIcon, int tint) {
        // Crisp outer white ring + charcoal badge circle
        int ringSz = slotSz + 6;
        SaoTextureHelper.blitSmoothTinted(g, ROW_BADGE_ACTIVE, cx - ringSz / 2, cy - ringSz / 2, ringSz, ringSz, tint);
        SaoTextureHelper.blitSmoothTinted(g, ROW_BADGE, cx - slotSz / 2, cy - slotSz / 2, slotSz, slotSz, tint);
        if (!stack.isEmpty()) {
            float itemScale = (slotSz * 0.68F) / 16.0F;
            g.pose().pushPose();
            g.pose().translate(cx - 8.0F * itemScale, cy - 8.0F * itemScale, 50.0F);
            g.pose().scale(itemScale, itemScale, 1.0F);
            g.renderItem(stack, 0, 0);
            g.pose().popPose();
        } else {
            SaoTextureHelper.blitSmoothTinted(g, placeholderIcon, cx - iconSz / 2, cy - iconSz / 2, iconSz, iconSz, tint);
        }
    }

    private void renderProfileCard3DAvatar(GuiGraphics g, Layout L, double guiScale, int mouseX, int mouseY) {
        float cardT = getOutQuart(subOpenedAtMs, 260.0F);
        if (cardT < 0.45F || this.minecraft == null || this.minecraft.player == null) return;

        int cardW = Math.round(308 * L.uiScale);
        int cardH = Math.round(476 * L.uiScale);
        int cardX = L.centerX - L.orbSize / 2 - Math.round(28 * L.uiScale) - cardW + Math.round(smoothGazeX);
        int cardY = Mth.clamp(L.centerY - cardH / 2, 24, L.fbH - cardH - 24) + Math.round(smoothGazeY);

        int gx0 = (int) Math.round((cardX + 58 * L.uiScale) / guiScale);
        int gy0 = (int) Math.round((cardY + 76 * L.uiScale) / guiScale);
        int gx1 = (int) Math.round((cardX + cardW - 58 * L.uiScale) / guiScale);
        int gy1 = (int) Math.round((cardY + cardH - 118 * L.uiScale) / guiScale);
        int entityScale = Math.max(24, (int) Math.round((118 * L.uiScale) / guiScale));

        InventoryScreen.renderEntityInInventoryFollowsMouse(g, gx0, gy0, gx1, gy1, entityScale, 0.0625F, (float) mouseX, (float) mouseY, this.minecraft.player);
    }

    private void renderSubMenus(GuiGraphics g, Layout L, int pmx, int pmy) {
        if (dialogMode != 0) {
            renderConfirmationDialog(g, L, pmx, pmy);
            return;
        }
        String[] rows = SUB_ROWS[activeTab];
        float subT = getOutQuart(subOpenedAtMs, 240.0F);
        int rowStride = L.rowH + L.rowGap;

        boolean hasActiveCascade = selectedSubRow >= 0
                && selectedSubRow < rows.length
                && (CASCADE_ROWS[activeTab][selectedSubRow] != null
                    || isProfileBrowserOpen()
                    || isProfileEquipmentOpen()
                    || isProfileStatusOpen()
                    || isProfileSkillsOpen());

        // Flush pointer attached cleanly to the left edge of the middle row (1:1 reference print!)
        int ptrW = Math.round(15 * L.uiScale);
        int ptrH = Math.round(24 * L.uiScale);
        if (subT > 0.20F) {
            SaoTextureHelper.blitSmooth(g, hasActiveCascade ? MENU_POINTER_ACTIVE : MENU_POINTER,
                    L.subX - ptrW + 1, L.centerY - ptrH / 2, ptrW, ptrH);
        }

        for (int r = 0; r < rows.length; r++) {
            float relRow = rows.length >= 4 ? cyclicDeltaN(r, visualSubScroll, rows.length) : (r - visualSubScroll);
            if (Math.abs(relRow) > 2.4F) continue;

            int ry = L.centerY + Math.round(relRow * rowStride) - L.rowH / 2;
            // Faded edge rows ("desbaste") stay faded & non-hoverable even when cursor is over them (1:1 video!)
            boolean isTopFade = !hasActiveCascade && rows.length >= 4 && relRow <= -1.45F;
            boolean isBotFade = !hasActiveCascade && rows.length >= 4 && relRow >= 1.45F;
            boolean isEdgeFaded = isTopFade || isBotFade;
            boolean rowHover = !isEdgeFaded && pmx >= L.subX && pmx <= L.subX + L.subW && pmy >= ry && pmy < ry + L.rowH;
            boolean isSelectedParent = (r == selectedSubRow && hasActiveCascade);
            boolean dimmed = hasActiveCascade && !isSelectedParent && !rowHover;

            float baseAlpha = subT * (dimmed ? 0.46F : 1.0F);
            int aTop = isTopFade ? 0 : Math.round(234 * baseAlpha);
            int aBot = isBotFade ? 0 : Math.round(216 * baseAlpha);
            float contentAlpha = subT * (dimmed ? 0.46F : (isEdgeFaded ? 0.44F : 1.0F));

            if (isSelectedParent || rowHover) {
                g.fill(L.subX, ry, L.subX + L.subW, ry + L.rowH, (Math.round((isSelectedParent ? 252 : 238) * subT) << 24) | 0xF2A900);
                g.fill(L.subX, ry + L.rowH, L.subX + L.subW, ry + L.rowH + 1, (Math.round(160 * subT) << 24) | 0x201800);
            } else {
                // Smooth silver-white metallic gradient with true 0%->90% top/bottom dissolve ("desbaste")!
                g.fillGradient(L.subX, ry, L.subX + L.subW, ry + L.rowH, (aTop << 24) | 0xE8EBEE, (aBot << 24) | 0xC6CCD3);
                if (!isTopFade) {
                    g.fill(L.subX, ry, L.subX + L.subW, ry + 1, (Math.round(180 * baseAlpha) << 24) | 0xFFFFFF);
                }
                if (!isBotFade) {
                    g.fill(L.subX, ry + L.rowH, L.subX + L.subW, ry + L.rowH + 1, (Math.round(170 * baseAlpha) << 24) | 0x161A20);
                }
            }

            // Holographic 1px horizontal scanlines while materializing (first 240ms)
            if (subT < 0.96F) {
                int scanAlpha = Math.round((1.0F - subT) * 110.0F * contentAlpha);
                int scanCol = (scanAlpha << 24) | 0xFFFFFF;
                for (int sy = ry + 2; sy < ry + L.rowH; sy += 5) {
                    g.fill(L.subX, sy, L.subX + L.subW, sy + 1, scanCol);
                }
            }

            int badgeSz = Math.round(36 * L.uiScale);
            int iconSz = Math.round(23 * L.uiScale);
            int bx = L.subX + Math.round(14 * L.uiScale);
            int by = ry + (L.rowH - badgeSz) / 2;
            int tint = (Math.round(255 * contentAlpha) << 24) | 0xFFFFFF;

            boolean orangeRow = isSelectedParent || rowHover;
            SaoTextureHelper.blitSmoothTinted(g, orangeRow ? ROW_BADGE_ACTIVE : ROW_BADGE, bx, by, badgeSz, badgeSz, tint);
            ResourceLocation rowIcon = getRowIcon(activeTab, r, orangeRow);
            SaoTextureHelper.blitSmoothTinted(g, rowIcon, bx + (badgeSz - iconSz) / 2, by + (badgeSz - iconSz) / 2, iconSz, iconSz, tint);

            int textAlpha = Math.max(24, Math.round(255 * contentAlpha));
            int textRgb = orangeRow ? 0x1A1F26 : 0x363B42;
            int textY = ry + (L.rowH - 18) / 2;
            g.drawString(this.font, SaoFont.hdText(rows[r]), bx + badgeSz + Math.round(14 * L.uiScale), textY, (textAlpha << 24) | textRgb, false);
        }

        // =========================================================================
        // 2. RIGHT PANEL: Either 1:1 Searchable SAO Item Browser (Profile -> Items/Equipment/Pouch)
        //    OR standard 2nd Cascading Sub-Menu (Social/Settings)!
        // =========================================================================
        if (isProfileBrowserOpen() && dialogMode == 0) {
            float selRel = rows.length >= 4 ? cyclicDeltaN(selectedSubRow, visualSubScroll, rows.length) : (selectedSubRow - visualSubScroll);
            int parentMidY = L.centerY + Math.round(selRel * rowStride);
            renderProfileRightBrowser(g, L, parentMidY, pmx, pmy);
        } else if (isProfileEquipmentOpen() && dialogMode == 0) {
            float selRel = rows.length >= 4 ? cyclicDeltaN(selectedSubRow, visualSubScroll, rows.length) : (selectedSubRow - visualSubScroll);
            int parentMidY = L.centerY + Math.round(selRel * rowStride);
            renderProfileEquipmentSlotsPanel(g, L, parentMidY, pmx, pmy);
        } else if (isProfileStatusOpen() && dialogMode == 0) {
            renderProfileStatusPanel(g, L, pmx, pmy);
        } else if (isProfileSkillsOpen() && dialogMode == 0) {
            renderProfileSkillsPanel(g, L, pmx, pmy);
        } else if (hasActiveCascade && dialogMode == 0 && CASCADE_ROWS[activeTab][selectedSubRow] != null) {
            String[] casRows = CASCADE_ROWS[activeTab][selectedSubRow];
            float casT = getOutQuart(cascadeOpenedAtMs, 220.0F);
            float selRel = rows.length >= 4 ? cyclicDeltaN(selectedSubRow, visualSubScroll, rows.length) : (selectedSubRow - visualSubScroll);
            int parentMidY = L.centerY + Math.round(selRel * rowStride);

            if (casT > 0.20F) {
                SaoTextureHelper.blitSmooth(g, MENU_POINTER, L.casX - ptrW + 1, parentMidY - ptrH / 2, ptrW, ptrH);
            }

            boolean has3rdPanel = (activeTab == 1 && selectedCasRow >= 0 && selectedCasRow < casRows.length);
            for (int c = 0; c < casRows.length; c++) {
                float relC = casRows.length >= 4 ? cyclicDeltaN(c, visualCasScroll, casRows.length) : (c - visualCasScroll);
                if (Math.abs(relC) > 2.4F) continue;

                int cy = parentMidY + Math.round(relC * rowStride) - L.rowH / 2;
                boolean isSelCas = has3rdPanel && (c == selectedCasRow);
                boolean cDimmed = has3rdPanel && !isSelCas;
                boolean cTopFade = !has3rdPanel && casRows.length >= 4 && relC <= -1.45F;
                boolean cBotFade = !has3rdPanel && casRows.length >= 4 && relC >= 1.45F;
                boolean cEdgeFaded = cTopFade || cBotFade;
                boolean cHover = !cEdgeFaded && !has3rdPanel && pmx >= L.casX && pmx <= L.casX + L.casW && pmy >= cy && pmy < cy + L.rowH;

                float cBase = casT * (cDimmed ? 0.46F : 1.0F);
                int caTop = cTopFade ? 0 : Math.round(234 * cBase);
                int caBot = cBotFade ? 0 : Math.round(216 * cBase);
                float cContentAlpha = casT * (cDimmed ? 0.46F : (cEdgeFaded ? 0.44F : 1.0F));

                if (isSelCas || cHover) {
                    g.fill(L.casX, cy, L.casX + L.casW, cy + L.rowH, (Math.round((isSelCas ? 252 : 238) * casT) << 24) | 0xF2A900);
                    g.fill(L.casX, cy + L.rowH, L.casX + L.casW, cy + L.rowH + 1, (Math.round(160 * casT) << 24) | 0x201800);
                } else {
                    g.fillGradient(L.casX, cy, L.casX + L.casW, cy + L.rowH, (caTop << 24) | 0xE8EBEE, (caBot << 24) | 0xC6CCD3);
                    if (!cTopFade) g.fill(L.casX, cy, L.casX + L.casW, cy + 1, (Math.round(180 * cBase) << 24) | 0xFFFFFF);
                    if (!cBotFade) g.fill(L.casX, cy + L.rowH, L.casX + L.casW, cy + L.rowH + 1, (Math.round(170 * cBase) << 24) | 0x161A20);
                }

                int badgeSz = Math.round(36 * L.uiScale);
                int iconSz = Math.round(23 * L.uiScale);
                int bx = L.casX + Math.round(14 * L.uiScale);
                int by = cy + (L.rowH - badgeSz) / 2;
                int ctint = (Math.round(255 * cContentAlpha) << 24) | 0xFFFFFF;
                boolean orangeCas = isSelCas || cHover;
                SaoTextureHelper.blitSmoothTinted(g, orangeCas ? ROW_BADGE_ACTIVE : ROW_BADGE, bx, by, badgeSz, badgeSz, ctint);
                ResourceLocation cIcon = getRowIcon(activeTab, selectedSubRow, orangeCas);
                SaoTextureHelper.blitSmoothTinted(g, cIcon, bx + (badgeSz - iconSz) / 2, by + (badgeSz - iconSz) / 2, iconSz, iconSz, ctint);

                int ctAlpha = Math.max(24, Math.round(255 * cContentAlpha));
                int textY = cy + (L.rowH - 18) / 2;
                g.drawString(this.font, SaoFont.hdText(casRows[c]), bx + badgeSz + Math.round(14 * L.uiScale), textY,
                        (ctAlpha << 24) | (orangeCas ? 0x1A1F26 : 0x363B42), false);
            }
        }
    }

    private void renderConfirmationDialog(GuiGraphics g, Layout L, int pmx, int pmy) {
        int dlgW = Math.round(420 * L.uiScale);
        int dlgH = Math.round(256 * L.uiScale);
        int dlgX = Math.min(L.subX, L.fbW - dlgW - 20);
        int dlgY = Mth.clamp(L.centerY - dlgH / 2, 30, L.fbH - dlgH - 30);

        int hdrH = Math.round(66 * L.uiScale);
        int midH = Math.round(108 * L.uiScale);
        int ftrH = dlgH - hdrH - midH;
        int midY = dlgY + hdrH;
        int ftrY = midY + midH;

        // Soft drop shadow
        g.fill(dlgX + 4, dlgY + 4, dlgX + dlgW + 4, dlgY + dlgH + 4, 0x38000000);

        // 1. Top Header Band (bright frosted white-silver)
        g.fillGradient(dlgX, dlgY, dlgX + dlgW, midY, 0xEEF4F6F8, 0xE6E5E8EC);
        g.fill(dlgX, dlgY, dlgX + dlgW, dlgY + 1, 0xF0FFFFFF);

        // Crisp dark divider between header and middle frosted glass
        g.fill(dlgX, midY, dlgX + dlgW, midY + 1, 0xD820242A);

        // 2. Middle Translucent Frosted Grey Glass Band with top & bottom depth shading
        int shH = Math.max(8, Math.round(20 * L.uiScale));
        g.fillGradient(dlgX, midY + 1, dlgX + dlgW, midY + 1 + shH, 0xBA5A6068, 0x9E989EA6);
        g.fill(dlgX, midY + 1 + shH, dlgX + dlgW, ftrY - shH, 0x9E989EA6);
        g.fillGradient(dlgX, ftrY - shH, dlgX + dlgW, ftrY, 0x9E989EA6, 0xBA686E76);

        // Crisp divider between middle and footer
        g.fill(dlgX, ftrY, dlgX + dlgW, ftrY + 1, 0xB830353C);

        // 3. Bottom Footer Band (bright frosted white-silver)
        g.fillGradient(dlgX, ftrY + 1, dlgX + dlgW, dlgY + dlgH, 0xECF2F4F7, 0xE8E8ECEF);

        // Centered Title
        String title = (dialogMode == 3 || dialogMode == 2) ? "Confirmation" : "SAO Combat Controls";
        drawDialogCenteredLine(g, SaoFont.hdText(title), dlgX, dlgY, dlgW, hdrH, 1.15F * L.uiScale, 0xFF454B53);

        // Centered Body Text
        if (dialogMode == 3) {
            drawDialogCenteredLine(g, SaoFont.hdText("Do you want to quit the game?"), dlgX, midY + 1, dlgW, midH - 1, 1.05F * L.uiScale, 0xFF282D34);
        } else if (dialogMode == 2) {
            drawDialogCenteredLine(g, SaoFont.hdText("Do you want to log out?"), dlgX, midY + 1, dlgW, midH - 1, 1.05F * L.uiScale, 0xFF282D34);
        } else {
            int lineH = Math.round(28 * L.uiScale);
            int startY = midY + (midH - lineH * 3) / 2;
            drawDialogCenteredLine(g, SaoFont.hdText("M1: Combo | Shift+M1: Heavy"), dlgX, startY, dlgW, lineH, 0.92F * L.uiScale, 0xFF282D34);
            drawDialogCenteredLine(g, SaoFont.hdText("RMB: Block/Parry | R: Dodge"), dlgX, startY + lineH, dlgW, lineH, 0.92F * L.uiScale, 0xFF282D34);
            drawDialogCenteredLine(g, SaoFont.hdText("Z: Sacar/Guardar | X/C/V: Skills"), dlgX, startY + lineH * 2, dlgW, lineH, 0.92F * L.uiScale, 0xFF282D34);
        }

        // 4. Circular Confirm (O) & Cancel (X) buttons
        int baseBtnSz = Math.round(50 * L.uiScale);
        int okX = dlgX + Math.round(dlgW * 0.29F);
        int cancelX = dlgX + Math.round(dlgW * 0.71F);
        int btnY = ftrY + ftrH / 2;
        int bR = baseBtnSz / 2 + 4;
        boolean hovOk = distSq(pmx, pmy, okX, btnY) <= bR * bR;
        boolean hovCancel = distSq(pmx, pmy, cancelX, btnY) <= bR * bR;
        int okSz = hovOk ? baseBtnSz + 4 : baseBtnSz;
        int cancelSz = hovCancel ? baseBtnSz + 4 : baseBtnSz;
        SaoTextureHelper.blitSmooth(g, BTN_CONFIRM_O, okX - okSz / 2, btnY - okSz / 2, okSz, okSz);
        SaoTextureHelper.blitSmooth(g, BTN_CANCEL_X, cancelX - cancelSz / 2, btnY - cancelSz / 2, cancelSz, cancelSz);
    }

    private void drawDialogCenteredLine(GuiGraphics g, net.minecraft.network.chat.Component comp,
                                        int boxX, int boxY, int boxW, int boxH, float scale, int color) {
        int rawW = Math.max(1, this.font.width(comp));
        float maxW = Math.max(20.0F, boxW - 32.0F);
        if (rawW * scale > maxW) {
            scale = maxW / rawW;
        }
        float dx = Math.round(boxX + (boxW - rawW * scale) * 0.5F);
        // sao_hd (20px): cap height ~18px -> visual center at +2.0 * scale below baseline origin
        float dy = Math.round(boxY + boxH * 0.5F + 2.0F * scale);
        g.pose().pushPose();
        g.pose().translate(dx, dy, 0.0F);
        if (Math.abs(scale - 1.0F) > 0.002F) {
            g.pose().scale(scale, scale, 1.0F);
        }
        g.drawString(this.font, comp, 0, 0, color, false);
        g.pose().popPose();
    }

    private InlineItem getSelectedInlineItem() {
        java.util.List<InlineItem> items = buildInlineItems();
        if (selectedItemIdx >= 0 && selectedItemIdx < items.size()) {
            return items.get(selectedItemIdx);
        }
        return null;
    }

    private static java.util.List<ItemStack> getCreativeCatalog() {
        if (cachedCreativeCatalog == null) {
            java.util.List<ItemStack> saoFirst = new java.util.ArrayList<>();
            java.util.List<ItemStack> others = new java.util.ArrayList<>();
            for (Item item : net.minecraft.core.registries.BuiltInRegistries.ITEM.stream().toList()) {
                if (item == Items.AIR) continue;
                ItemStack st = new ItemStack(item);
                if (st.isEmpty()) continue;
                ResourceLocation key = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item);
                if (key == null) continue;
                String ns = key.getNamespace();
                if (AincradCombatMod.MOD_ID.equals(ns)
                        || com.aincrad.ui.SaoUiFabricMod.MOD_ID.equals(ns)) {
                    saoFirst.add(st);
                } else if ("minecraft".equals(ns)) {
                    others.add(st);
                }
                // All other third-party mod items are excluded from the SAO Inventory catalog!
            }
            java.util.List<ItemStack> all = new java.util.ArrayList<>(saoFirst.size() + others.size());
            all.addAll(saoFirst);
            all.addAll(others);
            cachedCreativeCatalog = all;
        }
        return cachedCreativeCatalog;
    }

    private java.util.List<InlineItem> cachedInlineItems = null;
    private String cachedInlineKey = "";

    private java.util.List<InlineItem> buildInlineItems() {
        if (this.minecraft == null || this.minecraft.player == null) return java.util.Collections.emptyList();
        Player player = this.minecraft.player;
        boolean creative = player.getAbilities().instabuild;

        // Fast cache key so we NEVER re-filter & re-sort 2500+ items 3x per frame!
        StringBuilder keySb = new StringBuilder(64);
        keySb.append(creative ? 'C' : 'S').append('|')
                .append(selectedSubRow).append('|')
                .append(browserCategory.ordinal()).append('|')
                .append(sortMode).append('|')
                .append(sortAscending ? '1' : '0').append('|')
                .append(searchQuery);
        if (!creative) {
            int invHash = ClientVaultCache.getVersion() * 997 + ClientVaultCache.getEntries().size() * 31;
            for (int s = 0; s < player.getInventory().items.size(); s++) {
                ItemStack st = player.getInventory().items.get(s);
                if (!st.isEmpty()) invHash = invHash * 31 + st.getItem().hashCode() + st.getCount();
            }
            keySb.append('|').append(invHash);
        }
        String cacheKey = keySb.toString();
        if (cachedInlineItems != null && cacheKey.equals(cachedInlineKey)) {
            return cachedInlineItems;
        }

        java.util.List<InlineItem> list = new java.util.ArrayList<>();

        // Creative Mode: show ALL registered items with unlimited quantity (count = -1 -> "âˆž")!
        if (player.getAbilities().instabuild) {
            for (ItemStack st : getCreativeCatalog()) {
                if (matchesInlineFilter(st)) {
                    SaoWeaponStyle ws = SaoWeaponStyle.styleOf(st);
                    String cTag = ws != null ? (ws.displayName + " \u00B7 \u221E") : "Criativo \u00B7 \u221E";
                    list.add(new InlineItem(-2, -1, st, -1, cTag));
                }
            }
            list.sort((a, b) -> {
                if (sortMode == 1) { // Sort by Class!
                    SaoWeaponStyle sa = SaoWeaponStyle.styleOf(a.stack);
                    SaoWeaponStyle sb = SaoWeaponStyle.styleOf(b.stack);
                    if (sa != null && sb == null) return -1;
                    if (sa == null && sb != null) return 1;
                    int cmp = (sa != null)
                            ? sa.displayName.compareToIgnoreCase(sb.displayName)
                            : SaoItemCategory.categorize(a.stack).label.compareToIgnoreCase(SaoItemCategory.categorize(b.stack).label);
                    if (cmp == 0) {
                        cmp = a.stack.getHoverName().getString().compareToIgnoreCase(b.stack.getHoverName().getString());
                    }
                    return sortAscending ? cmp : -cmp;
                }
                boolean aSao = AincradCombatMod.MOD_ID.equals(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(a.stack.getItem()).getNamespace());
                boolean bSao = AincradCombatMod.MOD_ID.equals(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(b.stack.getItem()).getNamespace());
                if (aSao != bSao) return aSao ? -1 : 1;
                int cmp = a.stack.getHoverName().getString().compareToIgnoreCase(b.stack.getHoverName().getString());
                return sortAscending ? cmp : -cmp;
            });
            cachedInlineKey = cacheKey;
            cachedInlineItems = list;
            return list;
        }

        // 1. Items from Infinite SAO Vault
        java.util.List<ClientVaultCache.Entry> vault = ClientVaultCache.getEntries();
        for (int vi = 0; vi < vault.size(); vi++) {
            ClientVaultCache.Entry ve = vault.get(vi);
            if (!ve.template().isEmpty() && ve.count() > 0 && matchesInlineFilter(ve.template())) {
                SaoWeaponStyle ws = SaoWeaponStyle.styleOf(ve.template());
                list.add(new InlineItem(vi, -1, ve.template(), ve.count(), ws != null ? ws.displayName : ""));
            }
        }
        // 2. Items from local player inventory (including quick-slots 0..3)
        for (int s = 0; s < player.getInventory().items.size(); s++) {
            ItemStack st = player.getInventory().items.get(s);
            if (!st.isEmpty() && matchesInlineFilter(st)) {
                SaoWeaponStyle ws = SaoWeaponStyle.styleOf(st);
                String tag = s < 4
                        ? "[" + (s + 1) + "] " + (ws != null ? ws.displayName : SaoItemCategory.getQuickSlotLabel(s))
                        : (ws != null ? ws.displayName : "");
                list.add(new InlineItem(-1, s, st, st.getCount(), tag));
            }
        }
        // Sort by Name (0), Class (1), or Count (2)
        list.sort((a, b) -> {
            int cmp;
            if (sortMode == 1) {
                SaoWeaponStyle sa = SaoWeaponStyle.styleOf(a.stack);
                SaoWeaponStyle sb = SaoWeaponStyle.styleOf(b.stack);
                if (sa != null && sb == null) return -1;
                if (sa == null && sb != null) return 1;
                cmp = (sa != null)
                        ? sa.displayName.compareToIgnoreCase(sb.displayName)
                        : SaoItemCategory.categorize(a.stack).label.compareToIgnoreCase(SaoItemCategory.categorize(b.stack).label);
                if (cmp == 0) {
                    cmp = a.stack.getHoverName().getString().compareToIgnoreCase(b.stack.getHoverName().getString());
                }
            } else if (sortMode == 2) {
                cmp = Integer.compare(b.count, a.count);
            } else {
                cmp = a.stack.getHoverName().getString().compareToIgnoreCase(b.stack.getHoverName().getString());
            }
            return sortAscending ? cmp : -cmp;
        });
        cachedInlineKey = cacheKey;
        cachedInlineItems = list;
        return list;
    }

    private boolean matchesInlineFilter(ItemStack st) {
        if (!searchQuery.isBlank()) {
            String q = searchQuery.toLowerCase(java.util.Locale.ROOT);
            String n = st.getHoverName().getString().toLowerCase(java.util.Locale.ROOT);
            String c = SaoItemCategory.categorize(st).label.toLowerCase(java.util.Locale.ROOT);
            SaoWeaponStyle ws = SaoWeaponStyle.styleOf(st);
            String cls = ws != null ? ws.displayName.toLowerCase(java.util.Locale.ROOT) : "";
            net.minecraft.resources.ResourceLocation rk = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(st.getItem());
            String idPath = rk != null ? rk.getPath().toLowerCase(java.util.Locale.ROOT) : "";
            if (!n.contains(q) && !c.contains(q) && !cls.contains(q) && !idPath.contains(q)) return false;
        }
        if (selectedSubRow == 0) { // Inventory tab: ALL items (Equipment + Items combined!)
            // No restriction
        } else if (selectedSubRow == 1) { // Items tab: NO armor, NO swords, NO bows, NO weapons at all!
            if (SaoItemCategory.isWeapon(st) || SaoItemCategory.isArmor(st)) return false;
        } else if (selectedSubRow == 2) { // Equipment tab: ONLY Weapons & Armor!
            if (!SaoItemCategory.isWeapon(st) && !SaoItemCategory.isArmor(st)) return false;
        } else if (selectedSubRow == 3) { // Pouch tab: only non-weapon Quick-Slots (Food, Potions, Utility)
            if (SaoItemCategory.isWeapon(st) || SaoItemCategory.isArmor(st)) return false;
            if (SaoItemCategory.getTargetQuickSlot(st) < 1) return false;
        }
        return browserCategory == SaoItemCategory.ALL || SaoItemCategory.categorize(st) == browserCategory;
    }

    private SaoItemCategory[] getVisibleBrowserCategories() {
        if (selectedSubRow == 0) {
            return SaoItemCategory.values();
        } else if (selectedSubRow == 1) {
            return new SaoItemCategory[]{ SaoItemCategory.ALL, SaoItemCategory.CONSUMABLES, SaoItemCategory.MATERIALS, SaoItemCategory.UTILITY };
        } else if (selectedSubRow == 2) {
            return new SaoItemCategory[]{ SaoItemCategory.ALL, SaoItemCategory.WEAPONS, SaoItemCategory.ARMOR };
        } else if (selectedSubRow == 3) {
            return new SaoItemCategory[]{ SaoItemCategory.ALL, SaoItemCategory.CONSUMABLES, SaoItemCategory.UTILITY };
        }
        return SaoItemCategory.values();
    }

    private static String getBrowserCatLabel(SaoItemCategory cat) {
        return switch (cat) {
            case ALL -> "All";
            case WEAPONS -> "Weapons";
            case ARMOR -> "Armor";
            case CONSUMABLES -> "Consum.";
            case MATERIALS -> "Materials";
            case UTILITY -> "Utility";
        };
    }

    /** 1:1 Right-Side Searchable, Filterable & Sortable SAO Item Browser (matching reference screenshot!). */
    private void renderProfileRightBrowser(GuiGraphics g, Layout L, int parentMidY, int pmx, int pmy) {
        float t = getOutQuart(itemPanelOpenedAtMs, 220.0F);
        int panelX = L.subX + L.subW + Math.round(24 * L.uiScale);
        int panelW = Math.round(360 * L.uiScale);
        int searchH = Math.round(34 * L.uiScale);
        int catH = Math.round(26 * L.uiScale);
        int sortH = Math.round(28 * L.uiScale);
        int itemRowH = Math.round(54 * L.uiScale);
        int itemGap = Math.max(2, Math.round(3 * L.uiScale));
        int visibleRows = 5;
        int totalH = searchH + catH + sortH + visibleRows * (itemRowH + itemGap) + Math.round(22 * L.uiScale);
        int panelY = Mth.clamp(L.centerY - totalH / 2, 24, L.fbH - totalH - 24);

        // Flush white pointer pointing left into the active amber row (Items / Equipment / Pouch)
        int ptrW = Math.round(15 * L.uiScale);
        int ptrH = Math.round(24 * L.uiScale);
        if (t > 0.20F) {
            SaoTextureHelper.blitSmooth(g, MENU_POINTER, panelX - ptrW + 1, parentMidY - ptrH / 2, ptrW, ptrH);
        }

        int a = Math.round(245 * t);
        // 1. Search bar with magnifying glass (lupa) icon, focus outline, blinking caret & clear button
        boolean searchHov = pmx >= panelX && pmx <= panelX + panelW && pmy >= panelY && pmy < panelY + searchH;
        g.fill(panelX, panelY, panelX + panelW, panelY + searchH, (a << 24) | (searchFocused ? 0xFFFFFF : (searchHov ? 0xFBFDFE : 0xF4F6F9)));
        int borderCol = (a << 24) | (searchFocused ? 0xF2A900 : (searchHov ? 0x64748B : 0xCBD5E1));
        g.fill(panelX, panelY, panelX + panelW, panelY + 1, borderCol);
        g.fill(panelX, panelY, panelX + 1, panelY + searchH, borderCol);
        g.fill(panelX + panelW - 1, panelY, panelX + panelW, panelY + searchH, borderCol);
        g.fill(panelX, panelY + searchH - (searchFocused ? 2 : 1), panelX + panelW, panelY + searchH,
                (a << 24) | (searchFocused ? 0xF2A900 : 0x94A3B8));

        int iconCx = panelX + Math.round(16 * L.uiScale);
        int iconCy = panelY + searchH / 2 - Math.max(1, Math.round(1.0F * L.uiScale));
        int iconR = Math.max(4, Math.round(5.0F * L.uiScale));
        int iconCol = (a << 24) | (searchFocused ? 0xF2A900 : 0x64748B);
        drawMagnifyingGlass(g, iconCx, iconCy, iconR, iconCol);

        int textStartX = panelX + Math.round(32 * L.uiScale);
        int clearW = !searchQuery.isEmpty() ? Math.round(26 * L.uiScale) : 0;
        boolean blinkOn = ((System.currentTimeMillis() / 480L) & 1L) == 0L;
        String caret = (searchFocused && blinkOn) ? "|" : "";
        String sDisp = searchQuery.isEmpty() ? (searchFocused ? caret : "Pesquisar itens...") : (searchQuery + caret);
        int textY = panelY + (searchH - this.font.lineHeight) / 2;
        SaoFont.drawFitted(g, this.font, SaoFont.hdText(sDisp), textStartX, textY,
                panelW - (textStartX - panelX) - clearW - Math.round(8 * L.uiScale),
                (a << 24) | (searchQuery.isEmpty() ? 0x7A828E : 0x1E242B), false);

        if (!searchQuery.isEmpty()) {
            int clearX = panelX + panelW - clearW;
            boolean clearHov = pmx >= clearX && pmx <= panelX + panelW && pmy >= panelY && pmy < panelY + searchH;
            SaoFont.drawCenteredFitted(g, this.font, SaoFont.hdText("X"), clearX, panelY, clearW, searchH, 2,
                    (a << 24) | (clearHov ? 0xEF4444 : 0x64748B), false);
        }

        // 2. Category Filter Pills row (tab-aware: Items hides Weapons/Armor; Equipment shows only Weapons/Armor!)
        int catY = panelY + searchH + 4;
        SaoItemCategory[] cats = getVisibleBrowserCategories();
        int catW = panelW / cats.length;
        for (int ci = 0; ci < cats.length; ci++) {
            int cx = panelX + ci * catW;
            boolean active = (cats[ci] == browserCategory);
            boolean hov = pmx >= cx && pmx < cx + catW - 2 && pmy >= catY && pmy < catY + catH;
            int bg = active ? 0xF2A900 : (hov ? 0xEEF2F7 : 0xDCE2EA);
            g.fill(cx, catY, cx + catW - 2, catY + catH, (a << 24) | bg);
            var cComp = SaoFont.smText(getBrowserCatLabel(cats[ci]));
            SaoFont.drawCenteredFitted(g, this.font, cComp, cx, catY, catW - 2, catH, 2, (a << 24) | 0x1A1F26, false);
        }

        // 3. Sort Bar: [ Sort: Name / Count ] + [ A-Z / Z-A ] + [ Store All ]
        int sortY = catY + catH + 4;
        int azW = Math.round(58 * L.uiScale);
        int storeW = Math.round(92 * L.uiScale);
        int sortW = panelW - azW - storeW - 6;

        g.fill(panelX, sortY, panelX + sortW, sortY + sortH, (Math.round(238 * t) << 24) | (sortMode == 1 ? 0xF2A900 : 0xDCE2EA));
        String sortText = switch (sortMode) {
            case 1 -> "Sort: Class";
            case 2 -> "Sort: Count";
            default -> "Sort: Name";
        };
        var sortLbl = SaoFont.smText(sortText);
        SaoFont.drawCenteredFitted(g, this.font, sortLbl, panelX, sortY, sortW, sortH, 6, (a << 24) | 0x1A1F26, false);

        int azX = panelX + sortW + 3;
        g.fill(azX, sortY, azX + azW, sortY + sortH, (Math.round(238 * t) << 24) | 0xDCE2EA);
        var azLbl = SaoFont.smText(sortAscending ? "A-Z" : "Z-A");
        SaoFont.drawCenteredFitted(g, this.font, azLbl, azX, sortY, azW, sortH, 4, (a << 24) | 0x1A1F26, false);

        int storeX = azX + azW + 3;
        boolean storeHov = pmx >= storeX && pmx <= storeX + storeW && pmy >= sortY && pmy < sortY + sortH;
        g.fill(storeX, sortY, storeX + storeW, sortY + sortH, (Math.round(238 * t) << 24) | (storeHov ? 0xF2A900 : 0xCFD7E2));
        var stLbl = SaoFont.smText("Store All");
        SaoFont.drawCenteredFitted(g, this.font, stLbl, storeX, sortY, storeW, sortH, 4, (a << 24) | 0x1A1F26, false);

        // 4. Scrollable SAO Item List
        int listY = sortY + sortH + 6;
        java.util.List<InlineItem> items = buildInlineItems();
        int maxScroll = Math.max(0, items.size() - visibleRows);
        itemScrollOffset = Mth.clamp(itemScrollOffset, 0, maxScroll);

        if (items.isEmpty()) {
            g.fill(panelX, listY, panelX + panelW, listY + itemRowH, (Math.round(230 * t) << 24) | 0xECEDF0);
            g.drawString(this.font, SaoFont.hdText("No items found"), panelX + Math.round(18 * L.uiScale), listY + Math.round(16 * L.uiScale), (a << 24) | 0x525964, false);
            return;
        }

        for (int i = 0; i < visibleRows; i++) {
            int idx = itemScrollOffset + i;
            if (idx >= items.size()) break;
            InlineItem it = items.get(idx);
            int ry = listY + i * (itemRowH + itemGap);
            boolean sel = (idx == selectedItemIdx);
            boolean hov = pmx >= panelX && pmx <= panelX + panelW && pmy >= ry && pmy < ry + itemRowH;

            if (sel) {
                g.fill(panelX, ry, panelX + panelW, ry + itemRowH, (Math.round(252 * t) << 24) | 0xF2A900);
            } else if (hov) {
                g.fillGradient(panelX, ry, panelX + panelW, ry + itemRowH, (a << 24) | 0xFFFFFF, (a << 24) | 0xE8ECEF);
            } else {
                g.fillGradient(panelX, ry, panelX + panelW, ry + itemRowH, (Math.round(240 * t) << 24) | 0xF4F6F9, (Math.round(230 * t) << 24) | 0xE2E6EC);
            }
            g.fill(panelX, ry + itemRowH, panelX + panelW, ry + itemRowH + 1, (Math.round(160 * t) << 24) | 0x1E232A);

            float itemScale = (32.0F * L.uiScale) / 16.0F;
            g.pose().pushPose();
            g.pose().translate(panelX + 12 * L.uiScale, ry + (itemRowH - 16 * itemScale) / 2.0F, 40.0F);
            g.pose().scale(itemScale, itemScale, 1.0F);
            g.renderItem(it.stack, 0, 0);
            g.pose().popPose();

            int tx = panelX + Math.round(56 * L.uiScale);
            String countTxt = it.count < 0 ? "\u221E" : ("x" + it.count);
            var cc = SaoFont.hdText(countTxt);
            int ccW = this.font.width(cc);
            int maxItemNameW = Math.max(60, (panelX + panelW - ccW - Math.round(22 * L.uiScale)) - tx);

            String name = it.stack.getHoverName().getString();
            var nameComp = SaoFont.hdText(name);
            SaoFont.drawFitted(g, this.font, nameComp, tx, ry + Math.round(13 * L.uiScale), maxItemNameW,
                    (a << 24) | (sel ? 0x1A1F26 : 0x1E293B), false);

            String sub = !it.tag.isEmpty() ? it.tag : SaoItemCategory.categorize(it.stack).label;
            var subComp = SaoFont.smText(sub);
            SaoFont.drawFitted(g, this.font, subComp, tx, ry + Math.round(35 * L.uiScale), maxItemNameW,
                    (a << 24) | (sel ? 0x2D333B : 0x334155), false);

            g.drawString(this.font, cc, panelX + panelW - ccW - Math.round(14 * L.uiScale), ry + Math.round(22 * L.uiScale),
                    (a << 24) | (sel ? 0x1A1F26 : 0x334155), false);
        }
    }

    /** 1:1 Left-Side Item Inspector & Action Card (replaces Character Card when an item is selected!). */
    private void renderLeftItemInspectorCard(GuiGraphics g, Layout L, InlineItem it, int pmx, int pmy) {
        int cardW = Math.round(308 * L.uiScale);
        int cardH = Math.round(476 * L.uiScale);
        int cardX = L.centerX - L.orbSize / 2 - Math.round(28 * L.uiScale) - cardW;
        int cardY = Mth.clamp(L.centerY - cardH / 2, 24, L.fbH - cardH - 24);

        g.fill(cardX + 4, cardY + 4, cardX + cardW + 4, cardY + cardH + 4, 0x36000000);
        g.fillGradient(cardX, cardY, cardX + cardW, cardY + cardH, 0xF5F7FAFC, 0xEBEAECEF);
        g.fill(cardX, cardY, cardX + cardW, cardY + 1, 0xFAFFFFFF);

        int ptrW = Math.round(16 * L.uiScale);
        int ptrH = Math.round(24 * L.uiScale);
        SaoTextureHelper.blitSmooth(g, MENU_POINTER_RIGHT, cardX + cardW - 1, L.centerY - ptrH / 2, ptrW, ptrH);

        // Title + underline (auto-fitted so long item names NEVER overflow cardW!)
        String title = it.stack.getHoverName().getString();
        var tComp = SaoFont.hdText(title);
        SaoFont.drawCenteredFitted(g, this.font, tComp, cardX, cardY + Math.round(10 * L.uiScale), cardW, Math.round(30 * L.uiScale), Math.round(14 * L.uiScale), 0xFF262B32, false);
        int divY = cardY + Math.round(44 * L.uiScale);
        g.fill(cardX + Math.round(20 * L.uiScale), divY, cardX + cardW - Math.round(20 * L.uiScale), divY + 2, 0xBB646D78);

        // Large zoomed-in Item Icon (like Cooked Chicken in reference screenshot!)
        float bigScale = (88.0F * L.uiScale) / 16.0F;
        g.pose().pushPose();
        g.pose().translate(cardX + (cardW - 16 * bigScale) / 2.0F, divY + 20 * L.uiScale, 60.0F);
        g.pose().scale(bigScale, bigScale, 1.0F);
        g.renderItem(it.stack, 0, 0);
        g.pose().popPose();

        // Info details
        int infoY = divY + Math.round(126 * L.uiScale);
        int padX = cardX + Math.round(22 * L.uiScale);
        int innerW = cardW - Math.round(44 * L.uiScale);
        g.fill(padX, infoY, padX + innerW, infoY + Math.round(92 * L.uiScale), 0x2264748B);
        String catName = SaoItemCategory.categorize(it.stack).label;
        int qSlot = SaoItemCategory.getTargetQuickSlot(it.stack);
        String slotInfo = SaoItemCategory.isArmor(it.stack) ? "Slot: Armadura"
                : (qSlot >= 0 ? "Quick-Slot: [" + (qSlot + 1) + "] " + SaoItemCategory.getQuickSlotLabel(qSlot) : "Armazém Infinito");

        g.drawString(this.font, SaoFont.hdText("Tipo: " + catName), padX + 12, infoY + Math.round(12 * L.uiScale), 0xFF2D333B, false);
        g.drawString(this.font, SaoFont.hdText(it.count < 0 ? "Quantidade: \u221E (Criativo)" : ("Quantidade: x" + it.count)), padX + 12, infoY + Math.round(38 * L.uiScale), 0xFF475569, false);
        SaoFont.drawFitted(g, this.font, SaoFont.hdText(slotInfo), padX + 12, infoY + Math.round(62 * L.uiScale), innerW - 24, 0xFF0284C7, false);

        // Action Buttons (matching reference screenshot bottom button stack!)
        int btnH = Math.round(34 * L.uiScale);
        int btnGap = Math.round(8 * L.uiScale);
        int b1Y = cardY + cardH - Math.round(142 * L.uiScale);
        int b2Y = b1Y + btnH + btnGap;
        int b3Y = b2Y + btnH + btnGap;

        boolean isEquipItem = SaoItemCategory.isWeapon(it.stack) || SaoItemCategory.isArmor(it.stack);
        boolean canOffhand = (selectedSubRow == 2 || selectedSubRow == 0)
                && SaoItemCategory.isWeapon(it.stack)
                && SaoWeaponStyle.canEquipOffhand(it.stack, this.minecraft.player);
        String primaryLabel = canOffhand ? "Equipar Mão Direita" : (isEquipItem ? "Equipar (Equipment)" : "Colocar no Pouch");
        drawInspectorBtn(g, padX, b1Y, innerW, btnH, primaryLabel, true, pmx, pmy);
        if (canOffhand) {
            drawInspectorBtn(g, padX, b2Y, innerW, btnH, "Equipar Mão Esquerda", false, pmx, pmy);
        }

        int halfW = (innerW - 8) / 2;
        drawInspectorBtn(g, padX, b3Y, halfW, btnH, it.count < 0 ? "Obter Stack" : "Retirar", false, pmx, pmy);
        drawInspectorBtn(g, padX + halfW + 8, b3Y, halfW, btnH, "Voltar 3D", false, pmx, pmy);
    }

    private static final String[] EQUIP_SLOT_LABELS = { "Weapon", "Off Hand", "Head", "Chest", "Legs", "Feet" };

    private static ItemStack getEquipSlotStack(Player player, int idx) {
        if (player == null) return ItemStack.EMPTY;
        return switch (idx) {
            case 0 -> player.getMainHandItem();
            case 1 -> player.getOffhandItem();
            case 2 -> player.getItemBySlot(EquipmentSlot.HEAD);
            case 3 -> player.getItemBySlot(EquipmentSlot.CHEST);
            case 4 -> player.getItemBySlot(EquipmentSlot.LEGS);
            case 5 -> player.getItemBySlot(EquipmentSlot.FEET);
            default -> ItemStack.EMPTY;
        };
    }

    private void renderProfileEquipmentSlotsPanel(GuiGraphics g, Layout L, int parentMidY, int pmx, int pmy) {
        if (this.minecraft == null || this.minecraft.player == null) return;
        float t = getOutQuart(itemPanelOpenedAtMs, 220.0F);
        int panelX = L.subX + L.subW + Math.round(24 * L.uiScale);
        int panelW = Math.round(350 * L.uiScale);
        int rowH = Math.round(44 * L.uiScale);
        int rowGap = Math.max(2, Math.round(3 * L.uiScale));
        int totalH = EQUIP_SLOT_LABELS.length * (rowH + rowGap);
        int panelY = Mth.clamp(L.centerY - totalH / 2, 24, L.fbH - totalH - 24);

        int ptrW = Math.round(15 * L.uiScale);
        int ptrH = Math.round(24 * L.uiScale);
        if (t > 0.20F) {
            SaoTextureHelper.blitSmooth(g, MENU_POINTER, panelX - ptrW + 1, parentMidY - ptrH / 2, ptrW, ptrH);
        }

        int a = Math.round(245 * t);
        int labelColW = Math.round(108 * L.uiScale);
        for (int i = 0; i < EQUIP_SLOT_LABELS.length; i++) {
            int ry = panelY + i * (rowH + rowGap);
            ItemStack st = getEquipSlotStack(this.minecraft.player, i);
            boolean sel = (i == selectedEquipSlot) && !st.isEmpty();
            boolean hov = pmx >= panelX && pmx <= panelX + panelW && pmy >= ry && pmy < ry + rowH;

            if (sel) {
                g.fill(panelX, ry, panelX + panelW, ry + rowH, (Math.round(252 * t) << 24) | 0xF2A900);
            } else if (hov) {
                g.fill(panelX, ry, panelX + panelW, ry + rowH, (Math.round(240 * t) << 24) | 0xF2A900);
            } else {
                g.fillGradient(panelX, ry, panelX + panelW, ry + rowH,
                        (Math.round(242 * t) << 24) | 0xF5F7FA,
                        (Math.round(234 * t) << 24) | 0xE2E6EC);
            }
            g.fill(panelX, ry + rowH, panelX + panelW, ry + rowH + 1, (Math.round(160 * t) << 24) | 0x1E232A);

            int textCol = (sel || hov) ? ((a << 24) | 0x1A1F26) : ((a << 24) | 0x2D333B);
            int textY = ry + (rowH - this.font.lineHeight) / 2;
            g.drawString(this.font, SaoFont.hdText(EQUIP_SLOT_LABELS[i]), panelX + Math.round(14 * L.uiScale), textY, textCol, false);

            int valX = panelX + labelColW;
            if (!st.isEmpty()) {
                float itemScale = (24.0F * L.uiScale) / 16.0F;
                g.pose().pushPose();
                g.pose().translate(valX, ry + (rowH - 16 * itemScale) / 2.0F, 40.0F);
                g.pose().scale(itemScale, itemScale, 1.0F);
                g.renderItem(st, 0, 0);
                g.pose().popPose();

                int nameX = valX + Math.round(32 * L.uiScale);
                int maxW = Math.max(40, (panelX + panelW - Math.round(12 * L.uiScale)) - nameX);
                SaoFont.drawFitted(g, this.font, SaoFont.hdText(st.getHoverName().getString()), nameX, textY, maxW,
                        (sel || hov) ? ((a << 24) | 0x1A1F26) : ((a << 24) | 0x1E293B), false);
            } else {
                int empCol = (sel || hov) ? ((a << 24) | 0x334155) : ((a << 24) | 0x94A3B8);
                g.drawString(this.font, SaoFont.hdText("Empty"), valX, textY, empCol, false);
            }
        }
    }

    private void renderLeftEquippedSlotCard(GuiGraphics g, Layout L, Player player, int pmx, int pmy) {
        ItemStack st = getEquipSlotStack(player, selectedEquipSlot);
        if (st.isEmpty()) {
            selectedEquipSlot = -1;
            renderCharacterProfileCard(g, L, player, pmx, pmy);
            return;
        }
        int cardW = Math.round(308 * L.uiScale);
        int cardH = Math.round(476 * L.uiScale);
        int cardX = L.centerX - L.orbSize / 2 - Math.round(28 * L.uiScale) - cardW;
        int cardY = Mth.clamp(L.centerY - cardH / 2, 24, L.fbH - cardH - 24);

        g.fill(cardX + 4, cardY + 4, cardX + cardW + 4, cardY + cardH + 4, 0x36000000);
        g.fillGradient(cardX, cardY, cardX + cardW, cardY + cardH, 0xF5F7FAFC, 0xEBEAECEF);
        g.fill(cardX, cardY, cardX + cardW, cardY + 1, 0xFAFFFFFF);

        int ptrW = Math.round(16 * L.uiScale);
        int ptrH = Math.round(24 * L.uiScale);
        SaoTextureHelper.blitSmooth(g, MENU_POINTER_RIGHT, cardX + cardW - 1, L.centerY - ptrH / 2, ptrW, ptrH);

        String title = st.getHoverName().getString();
        SaoFont.drawCenteredFitted(g, this.font, SaoFont.hdText(title), cardX, cardY + Math.round(10 * L.uiScale),
                cardW, Math.round(30 * L.uiScale), Math.round(14 * L.uiScale), 0xFF262B32, false);
        int divY = cardY + Math.round(44 * L.uiScale);
        g.fill(cardX + Math.round(20 * L.uiScale), divY, cardX + cardW - Math.round(20 * L.uiScale), divY + 2, 0xBB646D78);

        float bigScale = (88.0F * L.uiScale) / 16.0F;
        g.pose().pushPose();
        g.pose().translate(cardX + (cardW - 16 * bigScale) / 2.0F, divY + 20 * L.uiScale, 60.0F);
        g.pose().scale(bigScale, bigScale, 1.0F);
        g.renderItem(st, 0, 0);
        g.pose().popPose();

        int padX = cardX + Math.round(22 * L.uiScale);
        int innerW = cardW - Math.round(44 * L.uiScale);
        int infoY = divY + Math.round(126 * L.uiScale);

        // Durability bar + stats (1:1 Equipment Inspector style)
        if (st.isDamageableItem() && st.getMaxDamage() > 0) {
            int maxD = st.getMaxDamage();
            int curD = Math.max(0, maxD - st.getDamageValue());
            int pct = Math.round((curD * 100.0F) / maxD);
            g.drawString(this.font, SaoFont.hdText("Durability"), padX, infoY, 0xFF475569, false);
            g.drawString(this.font, SaoFont.hdText(curD + " / " + maxD + " (" + pct + "%)"), padX, infoY + Math.round(20 * L.uiScale), 0xFF2D333B, false);
            int barY = infoY + Math.round(40 * L.uiScale);
            int barH = Math.round(7 * L.uiScale);
            g.fill(padX, barY, padX + innerW, barY + barH, 0xFF3E444D);
            g.fill(padX, barY, padX + Math.round(innerW * ((float) curD / maxD)), barY + barH, 0xFF65A30D);
        } else {
            g.drawString(this.font, SaoFont.hdText("Slot: " + EQUIP_SLOT_LABELS[selectedEquipSlot]), padX, infoY, 0xFF475569, false);
        }

        SaoWeaponStyle ws = SaoWeaponStyle.styleOf(st);
        String typeStr = ws != null ? ws.displayName : SaoItemCategory.categorize(st).label;
        g.drawString(this.font, SaoFont.hdText(typeStr), padX, infoY + Math.round(62 * L.uiScale), 0xFFE59B28, false);
        g.drawString(this.font, SaoFont.hdText("Slot: " + EQUIP_SLOT_LABELS[selectedEquipSlot]), padX, infoY + Math.round(86 * L.uiScale), 0xFF475569, false);

        int btnH = Math.round(34 * L.uiScale);
        int btnY = cardY + cardH - btnH - Math.round(22 * L.uiScale);
        drawInspectorBtn(g, padX, btnY, innerW, btnH, "Unequip", true, pmx, pmy);
    }

    private void drawInspectorBtn(GuiGraphics g, int x, int y, int w, int h, String label, boolean primary, int pmx, int pmy) {
        boolean hov = pmx >= x && pmx <= x + w && pmy >= y && pmy < y + h;
        int bg = (primary || hov) ? 0xFFF2A900 : 0xFFDCE2EA;
        g.fill(x, y, x + w, y + h, bg);
        SaoFont.drawCenteredFitted(g, this.font, SaoFont.hdText(label), x, y, w, h, 6, 0xFF1A1F26, false);
    }

    private static void drawMagnifyingGlass(GuiGraphics g, int cx, int cy, int r, int color) {
        float outer2 = (r + 0.5F) * (r + 0.5F);
        float innerR = Math.max(2.0F, r - 1.7F);
        float inner2 = innerR * innerR;
        for (int dy = -r - 1; dy <= r + 1; dy++) {
            for (int dx = -r - 1; dx <= r + 1; dx++) {
                float d2 = dx * dx + dy * dy;
                if (d2 <= outer2 && d2 >= inner2) {
                    g.fill(cx + dx, cy + dy, cx + dx + 1, cy + dy + 1, color);
                }
            }
        }
        int start = Math.round(r * 0.68F);
        int len = Math.max(4, Math.round(r * 0.95F));
        for (int i = 0; i <= len; i++) {
            int hx = cx + start + i;
            int hy = cy + start + i;
            g.fill(hx, hy, hx + 2, hy + 2, color);
        }
    }

    private void renderProfileStatusPanel(GuiGraphics g, Layout L, int pmx, int pmy) {
        int panelX = L.subX + L.subW + Math.round(24 * L.uiScale);
        int panelW = Math.round(330 * L.uiScale);
        int panelH = Math.round(370 * L.uiScale);
        int panelY = L.centerY - panelH / 2;

        // Crisp translucent SAO white-silver panel
        g.fill(panelX - 1, panelY - 1, panelX + panelW + 1, panelY + panelH + 1, 0xCC9CA3AF);
        g.fill(panelX, panelY, panelX + panelW, panelY + panelH, 0xEEF1F5F9);
        g.fill(panelX, panelY, panelX + panelW, panelY + Math.round(44 * L.uiScale), 0xFFE59B28);

        int padX = Math.round(16 * L.uiScale);
        g.drawString(this.font, SaoFont.hdText("CHARACTER STATUS"), panelX + padX, panelY + Math.round(12 * L.uiScale), 0xFFFFFFFF, false);

        // Level / Col / Unspent Stat Points summary
        int infoY = panelY + Math.round(56 * L.uiScale);
        g.drawString(this.font, SaoFont.hdText("LV " + ClientStatsCache.level + "   ·   " + ClientStatsCache.col + " COL"),
                panelX + padX, infoY, 0xFF1E293B, false);
        int ptsColor = ClientStatsCache.statPoints > 0 ? 0xFFD97706 : 0xFF64748B;
        g.drawString(this.font, SaoFont.hdText("STAT POINTS: " + ClientStatsCache.statPoints),
                panelX + padX, infoY + Math.round(24 * L.uiScale), ptsColor, false);
        g.fill(panelX + padX, panelY + Math.round(104 * L.uiScale), panelX + panelW - padX, panelY + Math.round(105 * L.uiScale), 0x6694A3B8);

        String[] names = { "STR", "VIT", "AGI", "STAM" };
        String[] descs = { "+0.5 ATK", "+2 HP / +0.35 DEF (+2 HP/LV)", "+Movement Speed (+LV)", "+2.5 STAM (+1.5/LV)" };
        int[] vals = { ClientStatsCache.str, ClientStatsCache.vit, ClientStatsCache.agi, ClientStatsCache.stam };

        int rowStartY = panelY + Math.round(112 * L.uiScale);
        int rowH = Math.round(48 * L.uiScale);
        int plusW = Math.round(42 * L.uiScale);
        int plusH = Math.round(32 * L.uiScale);
        int plusX = panelX + panelW - plusW - padX;

        for (int i = 0; i < 4; i++) {
            int ry = rowStartY + i * rowH;
            g.fill(panelX + padX, ry + 2, panelX + panelW - padX, ry + rowH - 4, 0xFFE2E8F0);
            int maxStatW = Math.max(80, plusX - (panelX + padX + Math.round(10 * L.uiScale)) - 8);
            SaoFont.drawFitted(g, this.font, SaoFont.hdText(names[i] + "  " + vals[i]),
                    panelX + padX + Math.round(10 * L.uiScale), ry + Math.round(6 * L.uiScale), maxStatW, 0xFF0F172A, false);
            SaoFont.drawFitted(g, this.font, SaoFont.hdText(descs[i]),
                    panelX + padX + Math.round(10 * L.uiScale), ry + Math.round(28 * L.uiScale), maxStatW, 0xFF64748B, false);

            int btnY = ry + (rowH - plusH) / 2;
            boolean canSpend = ClientStatsCache.statPoints > 0;
            boolean hov = canSpend && pmx >= plusX && pmx <= plusX + plusW && pmy >= btnY && pmy <= btnY + plusH;
            int btnCol = !canSpend ? 0xFFCBD5E1 : (hov ? 0xFFF59E0B : 0xFFE59B28);
            g.fill(plusX, btnY, plusX + plusW, btnY + plusH, btnCol);
            SaoFont.drawCenteredFitted(g, this.font, SaoFont.hdText("+"), plusX, btnY, plusW, plusH, 2,
                    canSpend ? 0xFFFFFFFF : 0xFF94A3B8, false);
        }

        // Bottom EXP progress summary
        int expY = panelY + panelH - Math.round(36 * L.uiScale);
        g.drawString(this.font, SaoFont.hdText("EXP  " + ClientStatsCache.xp + " / " + ClientStatsCache.xpNeeded),
                panelX + padX, expY, 0xFF334155, false);
    }

    private ResourceLocation getRowIcon(int tab, int row, boolean amber) {
        if (tab == 4) { // Settings orb: Settings(tools), Help(?), Lobby/Logout/Quit(door)
            return switch (row) {
                case 0 -> amber ? ICON_TOOLS_AMBER : ICON_TOOLS_WHITE;
                case 1 -> amber ? ICON_HELP_AMBER : ICON_HELP_WHITE;
                default -> amber ? ICON_LOGOUT_AMBER : ICON_LOGOUT_WHITE;
            };
        }
        return amber ? TAB_ICONS_AMBER[tab] : TAB_ICONS_WHITE[tab];
    }

    private void renderMenuEditToolbar(GuiGraphics g, int physW, float s, int pmx, int pmy) {
        int btnH = Math.round(32 * s);
        int y = Math.round(14 * s);
        int toggleW = Math.round(160 * s);
        int toggleX = physW - toggleW - Math.round(18 * s);
        boolean hov = pmx >= toggleX && pmx <= toggleX + toggleW && pmy >= y && pmy <= y + btnH;
        g.fill(toggleX, y, toggleX + toggleW, y + btnH, menuEditMode ? 0xFFE59B28 : (hov ? 0xDD334155 : 0xBB0F172A));
        SaoFont.drawCenteredFitted(g, this.font, SaoFont.hdText(menuEditMode ? "Guardar Menu" : "Editar Menu"),
                toggleX, y, toggleW, btnH, 6, 0xFFFFFFFF, false);

        if (!menuEditMode) return;

        // Live Edit Strip for Menu Scale, Text Y, Text X, Font Scale, and Reset!
        String[] labels = { "Escala-", "Escala+", "Txt Y-", "Txt Y+", "Fonte-", "Fonte+", "Reset" };
        int bw = Math.round(88 * s);
        int gap = Math.round(6 * s);
        int startX = toggleX - (labels.length * (bw + gap)) - Math.round(8 * s);
        for (int i = 0; i < labels.length; i++) {
            int bx = startX + i * (bw + gap);
            boolean bh = pmx >= bx && pmx <= bx + bw && pmy >= y && pmy <= y + btnH;
            int col = (i == labels.length - 1) ? (bh ? 0xFFDC2626 : 0xFFB91C1C) : (bh ? 0xFF0284C7 : 0xCC1E293B);
            g.fill(bx, y, bx + bw, y + btnH, col);
            SaoFont.drawCenteredFitted(g, this.font, SaoFont.hdText(labels[i]), bx, y, bw, btnH, 3, 0xFFFFFFFF, false);
        }

        // Hint below bar
        String hint = "Arrasta o fundo para mover o Menu · Usa Txt Y-/+ e Fonte-/+ para ajustar as letras nas caixas";
        var hc = SaoFont.text(hint);
        g.drawString(this.font, hc, physW - this.font.width(hc) - Math.round(18 * s), y + btnH + Math.round(6 * s), 0xFF67E8F9, true);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (menuEditMode && draggingMenuGroup != null && button == 0 && this.minecraft != null) {
            double gs = this.minecraft.getWindow().getGuiScale();
            SaoUiLayoutConfig.Entry e = SaoUiLayoutConfig.get(draggingMenuGroup);
            e.offsetX = Math.round(menuDragOrigX + (float) (mouseX * gs - menuDragStartX));
            e.offsetY = Math.round(menuDragOrigY + (float) (mouseY * gs - menuDragStartY));
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (draggingMenuGroup != null) {
            draggingMenuGroup = null;
            SaoUiLayoutConfig.save();
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if ((button != 0 && button != 1) || this.minecraft == null) return super.mouseClicked(mouseX, mouseY, button);
        double gs = this.minecraft.getWindow().getGuiScale();
        int rawPmx = (int) Math.round(mouseX * gs);
        int rawPmy = (int) Math.round(mouseY * gs);
        int physW = this.minecraft.getWindow().getWidth();
        int physH = this.minecraft.getWindow().getHeight();
        float s = Math.max(0.65F, physH / 1080.0F);

        // Top-Right "[âš™ Editar Menu]" toolbar clicks
        if (button == 0) {
            int btnH = Math.round(32 * s);
            int ty = Math.round(14 * s);
            int toggleW = Math.round(160 * s);
            int toggleX = physW - toggleW - Math.round(18 * s);
            if (rawPmx >= toggleX && rawPmx <= toggleX + toggleW && rawPmy >= ty && rawPmy <= ty + btnH) {
                menuEditMode = !menuEditMode;
                SaoUiLayoutConfig.save();
                playSound(com.aincrad.ui.SaoUiSounds.SAO_MENU_CLICK, 1.1F);
                return true;
            }
            if (menuEditMode) {
                int bw = Math.round(88 * s);
                int gap = Math.round(6 * s);
                int startX = toggleX - (7 * (bw + gap)) - Math.round(8 * s);
                if (rawPmy >= ty && rawPmy <= ty + btnH) {
                    SaoUiLayoutConfig.Entry wCfg = SaoUiLayoutConfig.get(SaoUiLayoutConfig.ID_MENU_WHEEL);
                    SaoUiLayoutConfig.Entry tCfg = SaoUiLayoutConfig.get(SaoUiLayoutConfig.ID_MENU_TEXT);
                    for (int i = 0; i < 7; i++) {
                        int bx = startX + i * (bw + gap);
                        if (rawPmx >= bx && rawPmx <= bx + bw) {
                            switch (i) {
                                case 0 -> wCfg.scale = Mth.clamp(wCfg.scale - 0.05F, 0.55F, 1.60F);
                                case 1 -> wCfg.scale = Mth.clamp(wCfg.scale + 0.05F, 0.55F, 1.60F);
                                case 2 -> tCfg.textOffsetY -= 2.0F;
                                case 3 -> tCfg.textOffsetY += 2.0F;
                                case 4 -> tCfg.textScale = Mth.clamp(tCfg.textScale - 0.05F, 0.55F, 1.60F);
                                case 5 -> tCfg.textScale = Mth.clamp(tCfg.textScale + 0.05F, 0.55F, 1.60F);
                                case 6 -> {
                                    wCfg.offsetX = 0; wCfg.offsetY = 0; wCfg.scale = 1.0F;
                                    tCfg.textOffsetX = 0; tCfg.textOffsetY = 0; tCfg.textScale = 1.0F;
                                }
                            }
                            SaoUiLayoutConfig.save();
                            playSound(com.aincrad.ui.SaoUiSounds.SAO_MENU_CLICK, 1.08F);
                            return true;
                        }
                    }
                }
                // Dragging anywhere else in Edit Mode moves the whole ESC Menu live!
                draggingMenuGroup = SaoUiLayoutConfig.ID_MENU_WHEEL;
                SaoUiLayoutConfig.Entry wCfg = SaoUiLayoutConfig.get(draggingMenuGroup);
                menuDragStartX = rawPmx;
                menuDragStartY = rawPmy;
                menuDragOrigX = wCfg.offsetX;
                menuDragOrigY = wCfg.offsetY;
                return true;
            }
        }

        int pmx = (int) Math.round(mouseX * gs - smoothGazeX);
        int pmy = (int) Math.round(mouseY * gs - smoothGazeY);
        Layout L = computeLayout();
        int hitR = L.orbSize / 2 + 4;

        // 0B. Check Right SAO Status & Stat Allocation Panel clicks!
        if (isProfileStatusOpen() && dialogMode == 0) {
            int panelX = L.subX + L.subW + Math.round(24 * L.uiScale);
            int panelW = Math.round(330 * L.uiScale);
            int panelH = Math.round(370 * L.uiScale);
            int panelY = L.centerY - panelH / 2;
            int rowStartY = panelY + Math.round(112 * L.uiScale);
            int rowH = Math.round(48 * L.uiScale);
            int plusW = Math.round(42 * L.uiScale);
            int plusH = Math.round(32 * L.uiScale);
            int plusX = panelX + panelW - plusW - Math.round(16 * L.uiScale);

            if (ClientStatsCache.statPoints > 0) {
                for (int i = 0; i < 4; i++) {
                    int btnY = rowStartY + i * rowH + (rowH - plusH) / 2;
                    if (pmx >= plusX && pmx <= plusX + plusW && pmy >= btnY && pmy <= btnY + plusH) {
                        ClientStatsCache.sendAllocateStat(i);
                        playSound(com.aincrad.ui.SaoUiSounds.SAO_MENU_CLICK, 1.15F);
                        return true;
                    }
                }
            }
        }

        if (isProfileSkillsOpen() && dialogMode == 0) {
            int panelX = L.subX + L.subW + Math.round(24 * L.uiScale);
            int panelW = Math.round(356 * L.uiScale);
            int hdrH = Math.round(28 * L.uiScale);
            int profH = Math.round(38 * L.uiScale);
            int rowH = Math.round(38 * L.uiScale);
            int rowGap = Math.max(2, Math.round(2 * L.uiScale));
            int visible = 6;
            int totalH = hdrH + profH + Math.round(10 * L.uiScale) + hdrH + visible * (rowH + rowGap) + Math.round(16 * L.uiScale);
            int panelY = Mth.clamp(L.centerY - totalH / 2, 24, L.fbH - totalH - 24);
            int listStartY = panelY + hdrH + profH + Math.round(10 * L.uiScale) + hdrH + Math.round(4 * L.uiScale);

            List<SaoSkillEntry> skList = buildSaoSkillEntries();
            for (int r = 0; r < visible; r++) {
                int idx = skillScrollOffset + r;
                if (idx >= skList.size()) break;
                int ry = listStartY + r * (rowH + rowGap);
                if (pmx >= panelX && pmx <= panelX + panelW && pmy >= ry && pmy < ry + rowH) {
                    selectedSkillIdx = idx;
                    playSound(com.aincrad.ui.SaoUiSounds.SAO_MENU_CLICK, 1.15F);
                    return true;
                }
            }

            // Left Skill Detail Card "Set Key / Key" button click
            int cardW = Math.round(308 * L.uiScale);
            int cardH = Math.round(476 * L.uiScale);
            int cardX = L.centerX - L.orbSize / 2 - Math.round(28 * L.uiScale) - cardW;
            int cardY = Mth.clamp(L.centerY - cardH / 2, 24, L.fbH - cardH - 24);
            int btnH = Math.round(34 * L.uiScale);
            int btnW = cardW - Math.round(44 * L.uiScale);
            int btnX = cardX + Math.round(22 * L.uiScale);
            int btnY = cardY + cardH - btnH - Math.round(18 * L.uiScale);
            if (pmx >= btnX && pmx <= btnX + btnW && pmy >= btnY && pmy <= btnY + btnH) {
                playSound(com.aincrad.ui.SaoUiSounds.SAO_MENU_CLICK, 1.15F);
                SaoSkillEntry sk = skList.get(Mth.clamp(selectedSkillIdx, 0, skList.size() - 1));
                if (this.minecraft.player != null) {
                    this.minecraft.player.displayClientMessage(Component.literal(
                            "\u00A76[SAO Skill] \u00A7f" + sk.name + " \u00A77- Tecla: \u00A7e" + sk.keyLabel + " \u00A77(" + sk.stats + ")"), false);
                }
                return true;
            }
        }

        // 0-EQ. Equipment Slots Panel & Left Equipped Item Unequip Card clicks!
        if (isProfileEquipmentOpen() && dialogMode == 0 && this.minecraft.player != null) {
            int panelX = L.subX + L.subW + Math.round(24 * L.uiScale);
            int panelW = Math.round(350 * L.uiScale);
            int rowH = Math.round(44 * L.uiScale);
            int rowGap = Math.max(2, Math.round(3 * L.uiScale));
            int totalH = EQUIP_SLOT_LABELS.length * (rowH + rowGap);
            int panelY = Mth.clamp(L.centerY - totalH / 2, 24, L.fbH - totalH - 24);

            for (int i = 0; i < EQUIP_SLOT_LABELS.length; i++) {
                int ry = panelY + i * (rowH + rowGap);
                if (pmx >= panelX && pmx <= panelX + panelW && pmy >= ry && pmy < ry + rowH) {
                    ItemStack st = getEquipSlotStack(this.minecraft.player, i);
                    if (!st.isEmpty()) {
                        selectedEquipSlot = (selectedEquipSlot == i) ? -1 : i;
                        playSound(com.aincrad.ui.SaoUiSounds.SAO_MENU_CLICK, 1.12F);
                    } else {
                        selectedEquipSlot = -1;
                        selectedSubRow = 0;
                        browserCategory = (i <= 1) ? SaoItemCategory.WEAPONS : SaoItemCategory.ARMOR;
                        itemScrollOffset = 0;
                        selectedItemIdx = -1;
                        itemPanelOpenedAtMs = System.currentTimeMillis();
                        ClientVaultCache.sendAction(4, 0);
                        playSound(com.aincrad.ui.SaoUiSounds.SAO_PANEL_OPEN, 1.05F);
                    }
                    return true;
                }
            }

            if (selectedEquipSlot >= 0) {
                int cardW = Math.round(308 * L.uiScale);
                int cardH = Math.round(476 * L.uiScale);
                int cardX = L.centerX - L.orbSize / 2 - Math.round(28 * L.uiScale) - cardW;
                int cardY = Mth.clamp(L.centerY - cardH / 2, 24, L.fbH - cardH - 24);
                int padX = cardX + Math.round(22 * L.uiScale);
                int innerW = cardW - Math.round(44 * L.uiScale);
                int btnH = Math.round(34 * L.uiScale);
                int btnY = cardY + cardH - btnH - Math.round(22 * L.uiScale);
                if (pmx >= padX && pmx <= padX + innerW && pmy >= btnY && pmy <= btnY + btnH) {
                    unequipSelectedSlot(this.minecraft.player, selectedEquipSlot);
                    selectedEquipSlot = -1;
                    playSound(com.aincrad.ui.SaoUiSounds.SAO_MENU_CLICK, 1.05F);
                    return true;
                }
            }
        }

        // 0. Check Right Profile Item Browser & Left Item Inspector Card clicks!
        if (isProfileBrowserOpen() && dialogMode == 0) {
            int panelX = L.subX + L.subW + Math.round(24 * L.uiScale);
            int panelW = Math.round(360 * L.uiScale);
            int searchH = Math.round(34 * L.uiScale);
            int catH = Math.round(26 * L.uiScale);
            int sortH = Math.round(28 * L.uiScale);
            int itemRowH = Math.round(54 * L.uiScale);
            int itemGap = Math.max(2, Math.round(3 * L.uiScale));
            int visibleRows = 5;
            int totalH = searchH + catH + sortH + visibleRows * (itemRowH + itemGap) + Math.round(22 * L.uiScale);
            int panelY = Mth.clamp(L.centerY - totalH / 2, 24, L.fbH - totalH - 24);

            // 0a. Search bar click (including 'X' clear button)
            if (button == 0 && pmx >= panelX && pmx <= panelX + panelW && pmy >= panelY && pmy < panelY + searchH) {
                int clearW = !searchQuery.isEmpty() ? Math.round(26 * L.uiScale) : 0;
                if (clearW > 0 && pmx >= panelX + panelW - clearW) {
                    searchQuery = "";
                    itemScrollOffset = 0;
                    selectedItemIdx = -1;
                }
                searchFocused = true;
                playSound(com.aincrad.ui.SaoUiSounds.SAO_MENU_CLICK, 1.1F);
                return true;
            }
            searchFocused = false;

            // 0b. Category filter pills (tab-aware!)
            int catY = panelY + searchH + 4;
            SaoItemCategory[] cats = getVisibleBrowserCategories();
            int catW = panelW / cats.length;
            if (button == 0 && pmx >= panelX && pmx <= panelX + panelW && pmy >= catY && pmy < catY + catH) {
                int ci = Mth.clamp((pmx - panelX) / catW, 0, cats.length - 1);
                browserCategory = cats[ci];
                itemScrollOffset = 0;
                selectedItemIdx = -1;
                playSound(com.aincrad.ui.SaoUiSounds.SAO_MENU_CLICK, 1.05F);
                return true;
            }

            // 0c. Sort bar: [Sort: Name/Count] | [A-Z/Z-A] | [Store All]
            int sortY = catY + catH + 4;
            int azW = Math.round(58 * L.uiScale);
            int storeW = Math.round(92 * L.uiScale);
            int sortW = panelW - azW - storeW - 6;
            if (button == 0 && pmy >= sortY && pmy < sortY + sortH) {
                if (pmx >= panelX && pmx <= panelX + sortW) {
                    sortMode = (sortMode + 1) % 3;
                    selectedItemIdx = -1;
                    itemScrollOffset = 0;
                    playSound(com.aincrad.ui.SaoUiSounds.SAO_MENU_CLICK, 1.04F);
                    return true;
                }
                int azX = panelX + sortW + 3;
                if (pmx >= azX && pmx <= azX + azW) {
                    sortAscending = !sortAscending;
                    selectedItemIdx = -1;
                    playSound(com.aincrad.ui.SaoUiSounds.SAO_MENU_CLICK, 1.04F);
                    return true;
                }
                int storeX = azX + azW + 3;
                if (pmx >= storeX && pmx <= storeX + storeW) {
                    ClientVaultCache.sendAction(3, 0);
                    selectedItemIdx = -1;
                    playSound(com.aincrad.ui.SaoUiSounds.SAO_PANEL_OPEN, 1.1F);
                    return true;
                }
            }

            // 0d. Item rows (LMB = select to inspect on Left Card; RMB = quick equip offhand)
            int listY = sortY + sortH + 6;
            java.util.List<InlineItem> items = buildInlineItems();
            for (int i = 0; i < visibleRows; i++) {
                int idx = itemScrollOffset + i;
                if (idx >= items.size()) break;
                int ry = listY + i * (itemRowH + itemGap);
                if (pmx >= panelX && pmx <= panelX + panelW && pmy >= ry && pmy < ry + itemRowH) {
                    if (button == 1) {
                        InlineItem it = items.get(idx);
                        if ((selectedSubRow == 2 || selectedSubRow == 0)
                                && SaoItemCategory.isWeapon(it.stack)
                                && SaoWeaponStyle.canEquipOffhand(it.stack, this.minecraft.player)) {
                            if (it.vaultIdx == -2) {
                                grantCreativeItem(it.stack, 1);
                            } else {
                                ClientVaultCache.sendAction(it.vaultIdx >= 0 ? 1 : 6, it.vaultIdx >= 0 ? it.vaultIdx : it.invSlot);
                            }
                            playSound(com.aincrad.ui.SaoUiSounds.SAO_MENU_CLICK, 1.15F);
                        }
                    } else {
                        selectedItemIdx = (selectedItemIdx == idx) ? -1 : idx;
                        playSound(com.aincrad.ui.SaoUiSounds.SAO_MENU_CLICK, 1.05F);
                    }
                    return true;
                }
            }

            // 0e. Left Item Inspector Card action buttons (when an item is selected!)
            InlineItem inspected = getSelectedInlineItem();
            if (button == 0 && inspected != null) {
                int cardW = Math.round(308 * L.uiScale);
                int cardH = Math.round(476 * L.uiScale);
                int cardX = L.centerX - L.orbSize / 2 - Math.round(28 * L.uiScale) - cardW;
                int cardY = Mth.clamp(L.centerY - cardH / 2, 24, L.fbH - cardH - 24);
                int padX = cardX + Math.round(22 * L.uiScale);
                int innerW = cardW - Math.round(44 * L.uiScale);
                int btnH = Math.round(34 * L.uiScale);
                int btnGap = Math.round(8 * L.uiScale);
                int b1Y = cardY + cardH - Math.round(142 * L.uiScale);
                int b2Y = b1Y + btnH + btnGap;
                int b3Y = b2Y + btnH + btnGap;
                int halfW = (innerW - 8) / 2;

                if (pmx >= padX && pmx <= padX + innerW && pmy >= b1Y && pmy < b1Y + btnH) {
                    // Equipar (Typed Slot / Armor) or Put in Pouch
                    if (inspected.vaultIdx == -2) {
                        grantCreativeItem(inspected.stack, 0);
                    } else {
                        ClientVaultCache.sendAction(inspected.vaultIdx >= 0 ? 0 : 5, inspected.vaultIdx >= 0 ? inspected.vaultIdx : inspected.invSlot);
                    }
                    playSound(com.aincrad.ui.SaoUiSounds.SAO_PANEL_OPEN, 1.12F);
                    selectedItemIdx = -1;
                    return true;
                }
                boolean canOffhand = (selectedSubRow == 2 || selectedSubRow == 0)
                        && SaoItemCategory.isWeapon(inspected.stack)
                        && SaoWeaponStyle.canEquipOffhand(inspected.stack, this.minecraft.player);
                if (canOffhand && pmx >= padX && pmx <= padX + innerW && pmy >= b2Y && pmy < b2Y + btnH) {
                    // Equipar Mão Esquerda (Dual Wield)
                    if (inspected.vaultIdx == -2) {
                        grantCreativeItem(inspected.stack, 1);
                    } else {
                        ClientVaultCache.sendAction(inspected.vaultIdx >= 0 ? 1 : 6, inspected.vaultIdx >= 0 ? inspected.vaultIdx : inspected.invSlot);
                    }
                    playSound(com.aincrad.ui.SaoUiSounds.SAO_PANEL_OPEN, 1.08F);
                    selectedItemIdx = -1;
                    return true;
                }
                if (pmy >= b3Y && pmy < b3Y + btnH) {
                    if (pmx >= padX && pmx <= padX + halfW) {
                        if (inspected.vaultIdx == -2) {
                            grantCreativeItem(inspected.stack, 2);
                        } else if (inspected.vaultIdx >= 0) {
                            ClientVaultCache.sendAction(2, inspected.vaultIdx);
                        }
                        playSound(com.aincrad.ui.SaoUiSounds.SAO_MENU_CLICK, 1.05F);
                        selectedItemIdx = -1;
                        return true;
                    }
                    if (pmx >= padX + halfW + 8 && pmx <= padX + innerW) {
                        selectedItemIdx = -1; // Back to 3D Character Card!
                        playSound(com.aincrad.ui.SaoUiSounds.SAO_MENU_CLICK, 0.95F);
                        return true;
                    }
                }
            }
        }
        if (button != 0) return super.mouseClicked(mouseX, mouseY, button);

        // 1. Check 5 vertical carousel orbs
        for (int i = 0; i < 5; i++) {
            float rel = cyclicDelta(i, visualWheelOffset);
            int midX = L.centerX;
            int midY = L.centerY + Math.round(rel * L.stepY);
            if (distSq(pmx, pmy, midX, midY) <= hitR * hitR) {
                if (menuExpanded && i == activeTab) {
                    menuExpanded = false;
                    selectedSubRow = -1;
                    dialogMode = 0;
                    playSound(com.aincrad.ui.SaoUiSounds.SAO_MENU_CLOSE, 1.05F);
                } else {
                    activeTab = i;
                    menuExpanded = true;
                    selectedSubRow = -1;
                    selectedCasRow = -1;
                    dialogMode = 0;
                    subScrollCenter = SUB_ROWS[activeTab].length / 2;
                    visualSubScroll = subScrollCenter;
                    subOpenedAtMs = System.currentTimeMillis();
                    if (i == 1) ClientVaultCache.sendAction(4, 0); // Sync Infinite Vault for Profile!
                    playSound(com.aincrad.ui.SaoUiSounds.SAO_PANEL_OPEN, 1.0F);
                }
                return true;
            }
        }

        if (!menuExpanded) return super.mouseClicked(mouseX, mouseY, button);

        // 1B. If confirmation/help dialog is open, sub-menu rows are hidden â€” handle O / X buttons first!
        if (dialogMode != 0) {
            int dlgW = Math.round(420 * L.uiScale);
            int dlgH = Math.round(256 * L.uiScale);
            int dlgX = Math.min(L.subX, L.fbW - dlgW - 20);
            int dlgY = Mth.clamp(L.centerY - dlgH / 2, 30, L.fbH - dlgH - 30);
            int hdrH = Math.round(66 * L.uiScale);
            int midH = Math.round(108 * L.uiScale);
            int ftrH = dlgH - hdrH - midH;
            int ftrY = dlgY + hdrH + midH;
            int okX = dlgX + Math.round(dlgW * 0.29F);
            int cancelX = dlgX + Math.round(dlgW * 0.71F);
            int btnY = ftrY + ftrH / 2;
            int bR = Math.round(29 * L.uiScale);

            if (distSq(pmx, pmy, okX, btnY) <= bR * bR) {
                playSound(com.aincrad.ui.SaoUiSounds.SAO_MENU_CLICK, 1.15F);
                if (dialogMode == 3) quitGame();
                else if (dialogMode == 2) disconnectToTitle();
                else dialogMode = 0;
                return true;
            }
            if (distSq(pmx, pmy, cancelX, btnY) <= bR * bR) {
                playSound(com.aincrad.ui.SaoUiSounds.SAO_MENU_CLOSE, 1.0F);
                dialogMode = 0;
                return true;
            }
            return true;
        }

        String[] rows = SUB_ROWS[activeTab];
        int rowStride = L.rowH + L.rowGap;

        // 2. Check 1st sub-menu rows (cyclic wrap; clicking faded edge row scrolls it into center!)
        for (int r = 0; r < rows.length; r++) {
            float relRow = rows.length >= 4 ? cyclicDeltaN(r, visualSubScroll, rows.length) : (r - visualSubScroll);
            if (Math.abs(relRow) > 2.4F) continue;
            int ry = L.centerY + Math.round(relRow * rowStride) - L.rowH / 2;
            if (pmx >= L.subX && pmx <= L.subX + L.subW && pmy >= ry && pmy < ry + L.rowH) {
                if (rows.length >= 4) {
                    subScrollCenter = r;
                }
                if (activeTab == 1 && r >= 0 && r <= 3) {
                    // Profile -> Inventory / Items / Equipment / Pouch opens Right Searchable Browser inline!
                    if (selectedSubRow == r) {
                        selectedSubRow = -1;
                        selectedItemIdx = -1;
                        selectedEquipSlot = -1;
                        playSound(com.aincrad.ui.SaoUiSounds.SAO_MENU_CLICK, 0.95F);
                    } else {
                        selectedSubRow = r;
                        subScrollCenter = r;
                        selectedItemIdx = -1;
                        selectedEquipSlot = -1;
                        itemScrollOffset = 0;
                        browserCategory = SaoItemCategory.ALL;
                        searchQuery = "";
                        searchFocused = false;
                        dialogMode = 0;
                        browserCategory = SaoItemCategory.ALL;
                        selectedItemIdx = -1;
                        itemScrollOffset = 0;
                        itemPanelOpenedAtMs = System.currentTimeMillis();
                        ClientVaultCache.sendAction(4, 0);
                        playSound(com.aincrad.ui.SaoUiSounds.SAO_PANEL_OPEN, 1.05F);
                    }
                    return true;
                }
                if (CASCADE_ROWS[activeTab][r] != null) {
                    if (selectedSubRow == r) {
                        selectedSubRow = -1;
                        selectedCasRow = -1;
                        playSound(com.aincrad.ui.SaoUiSounds.SAO_MENU_CLICK, 0.95F);
                    } else {
                        selectedSubRow = r;
                        selectedCasRow = -1;
                        subScrollCenter = r;
                        casScrollCenter = CASCADE_ROWS[activeTab][r].length / 2;
                        visualCasScroll = casScrollCenter;
                        dialogMode = 0;
                        cascadeOpenedAtMs = System.currentTimeMillis();
                        playSound(com.aincrad.ui.SaoUiSounds.SAO_PANEL_OPEN, 1.05F);
                    }
                } else {
                    playSound(com.aincrad.ui.SaoUiSounds.SAO_MENU_CLICK, 1.0F);
                    handleSubRowClick(activeTab, r);
                }
                return true;
            }
        }

        // 3. Check 2nd cascading sub-menu rows
        if (selectedSubRow >= 0 && selectedSubRow < rows.length && CASCADE_ROWS[activeTab][selectedSubRow] != null && dialogMode == 0) {
            String[] casRows = CASCADE_ROWS[activeTab][selectedSubRow];
            float selRel = rows.length >= 4 ? cyclicDeltaN(selectedSubRow, visualSubScroll, rows.length) : (selectedSubRow - visualSubScroll);
            int parentMidY = L.centerY + Math.round(selRel * rowStride);
            for (int c = 0; c < casRows.length; c++) {
                float relC = casRows.length >= 4 ? cyclicDeltaN(c, visualCasScroll, casRows.length) : (c - visualCasScroll);
                if (Math.abs(relC) > 2.4F) continue;
                int cy = parentMidY + Math.round(relC * rowStride) - L.rowH / 2;
                if (pmx >= L.casX && pmx <= L.casX + L.casW && pmy >= cy && pmy < cy + L.rowH) {
                    if (casRows.length >= 4) {
                        casScrollCenter = c;
                    }
                    playSound(com.aincrad.ui.SaoUiSounds.SAO_MENU_CLICK, 1.08F);
                    handleCascadeClick(activeTab, selectedSubRow, c);
                    return true;
                }
            }
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void handleSubRowClick(int tab, int row) {
        Minecraft mc = this.minecraft;
        if (mc == null || mc.player == null) return;
        switch (tab) {
            case 0 -> { // Info: News, Trophies (Advancements), Statistics
                if (row == 0) dialogMode = 1;
                else if (row == 1) mc.setScreen(new AdvancementsScreen(mc.player.connection.getAdvancements()));
                else if (row == 2) mc.setScreen(new StatsScreen(this, mc.player.getStats()));
            }
            case 1 -> { // Profile: Skills & Status open inline panels; others open dialog
                if (row == 4 || row == 5) {
                    dialogMode = 0;
                    selectedSubRow = row;
                } else {
                    dialogMode = 1;
                }
            }
            case 3 -> { // Messages: Mailbox, Messages, System Log
                mc.player.displayClientMessage(Component.literal("âœ‰ [SAO] " + SUB_ROWS[tab][row] + ": sem mensagens novas."), false);
                mc.setScreen(null);
            }
            case 4 -> { // Settings: Help, Lobby, Logout, Quit Game
                if (row == 1) dialogMode = 1;
                else if (row == 2 && mc.hasSingleplayerServer() && !mc.getSingleplayerServer().isPublished()) {
                    mc.setScreen(new ShareToLanScreen(this));
                } else if (row == 3) dialogMode = 2;
                else if (row == 4) dialogMode = 3;
            }
        }
    }

    private void unequipSelectedSlot(Player player, int slotIdx) {
        if (player == null || this.minecraft == null || this.minecraft.gameMode == null) return;
        ItemStack current = getEquipSlotStack(player, slotIdx).copy();
        if (current.isEmpty()) return;

        int containerSlot = switch (slotIdx) {
            case 0 -> 36 + player.getInventory().selected;
            case 1 -> 45;
            case 2 -> 5;
            case 3 -> 6;
            case 4 -> 7;
            case 5 -> 8;
            default -> -1;
        };
        if (containerSlot < 0) return;

        int freeInv = -1;
        for (int s = 9; s < 36; s++) {
            if (player.getInventory().getItem(s).isEmpty()) { freeInv = s; break; }
        }
        if (freeInv < 0) {
            for (int s = 1; s < 9; s++) {
                if (player.getInventory().getItem(s).isEmpty()) { freeInv = s; break; }
            }
        }

        switch (slotIdx) {
            case 0 -> player.getInventory().setItem(player.getInventory().selected, ItemStack.EMPTY);
            case 1 -> player.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            case 2 -> player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            case 3 -> player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
            case 4 -> player.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
            case 5 -> player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
        }
        this.minecraft.gameMode.handleCreativeModeItemAdd(ItemStack.EMPTY, containerSlot);

        if (freeInv >= 0) {
            player.getInventory().setItem(freeInv, current);
            int destSlot = freeInv < 9 ? (36 + freeInv) : freeInv;
            this.minecraft.gameMode.handleCreativeModeItemAdd(current, destSlot);
        }
    }

    private void handleCascadeClick(int tab, int parentRow, int casRow) {
        Minecraft mc = this.minecraft;
        if (mc == null || mc.player == null) return;
        if (tab == 1) { // Profile -> Equipment / Items / Pouch -> Opens 3rd Inline Item List!
            if (selectedCasRow == casRow) {
                selectedCasRow = -1;
            } else {
                selectedCasRow = casRow;
                itemScrollOffset = 0;
                itemPanelOpenedAtMs = System.currentTimeMillis();
                ClientVaultCache.sendAction(4, 0);
            }
            return;
        }
        if (tab == 2) { // Social: Friends / Party / Guild
            if (parentRow == 1 && casRow == 2) {
                mc.player.displayClientMessage(Component.literal("[Duel] Usa /duel <jogador> para iniciar um duelo SAO!"), false);
            } else {
                mc.player.displayClientMessage(Component.literal("* [SAO] " + CASCADE_ROWS[tab][parentRow][casRow] + " selecionado."), false);
            }
            mc.setScreen(null);
        } else if (tab == 4 && parentRow == 0) { // Settings cascade
            if (casRow == 0) {
                mc.setScreen(new SaoUiEditScreen());
            } else if (casRow == 1 || casRow == 2) {
                mc.setScreen(new OptionsScreen(this, mc.options));
            } else {
                selectedSubRow = -1;
                dialogMode = 1;
            }
        }
    }

    private void quitGame() {
        Minecraft mc = this.minecraft;
        if (mc == null) return;
        if (mc.level != null) mc.level.disconnect();
        if (mc.isLocalServer()) {
            mc.disconnect(new GenericMessageScreen(Component.translatable("menu.savingLevel")));
        } else {
            mc.disconnect();
        }
        mc.stop();
    }

    private void disconnectToTitle() {
        Minecraft mc = this.minecraft;
        if (mc == null) return;
        boolean local = mc.isLocalServer();
        if (mc.level != null) mc.level.disconnect();
        if (local) {
            mc.disconnect(new GenericMessageScreen(Component.translatable("menu.savingLevel")));
            mc.setScreen(new SaoTitleScreen());
        } else {
            mc.disconnect();
            mc.setScreen(new JoinMultiplayerScreen(new SaoTitleScreen()));
        }
    }

    /**
     * Grants or equips an item directly from the Creative unlimited SAO catalog
     * using Minecraft's native creative slot sync (works in singleplayer & multiplayer).
     * mode: 0 = Equip / Put in Pouch, 1 = Equip Offhand (Dual), 2 = Take Full Stack
     */
    private void grantCreativeItem(ItemStack template, int mode) {
        Minecraft mc = this.minecraft;
        if (mc == null || mc.player == null || mc.gameMode == null || !mc.player.getAbilities().instabuild) return;
        Player player = mc.player;
        ItemStack copy = template.copy();
        if (mode == 2) {
            copy.setCount(Math.max(1, copy.getMaxStackSize()));
        } else {
            copy.setCount(1);
        }

        if (mode == 1) {
            if (!SaoWeaponStyle.canEquipOffhand(copy, player)) {
                return;
            }
            // Offhand (container slot 45) â€” only allowed for dual-wield weapons when right hand has a compatible weapon!
            player.setItemSlot(EquipmentSlot.OFFHAND, copy);
            mc.gameMode.handleCreativeModeItemAdd(copy, 45);
            return;
        }

        if (mode == 0 && SaoItemCategory.isArmor(copy)) {
            EquipmentSlot slot = this.minecraft.player.getEquipmentSlotForItem(copy);
            int containerSlot = switch (slot) {
                case HEAD -> 5;
                case CHEST -> 6;
                case LEGS -> 7;
                case FEET -> 8;
                default -> -1;
            };
            if (containerSlot >= 5) {
                player.setItemSlot(slot, copy);
                mc.gameMode.handleCreativeModeItemAdd(copy, containerSlot);
                return;
            }
        }

        if (mode == 0 && SaoItemCategory.isWeapon(copy)) {
            // Primary weapon slot (hotbar 0 -> container slot 36) + auto-unequip incompatible offhand!
            player.getInventory().setItem(0, copy);
            player.getInventory().selected = 0;
            mc.gameMode.handleCreativeModeItemAdd(copy, 36);
            ItemStack off = player.getOffhandItem();
            SaoWeaponStyle mainStyle = SaoWeaponStyle.styleOf(copy);
            SaoWeaponStyle offStyle = SaoWeaponStyle.styleOf(off);
            if (com.aincrad.ui.item.SaoClassWeapons.isAutoPairedDual(copy.getItem())) {
                ItemStack pair = new ItemStack(copy.getItem());
                net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
                tag.putBoolean(com.aincrad.ui.item.SaoClassWeapons.TAG_AUTO_OFFHAND, true);
                if (com.aincrad.ui.item.SaoClassWeapons.isAltSkill(copy)) {
                    tag.putBoolean(com.aincrad.ui.item.SaoClassWeapons.TAG_ALT_SKILL, true);
                }
                pair.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
                player.setItemSlot(EquipmentSlot.OFFHAND, pair);
                mc.gameMode.handleCreativeModeItemAdd(pair, 45);
            } else if (!off.isEmpty() && (SaoWeaponStyle.isTwoHanded(mainStyle) || !SaoWeaponStyle.areHandsCompatible(mainStyle, offStyle) || com.aincrad.ui.item.SaoClassWeapons.isAutoOffhandCopy(off))) {
                player.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
                mc.gameMode.handleCreativeModeItemAdd(ItemStack.EMPTY, 45);
            }
            return;
        }

        // Put into target quick-slot (mode 0) or first empty slot (mode 2 / fallback)
        int invSlot = -1;
        if (mode == 0) {
            int qSlot = SaoItemCategory.getTargetQuickSlot(copy);
            if (qSlot >= 1 && qSlot <= 3) {
                invSlot = qSlot;
            }
        }
        if (invSlot < 0) {
            // Prefer empty hotbar slots 1..8 first, then main inventory 9..35, then slot 0
            for (int s = 1; s < 9; s++) {
                if (player.getInventory().getItem(s).isEmpty()) { invSlot = s; break; }
            }
            if (invSlot < 0) {
                for (int s = 9; s < 36; s++) {
                    if (player.getInventory().getItem(s).isEmpty()) { invSlot = s; break; }
                }
            }
            if (invSlot < 0) invSlot = player.getInventory().selected;
        }

        if (mode == 0 && !SaoItemCategory.isWeapon(copy) && !SaoItemCategory.isArmor(copy)) {
            copy.setCount(Math.min(copy.getMaxStackSize(), 16));
        }
        player.getInventory().setItem(invSlot, copy);
        int containerSlot = invSlot < 9 ? (36 + invSlot) : invSlot;
        mc.gameMode.handleCreativeModeItemAdd(copy, containerSlot);
    }

    private record SaoSkillEntry(String name, String category, String stats, String blows,
                                 String description, String keyLabel, int accentColor,
                                 ResourceLocation skillIcon, ItemStack iconStack, boolean equipped) {}

    private static ResourceLocation skTex(String file) {
        return ResourceLocation.fromNamespaceAndPath(com.aincrad.ui.SaoUiFabricMod.MOD_ID, "textures/gui/skills/" + file);
    }

    private List<SaoSkillEntry> buildSaoSkillEntries() {
        int lv = Math.max(1, ClientStatsCache.level);
        float lvBonus = 1.0F + (lv - 1) * 0.02F;
        String k1 = com.aincrad.ui.SaoUiFabricClient.SKILL_1_KEY.getTranslatedKeyMessage().getString().toUpperCase(java.util.Locale.ROOT);
        String k2 = com.aincrad.ui.SaoUiFabricClient.SKILL_2_KEY.getTranslatedKeyMessage().getString().toUpperCase(java.util.Locale.ROOT);
        String kDash = com.aincrad.ui.SaoUiFabricClient.DASH_KEY.getTranslatedKeyMessage().getString().toUpperCase(java.util.Locale.ROOT);

        net.minecraft.world.item.Item held = (this.minecraft != null && this.minecraft.player != null)
                ? this.minecraft.player.getMainHandItem().getItem()
                : net.minecraft.world.item.Items.AIR;
        net.minecraft.world.item.Item offHeld = (this.minecraft != null && this.minecraft.player != null)
                ? this.minecraft.player.getOffhandItem().getItem()
                : net.minecraft.world.item.Items.AIR;
        boolean dualSwords = this.minecraft != null && this.minecraft.player != null
                && com.aincrad.ui.item.SaoClassWeapons.isDualWieldingSwords(this.minecraft.player);

        List<SaoSkillEntry> all = new ArrayList<>();
        // Helper inline via direct list building, then sort equipped first
        all.add(new SaoSkillEntry("Sweeping Edge", "One-Handed Sword · Skill 1",
                String.format(java.util.Locale.ROOT, "Dmg x%.2f · Stam 4.0 · CD 6s", 2.1F * lvBonus), "1 blow · Knockdown",
                "Heavy forward lunge slash with Elucidator/Dark Repulser that breaks guard and knocks enemies back.",
                k1, 0xFF38BDF8, skTex("skill_sweeping_edge.png"), new ItemStack(com.aincrad.ui.item.SaoClassWeapons.SAO_ONE_HANDED_SWORD),
                !dualSwords && com.aincrad.ui.item.SaoClassWeapons.isOneHandedSword(held)));

        all.add(new SaoSkillEntry("Starburst Stream", "Dual Blades · Skill 1",
                String.format(java.util.Locale.ROOT, "Dmg x%.2f · Stam 4.0 · CD 7s", 2.6F * lvBonus), "16-hit Stream",
                "Signature Dual Blades Sword Skill: rapid alternating strikes with Elucidator & Dark Repulser.",
                k1, 0xFF38BDF8, skTex("skill_starburst_stream.png"), new ItemStack(com.aincrad.ui.item.SaoClassWeapons.SAO_ONE_HANDED_SWORD),
                dualSwords));
        all.add(new SaoSkillEntry("Dancing Edge", "Dual Blades · Skill 2",
                String.format(java.util.Locale.ROOT, "Dmg x%.2f · Stam 4.5 · CD 8s", 2.3F * lvBonus), "4 blows · Knockdown",
                "Spinning twin-blade flurry that overwhelms surrounding enemies.",
                k2, 0xFF38BDF8, skTex("skill_dancing_edge.png"), new ItemStack(com.aincrad.ui.item.SaoClassWeapons.SAO_DARK_REPULSER),
                dualSwords));

        all.add(new SaoSkillEntry("Linear", "Rapier · Skill 1",
                String.format(java.util.Locale.ROOT, "Dmg x%.2f · Stam 4.0 · CD 6s", 1.85F * lvBonus), "1 blow · Pierce",
                "High-velocity lunging thrust with Lambent Light that pierces armor.",
                k1, 0xFF38BDF8, skTex("skill_linear.png"), new ItemStack(com.aincrad.ui.item.SaoClassWeapons.SAO_RAPIER),
                held == com.aincrad.ui.item.SaoClassWeapons.SAO_RAPIER));
        all.add(new SaoSkillEntry("Star Splash", "Rapier · Skill 2",
                String.format(java.util.Locale.ROOT, "Dmg x%.2f · Stam 4.5 · CD 8s", 2.6F * lvBonus), "5 blows · Knockdown",
                "Five consecutive precision rapier thrusts culminating in a knockdown finisher.",
                k2, 0xFF38BDF8, skTex("skill_star_splash.png"), new ItemStack(com.aincrad.ui.item.SaoClassWeapons.SAO_RAPIER),
                held == com.aincrad.ui.item.SaoClassWeapons.SAO_RAPIER));

        all.add(new SaoSkillEntry("Sakura Dance", "Katana · Skill 1",
                String.format(java.util.Locale.ROOT, "Dmg x%.2f · Stam 4.0 · CD 7s", 2.5F * lvBonus), "3 blows · Knockdown",
                "Three sweeping katana arcs that shred through armor and knock enemies down.",
                k1, 0xFFF59E0B, skTex("skill_sakura_dance.png"), new ItemStack(com.aincrad.ui.item.SaoClassWeapons.SAO_KATANA),
                held == com.aincrad.ui.item.SaoClassWeapons.SAO_KATANA));

        all.add(new SaoSkillEntry("Heavy Crush", "Greatsword · Skill 1",
                String.format(java.util.Locale.ROOT, "Dmg x%.2f · Stam 4.0 · CD 7s", 2.7F * lvBonus), "3 blows · Knockdown",
                "Crushing overhead greatsword slam that shatters ground and staggers targets.",
                k1, 0xFFEF4444, skTex("skill_sweeping_edge.png"), new ItemStack(com.aincrad.ui.item.SaoClassWeapons.SAO_GREATSWORD),
                held == com.aincrad.ui.item.SaoClassWeapons.SAO_GREATSWORD));
        all.add(new SaoSkillEntry("Steel Whirlwind", "Greatsword / Greataxe · Skill 2",
                String.format(java.util.Locale.ROOT, "Dmg x%.2f · Stam 4.5 · CD 8s", 2.6F * lvBonus), "3 blows · Instant Max",
                "Instant full-power two-handed spin cleave that sends surrounding foes flying.",
                k2, 0xFFEF4444, skTex("skill_steel_whirlwind.png"), new ItemStack(com.aincrad.ui.item.SaoClassWeapons.SAO_GREATSWORD),
                held == com.aincrad.ui.item.SaoClassWeapons.SAO_GREATSWORD || held == com.aincrad.ui.item.SaoClassWeapons.SAO_GREATAXE));

        all.add(new SaoSkillEntry("Guillotine Axe", "Greataxe · Skill 1",
                String.format(java.util.Locale.ROOT, "Dmg x%.2f · Stam 4.0 · CD 7s", 2.4F * lvBonus), "2 blows · Knockdown",
                "Overhead heavy slam that breaks shields and deals massive impact.",
                k1, 0xFFEF4444, skTex("skill_guillotine.png"), new ItemStack(com.aincrad.ui.item.SaoClassWeapons.SAO_GREATAXE),
                held == com.aincrad.ui.item.SaoClassWeapons.SAO_GREATAXE));

        all.add(new SaoSkillEntry("Rising Eagle", "Spear · Skill 1",
                String.format(java.util.Locale.ROOT, "Dmg x%.2f · Stam 4.0 · CD 7s", 2.3F * lvBonus), "2 blows · Aerial",
                "Launches upward with a spinning spear strike followed by a plunging slam.",
                k1, 0xFF38BDF8, skTex("skill_rising_eagle.png"), new ItemStack(com.aincrad.ui.item.SaoClassWeapons.SAO_SPEAR),
                held == com.aincrad.ui.item.SaoClassWeapons.SAO_SPEAR));
        all.add(new SaoSkillEntry("Heartpiercer", "Spear · Skill 2",
                String.format(java.util.Locale.ROOT, "Dmg x%.2f · Stam 4.5 · CD 8s", 2.5F * lvBonus), "3 blows · Pierce",
                "Three rapid piercing spear thrusts with extended reach.",
                k2, 0xFF38BDF8, skTex("skill_heartpiercer.png"), new ItemStack(com.aincrad.ui.item.SaoClassWeapons.SAO_SPEAR),
                held == com.aincrad.ui.item.SaoClassWeapons.SAO_SPEAR));

        all.add(new SaoSkillEntry("Crimson Moon", "Scythe · Skill 1",
                String.format(java.util.Locale.ROOT, "Dmg x%.2f · Stam 4.0 · CD 7s", 2.4F * lvBonus), "2 blows · Wide Arc",
                "Sweeping crimson crescent slashes that carve wide arcs across multiple foes.",
                k1, 0xFFEF4444, skTex("skill_crimson_moon.png"), new ItemStack(com.aincrad.ui.item.SaoClassWeapons.SAO_SCYTHE),
                held == com.aincrad.ui.item.SaoClassWeapons.SAO_SCYTHE));
        all.add(new SaoSkillEntry("Eternal Night", "Scythe · Skill 2",
                String.format(java.util.Locale.ROOT, "Dmg x%.2f · Stam 4.5 · CD 8s", 2.6F * lvBonus), "2 blows · Execution",
                "Hooks the target with Fatal Scythe before delivering a lethal beheading strike.",
                k2, 0xFFEF4444, skTex("skill_eternal_night.png"), new ItemStack(com.aincrad.ui.item.SaoClassWeapons.SAO_SCYTHE),
                held == com.aincrad.ui.item.SaoClassWeapons.SAO_SCYTHE));

        all.add(new SaoSkillEntry("Eviscerate", "Dagger · Skill 1",
                String.format(java.util.Locale.ROOT, "Dmg x%.2f · Stam 4.0 · CD 6s", 2.1F * lvBonus), "1 blow · Backstab",
                "Lightning-fast vital dagger strike that pierces light armor.",
                k1, 0xFF22C55E, skTex("skill_eviscerate.png"), new ItemStack(com.aincrad.ui.item.SaoClassWeapons.SAO_ONE_HANDED_DAGGER),
                held == com.aincrad.ui.item.SaoClassWeapons.SAO_ONE_HANDED_DAGGER));
        all.add(new SaoSkillEntry("Blade Rush", "Dual Daggers · Skill 1",
                String.format(java.util.Locale.ROOT, "Dmg x%.2f · Stam 4.0 · CD 6s", 2.2F * lvBonus), "2 blows · Rush",
                "High-speed dashing twin-dagger combo that closes distance instantly.",
                k1, 0xFF22C55E, skTex("skill_blade_rush.png"), new ItemStack(com.aincrad.ui.item.SaoClassWeapons.SAO_ONE_HANDED_DAGGER),
                held == com.aincrad.ui.item.SaoClassWeapons.SAO_ONE_HANDED_DAGGER && offHeld == com.aincrad.ui.item.SaoClassWeapons.SAO_ONE_HANDED_DAGGER));
        all.add(new SaoSkillEntry("Shadow Execution", "Dual Daggers · Skill 2",
                String.format(java.util.Locale.ROOT, "Dmg x%.2f · Stam 4.5 · CD 8s", 2.6F * lvBonus), "2 blows · Knockdown",
                "Lethal twin-dagger finisher with heavy stagger and knockdown.",
                k2, 0xFF22C55E, skTex("skill_eviscerate.png"), new ItemStack(com.aincrad.ui.item.SaoClassWeapons.SAO_ONE_HANDED_DAGGER),
                held == com.aincrad.ui.item.SaoClassWeapons.SAO_ONE_HANDED_DAGGER && offHeld == com.aincrad.ui.item.SaoClassWeapons.SAO_ONE_HANDED_DAGGER));

        all.add(new SaoSkillEntry("Shadow Step", "Evasion · Dodge",
                "Stam 2.5 · 0.30s i-frames", "Perfect Dodge +Stam",
                "Directional evade step. Dodging an attack restores stamina and grants +25% counter damage.",
                kDash, 0xFF22C55E, null, new ItemStack(net.minecraft.world.item.Items.FEATHER), false));

        // Sort equipped weapon's skills to the top!
        List<SaoSkillEntry> sorted = new ArrayList<>();
        for (SaoSkillEntry e : all) if (e.equipped) sorted.add(e);
        for (SaoSkillEntry e : all) if (!e.equipped) sorted.add(e);
        return sorted;
    }

    private void renderProfileSkillsPanel(GuiGraphics g, Layout L, int pmx, int pmy) {
        int panelX = L.subX + L.subW + Math.round(24 * L.uiScale);
        int panelW = Math.round(356 * L.uiScale);
        int hdrH = Math.round(28 * L.uiScale);
        int profH = Math.round(38 * L.uiScale);
        int rowH = Math.round(38 * L.uiScale);
        int rowGap = Math.max(2, Math.round(2 * L.uiScale));
        int visible = 6;
        int totalH = hdrH + profH + Math.round(10 * L.uiScale) + hdrH + visible * (rowH + rowGap) + Math.round(16 * L.uiScale);
        int panelY = Mth.clamp(L.centerY - totalH / 2, 24, L.fbH - totalH - 24);

        // 1. "Weapon Skills" Header
        g.fill(panelX + 3, panelY + 3, panelX + panelW + 3, panelY + totalH + 3, 0x26000000);
        g.fill(panelX, panelY, panelX + panelW, panelY + hdrH, 0xFF88929E);
        g.drawString(this.font, SaoFont.hdText("Weapon Mastery  ·  LV " + ClientStatsCache.level),
                panelX + Math.round(10 * L.uiScale), panelY + Math.round(7 * L.uiScale), 0xFFFFFFFF, false);

        // Weapon Proficiency row
        int profY = panelY + hdrH;
        g.fill(panelX, profY, panelX + panelW, profY + profH, 0xF5F8FAFC);
        String wepName = "Unarmed";
        if (this.minecraft != null && this.minecraft.player != null && !this.minecraft.player.getMainHandItem().isEmpty()) {
            wepName = SaoItemCategory.categorize(this.minecraft.player.getMainHandItem()).label;
        }
        int tier = Math.max(1, 1 + (ClientStatsCache.level - 1) / 3);
        int mastery = 100 + ClientStatsCache.level * 25 + (ClientStatsCache.str - 1) * 10;
        g.drawString(this.font, SaoFont.hdText(wepName + "  (Tier " + tier + ")"),
                panelX + Math.round(10 * L.uiScale), profY + Math.round(7 * L.uiScale), 0xFF1E293B, false);
        String mStr = "PWR " + mastery;
        g.drawString(this.font, SaoFont.hdText(mStr), panelX + panelW - Math.round(10 * L.uiScale) - this.font.width(SaoFont.hdText(mStr)),
                profY + Math.round(7 * L.uiScale), 0xFF334155, false);
        int barX = panelX + Math.round(10 * L.uiScale);
        int barW = panelW - Math.round(20 * L.uiScale);
        int barY = profY + profH - Math.round(8 * L.uiScale);
        float lvRatio = ClientStatsCache.xpNeeded > 0 ? Mth.clamp((float) ClientStatsCache.xp / ClientStatsCache.xpNeeded, 0.08F, 1.0F) : 0.5F;
        g.fill(barX, barY, barX + barW, barY + Math.round(4 * L.uiScale), 0xFFCBD5E1);
        g.fill(barX, barY, barX + Math.round(barW * lvRatio), barY + Math.round(4 * L.uiScale), 0xFFE59B28);

        // 2. "Sword Skills" Header
        int skHdrY = profY + profH + Math.round(10 * L.uiScale);
        g.fill(panelX, skHdrY, panelX + panelW, skHdrY + hdrH, 0xFF88929E);
        g.drawString(this.font, SaoFont.hdText("Sword Skills"), panelX + Math.round(10 * L.uiScale), skHdrY + Math.round(7 * L.uiScale), 0xFFFFFFFF, false);

        // 3. Skill Rows
        List<SaoSkillEntry> skList = buildSaoSkillEntries();
        int listY = skHdrY + hdrH + Math.round(4 * L.uiScale);
        for (int r = 0; r < visible; r++) {
            int idx = skillScrollOffset + r;
            if (idx >= skList.size()) break;
            SaoSkillEntry sk = skList.get(idx);
            int ry = listY + r * (rowH + rowGap);
            boolean sel = (idx == selectedSkillIdx);
            boolean hov = pmx >= panelX && pmx <= panelX + panelW && pmy >= ry && pmy < ry + rowH;

            int bg = sel ? 0xFFF2A900 : (hov ? 0xFFE2E8F0 : (sk.equipped ? 0xFFFFFBEB : 0xF8FFFFFF));
            g.fill(panelX, ry, panelX + panelW, ry + rowH, bg);
            g.fill(panelX + Math.round(40 * L.uiScale), ry + rowH - 2, panelX + panelW - Math.round(8 * L.uiScale), ry + rowH, sel ? 0xFFFFFFFF : sk.accentColor);

            int iconSize = Math.round(24 * L.uiScale);
            int ix = panelX + Math.round(9 * L.uiScale);
            int iy = ry + Math.round(7 * L.uiScale);
            if (sk.skillIcon != null) {
                SaoTextureHelper.blitSmooth(g, sk.skillIcon, ix, iy, iconSize, iconSize);
            } else {
                float iScale = (22.0F * L.uiScale) / 16.0F;
                g.pose().pushPose();
                g.pose().translate(ix, iy, 20.0F);
                g.pose().scale(iScale, iScale, 1.0F);
                g.renderItem(sk.iconStack, 0, 0);
                g.pose().popPose();
            }

            int txtCol = sel ? 0xFFFFFFFF : 0xFF1E293B;
            int keyCol = sel ? 0xFFFFFFFF : (sk.equipped ? 0xFFD97706 : 0xFF475569);
            String title = sk.equipped ? ("★ " + sk.name) : sk.name;
            g.drawString(this.font, SaoFont.hdText(title), panelX + Math.round(42 * L.uiScale), ry + Math.round(10 * L.uiScale), txtCol, sel);
            var kComp = SaoFont.hdText(sk.keyLabel);
            g.drawString(this.font, kComp, panelX + panelW - Math.round(12 * L.uiScale) - this.font.width(kComp),
                    ry + Math.round(10 * L.uiScale), keyCol, sel);
        }
    }

    private void renderLeftSkillDetailCard(GuiGraphics g, Layout L, SaoSkillEntry sk, int pmx, int pmy) {
        int cardW = Math.round(308 * L.uiScale);
        int cardH = Math.round(476 * L.uiScale);
        int cardX = L.centerX - L.orbSize / 2 - Math.round(28 * L.uiScale) - cardW;
        int cardY = Mth.clamp(L.centerY - cardH / 2, 24, L.fbH - cardH - 24);

        g.fill(cardX + 4, cardY + 4, cardX + cardW + 4, cardY + cardH + 4, 0x36000000);
        g.fillGradient(cardX, cardY, cardX + cardW, cardY + cardH, 0xFAFFFFFF, 0xF2F1F5F9);
        g.fill(cardX, cardY, cardX + cardW, cardY + 1, 0xFFFFFFFF);

        int ptrW = Math.round(16 * L.uiScale);
        int ptrH = Math.round(24 * L.uiScale);
        SaoTextureHelper.blitSmooth(g, MENU_POINTER_RIGHT, cardX + cardW - 1, L.centerY - ptrH / 2, ptrW, ptrH);

        // Title + divider
        SaoFont.drawCenteredFitted(g, this.font, SaoFont.hdText(sk.name),
                cardX, cardY + Math.round(12 * L.uiScale), cardW, Math.round(28 * L.uiScale), Math.round(14 * L.uiScale), 0xFF1E293B, false);
        int divY = cardY + Math.round(44 * L.uiScale);
        g.fill(cardX + Math.round(18 * L.uiScale), divY, cardX + cardW - Math.round(18 * L.uiScale), divY + 1, 0xFF94A3B8);

        // Colored Subtitle
        SaoFont.drawCenteredFitted(g, this.font, SaoFont.hdText(sk.category),
                cardX, divY + Math.round(8 * L.uiScale), cardW, Math.round(22 * L.uiScale), Math.round(10 * L.uiScale), sk.accentColor, false);

        // Large Centered Skill Icon with radial aura
        int iconCenterY = divY + Math.round(68 * L.uiScale);
        int glowR = Math.round(32 * L.uiScale);
        g.fill(cardX + cardW / 2 - glowR, iconCenterY - glowR, cardX + cardW / 2 + glowR, iconCenterY + glowR, (0x28 << 24) | (sk.accentColor & 0xFFFFFF));
        if (sk.skillIcon != null) {
            int bigSz = Math.round(52 * L.uiScale);
            SaoTextureHelper.blitSmooth(g, sk.skillIcon, cardX + (cardW - bigSz) / 2, iconCenterY - bigSz / 2, bigSz, bigSz);
        } else {
            float bigScale = (48.0F * L.uiScale) / 16.0F;
            g.pose().pushPose();
            g.pose().translate(cardX + (cardW - 16 * bigScale) / 2.0F, iconCenterY - 8 * bigScale, 60.0F);
            g.pose().scale(bigScale, bigScale, 1.0F);
            g.renderItem(sk.iconStack, 0, 0);
            g.pose().popPose();
        }

        // Stats & Blows lines
        int statsY = iconCenterY + Math.round(42 * L.uiScale);
        SaoFont.drawCenteredFitted(g, this.font, SaoFont.hdText(sk.stats),
                cardX, statsY, cardW, Math.round(20 * L.uiScale), Math.round(10 * L.uiScale), 0xFF334155, false);
        SaoFont.drawCenteredFitted(g, this.font, SaoFont.hdText(sk.blows),
                cardX, statsY + Math.round(20 * L.uiScale), cardW, Math.round(20 * L.uiScale), Math.round(10 * L.uiScale), 0xFF475569, false);

        // Grey Description Box (matching reference video!)
        int padX = cardX + Math.round(18 * L.uiScale);
        int innerW = cardW - Math.round(36 * L.uiScale);
        int descY = statsY + Math.round(46 * L.uiScale);
        int descH = Math.round(138 * L.uiScale);
        g.fill(padX, descY, padX + innerW, descY + descH, 0xFFE2E8F0);
        g.fill(padX, descY, padX + innerW, descY + 1, 0xFFCBD5E1);
        g.fill(padX, descY + descH - 1, padX + innerW, descY + descH, 0xFFCBD5E1);

        var wrapped = this.font.split(SaoFont.hdText(sk.description), innerW - Math.round(16 * L.uiScale));
        int ly = descY + Math.round(10 * L.uiScale);
        int lineStep = Math.round(17 * L.uiScale);
        for (int i = 0; i < Math.min(wrapped.size(), 7); i++) {
            g.drawString(this.font, wrapped.get(i), padX + Math.round(8 * L.uiScale), ly + i * lineStep, 0xFF1E293B, false);
        }

        // Bottom "Skill key" + Slate Button
        int btnH = Math.round(34 * L.uiScale);
        int btnW = cardW - Math.round(44 * L.uiScale);
        int btnX = cardX + Math.round(22 * L.uiScale);
        int btnY = cardY + cardH - btnH - Math.round(18 * L.uiScale);
        g.drawString(this.font, SaoFont.hdText("Skill key"), btnX, btnY - Math.round(18 * L.uiScale), 0xFF475569, false);
        boolean hov = pmx >= btnX && pmx <= btnX + btnW && pmy >= btnY && pmy <= btnY + btnH;
        g.fill(btnX, btnY, btnX + btnW, btnY + btnH, hov ? 0xFF64748B : 0xFF88929E);
        SaoFont.drawCenteredFitted(g, this.font, SaoFont.hdText("Key: " + sk.keyLabel),
                btnX, btnY + Math.round(7 * L.uiScale), btnW, Math.round(20 * L.uiScale), Math.round(11 * L.uiScale), 0xFFFFFFFF, false);
    }

    private static int distSq(int x1, int y1, int x2, int y2) {
        int dx = x1 - x2;
        int dy = y1 - y2;
        return dx * dx + dy * dy;
    }
}
