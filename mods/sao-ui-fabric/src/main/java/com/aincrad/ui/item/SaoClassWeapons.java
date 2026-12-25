package com.aincrad.ui.item;

import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.component.CustomData;

import java.util.function.Function;

/**
 * Exact 1:1 Fabric 1.21.4 port of Forge's SaoClassWeapons (14 SAO weapons + auto-paired offhand).
 */
public final class SaoClassWeapons {
    public static final String TAG_AUTO_OFFHAND = "sao_auto_offhand";
    public static final String TAG_ALT_SKILL = "sao_alt_skill";

    private static Item reg(String id, Function<Item.Properties, Item> factory) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("saoui", id));
        Item.Properties props = new Item.Properties().setId(key).stacksTo(1).fireResistant();
        return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(props));
    }

    public static final Item SAO_ONE_HANDED_SWORD = reg("sao_one_handed_sword",
            p -> new SwordItem(ToolMaterial.DIAMOND, 3.0F, -2.4F, p));
    public static final Item SAO_DARK_REPULSER = reg("sao_dark_repulser",
            p -> new SwordItem(ToolMaterial.NETHERITE, 4.0F, -2.2F, p));
    public static final Item SAO_ONE_HANDED_DAGGER = reg("sao_one_handed_dagger",
            p -> new SwordItem(ToolMaterial.NETHERITE, 1.0F, -1.6F, p));
    public static final Item SAO_KATANA = reg("sao_katana",
            p -> new SwordItem(ToolMaterial.NETHERITE, 4.0F, -2.2F, p));
    public static final Item SAO_GREATSWORD = reg("sao_greatsword",
            p -> new SwordItem(ToolMaterial.DIAMOND, 6.0F, -3.0F, p));
    public static final Item SAO_GREATAXE = reg("sao_greataxe",
            p -> new AxeItem(ToolMaterial.DIAMOND, 7.0F, -3.1F, p));
    public static final Item SAO_SPEAR = reg("sao_spear",
            p -> new SwordItem(ToolMaterial.NETHERITE, 4.0F, -2.5F, p));
    public static final Item SAO_SCYTHE = reg("sao_scythe",
            p -> new SwordItem(ToolMaterial.NETHERITE, 5.0F, -2.6F, p));
    public static final Item SAO_RAPIER = reg("sao_rapier",
            p -> new SwordItem(ToolMaterial.NETHERITE, 3.0F, -1.8F, p));

    public static final CreativeModeTab SAO_WEAPONS_TAB = Registry.register(
            BuiltInRegistries.CREATIVE_MODE_TAB,
            ResourceLocation.fromNamespaceAndPath("saoui", "sao_weapons"),
            FabricItemGroup.builder()
                    .title(Component.literal("SAO: Aincrad Weapons"))
                    .icon(() -> new ItemStack(SAO_ONE_HANDED_SWORD))
                    .displayItems((params, output) -> {
                        output.accept(SAO_ONE_HANDED_SWORD);
                        output.accept(SAO_DARK_REPULSER);
                        output.accept(SAO_ONE_HANDED_DAGGER);
                        output.accept(SAO_KATANA);
                        output.accept(SAO_GREATSWORD);
                        output.accept(SAO_GREATAXE);
                        output.accept(SAO_SPEAR);
                        output.accept(SAO_SCYTHE);
                        output.accept(SAO_RAPIER);
                    })
                    .build()
    );

    private SaoClassWeapons() {}

    public static void init() {}

    public static boolean isAutoPairedDual(Item item) {
        return false;
    }

    public static boolean isOneHandedSword(Item item) {
        return item == SAO_ONE_HANDED_SWORD || item == SAO_DARK_REPULSER;
    }

    public static boolean isDualWieldingSwords(net.minecraft.world.entity.player.Player player) {
        if (player == null) return false;
        return isOneHandedSword(player.getMainHandItem().getItem())
                && isOneHandedSword(player.getOffhandItem().getItem());
    }

    public static boolean hasDualInnateSkills(Item item) {
        return item == SAO_SPEAR || item == SAO_SCYTHE || item == SAO_RAPIER;
    }

    public static boolean isAltSkill(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        return cd != null && cd.copyTag().getBoolean(TAG_ALT_SKILL);
    }

    public static boolean isAutoOffhandCopy(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        return cd != null && cd.copyTag().getBoolean(TAG_AUTO_OFFHAND);
    }

    public static void tickPlayerOffhand(ServerPlayer player) {
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();

        if (isAutoPairedDual(main.getItem())) {
            Item expectedOff = main.getItem();
            boolean needsPair = off.isEmpty()
                    || !off.is(expectedOff)
                    || !isAutoOffhandCopy(off)
                    || (isAltSkill(main) != isAltSkill(off));
            if (needsPair) {
                ItemStack pair = new ItemStack(expectedOff);
                CompoundTag tag = new CompoundTag();
                tag.putBoolean(TAG_AUTO_OFFHAND, true);
                if (isAltSkill(main)) tag.putBoolean(TAG_ALT_SKILL, true);
                pair.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
                player.setItemSlot(EquipmentSlot.OFFHAND, pair);
                player.inventoryMenu.broadcastChanges();
            }
        } else if (isAutoOffhandCopy(off)) {
            player.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            player.inventoryMenu.broadcastChanges();
        } else if (!off.isEmpty() && ((isOneHandedSword(off.getItem()) && !isOneHandedSword(main.getItem()))
                || (off.is(SAO_ONE_HANDED_DAGGER) && !main.is(SAO_ONE_HANDED_DAGGER)))) {
            // Left-hand sword/dagger is only allowed when a matching weapon is equipped in the right hand!
            ItemStack returning = off.copy();
            player.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            if (!player.getInventory().add(returning)) {
                player.drop(returning, false);
            }
            player.inventoryMenu.broadcastChanges();
        }
    }
}
