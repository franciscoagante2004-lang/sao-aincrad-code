package com.aincrad.combat.item;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import java.util.Locale;

public enum SaoWeaponStyle {
    ONE_HANDED("One-Handed Sword"),
    DUAL_BLADE("Dual Swords"),
    RAPIER("Rapier"),
    GREATSWORD("Greatsword"),
    KATANA("Katana"),
    GREATAXE("Battleaxe"),
    GREATSHIELD("Two-Handed Shield"),
    SPEAR("Spear"),
    DAGGER("One-Handed Dagger"),
    DUAL_DAGGERS("Dual Daggers"),
    SCYTHE("Scythe");

    public final String displayName;
    SaoWeaponStyle(String displayName) { this.displayName = displayName; }

    public static boolean isTwoHanded(SaoWeaponStyle s) {
        return s == GREATSWORD || s == GREATAXE || s == SPEAR || s == SCYTHE || s == GREATSHIELD;
    }

    public static boolean canDualWield(SaoWeaponStyle s) {
        return s == ONE_HANDED || s == DUAL_BLADE || s == DAGGER || s == DUAL_DAGGERS;
    }

    public static boolean areHandsCompatible(SaoWeaponStyle main, SaoWeaponStyle off) {
        if (main == null || off == null) return false;
        if (isTwoHanded(main) || isTwoHanded(off)) return false;
        if ((main == DAGGER || main == DUAL_DAGGERS) && (off == DAGGER || off == DUAL_DAGGERS)) return true;
        return (main == ONE_HANDED || main == DUAL_BLADE) && (off == ONE_HANDED || off == DUAL_BLADE);
    }

    /**
     * Only allow equipping a One-Handed Sword or Dagger in the left hand (offhand)
     * if the right hand ALREADY has a compatible weapon equipped.
     */
    public static boolean canEquipOffhand(ItemStack candidate, Player player) {
        if (candidate == null || candidate.isEmpty() || player == null) return false;
        SaoWeaponStyle offStyle = styleOf(candidate);
        if (offStyle == null || !canDualWield(offStyle)) return false;
        ItemStack main = player.getMainHandItem();
        if (main.isEmpty()) main = player.getInventory().getItem(0);
        if (main.isEmpty()) return false;
        SaoWeaponStyle mainStyle = styleOf(main);
        if (mainStyle == null) return false;
        return areHandsCompatible(mainStyle, offStyle);
    }

    public static SaoWeaponStyle styleOf(ItemStack st) {
        if (st == null || st.isEmpty()) return null;
        Item it = st.getItem();
        ResourceLocation key = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(it);
        String p = key != null ? key.getPath().toLowerCase(Locale.ROOT) : "";
        if (it instanceof ShieldItem) return GREATSHIELD;
        if (p.contains("scythe") || p.contains("crescent_moon") || p.contains("crimson_moon") || p.contains("antitheus")) return SCYTHE;
        if (p.contains("katana") || p.contains("tachi") || p.contains("yamato") || p.contains("murasama") || p.contains("kusabimaru") || p.contains("satsujin") || p.contains("yoto")) return KATANA;
        if (p.contains("greatsword") || p.contains("broadblade") || p.contains("exsilium") || p.contains("solar") || p.contains("tormented") || p.contains("herrscher")) return GREATSWORD;
        if (p.contains("greataxe") || p.contains("battleaxe")) return GREATAXE;
        if (p.contains("spear") || p.contains("agony") || it instanceof TridentItem) return SPEAR;
        if (p.contains("rapier") || p.contains("ruine")) return RAPIER;
        if (p.contains("dual_swords") || p.contains("dual_sword")) return DUAL_BLADE;
        if (p.contains("dual_daggers") || p.contains("dual_dagger")) return DUAL_DAGGERS;
        if (p.contains("dagger") || p.contains("claw") || p.contains("jabberwocky")) return DAGGER;
        if (it instanceof AxeItem) return GREATAXE;
        if (it instanceof SwordItem) return ONE_HANDED;
        return null;
    }

    public static SaoWeaponStyle resolveActiveStyle(Player p) {
        SaoWeaponStyle m = styleOf(p.getMainHandItem());
        SaoWeaponStyle o = styleOf(p.getOffhandItem());
        if (m == DAGGER && o == DAGGER) return DUAL_DAGGERS;
        if (m != null && o != null && canDualWield(m) && m != DAGGER && canDualWield(o) && o != DAGGER) return DUAL_BLADE;
        return m != null ? m : (o != null ? o : ONE_HANDED);
    }
}
