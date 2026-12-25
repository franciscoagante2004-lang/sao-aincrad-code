package com.aincrad.combat.inventory;

import net.minecraft.world.item.*;

public enum SaoItemCategory {
    ALL("All"),
    WEAPONS("Weapons"),
    ARMOR("Armor"),
    CONSUMABLES("Consumables"),
    MATERIALS("Materials"),
    UTILITY("Utility");

    public final String label;
    SaoItemCategory(String label) { this.label = label; }

    public static boolean isWeapon(ItemStack st) {
        if (st == null || st.isEmpty()) return false;
        Item it = st.getItem();
        return it instanceof SwordItem || it instanceof AxeItem || it instanceof DiggerItem
                || it instanceof BowItem || it instanceof CrossbowItem || it instanceof TridentItem
                || it instanceof ShieldItem;
    }

    public static boolean isArmor(ItemStack st) {
        return st != null && !st.isEmpty() && st.getItem() instanceof ArmorItem;
    }

    public static SaoItemCategory categorize(ItemStack st) {
        if (isWeapon(st)) return WEAPONS;
        if (isArmor(st)) return ARMOR;
        if (st != null && (st.has(net.minecraft.core.component.DataComponents.FOOD) || st.getItem() instanceof PotionItem)) return CONSUMABLES;
        if (st != null && (st.getItem() instanceof BlockItem)) return MATERIALS;
        return UTILITY;
    }

    public static int getTargetQuickSlot(ItemStack st) {
        if (isWeapon(st)) return 0;
        if (st != null && st.has(net.minecraft.core.component.DataComponents.FOOD)) return 1;
        if (st != null && st.getItem() instanceof PotionItem) return 2;
        return 3;
    }

    public static String getQuickSlotLabel(int slot) {
        return switch (slot) {
            case 0 -> "Weapon";
            case 1 -> "Food";
            case 2 -> "Potion";
            case 3 -> "Utility";
            default -> "Pouch";
        };
    }
}
