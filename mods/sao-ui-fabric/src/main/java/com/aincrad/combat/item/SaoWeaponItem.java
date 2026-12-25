package com.aincrad.combat.item;

import net.minecraft.world.item.Item;

public class SaoWeaponItem extends Item {
    public SaoWeaponItem(Properties p) { super(p); }
    public SaoWeaponStyle getStyle() { return SaoWeaponStyle.ONE_HANDED; }
}
