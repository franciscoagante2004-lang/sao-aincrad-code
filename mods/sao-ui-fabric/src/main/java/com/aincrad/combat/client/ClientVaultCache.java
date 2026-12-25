package com.aincrad.combat.client;

import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class ClientVaultCache {
    public record Entry(ItemStack template, int count) {}

    private static List<Entry> entries = Collections.emptyList();
    private static int version = 0;

    private ClientVaultCache() {}

    public static List<Entry> getEntries() {
        return entries;
    }

    public static int getVersion() {
        return version;
    }

    public static void update(List<Entry> newEntries) {
        entries = Collections.unmodifiableList(new ArrayList<>(newEntries));
        version++;
    }

    public static void requestWithdraw(ItemStack template, int count) {}

    public static void sendAction(int action, int param) {}
}
