package com.aincrad.combat.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;

public final class ClientStatsCache {
    public static int level = 1;
    public static int xp = 0;
    public static int xpNeeded = 100;
    public static int col = 0;
    public static int statPoints = 0;
    public static int str = 1;
    public static int vit = 1;
    public static int agi = 1;
    public static int stam = 1;
    public static String characterName = "";

    public static final class BattleResultHologram {
        public final int entityId;
        public final double x, y, z;
        public final int exp;
        public final int col;
        public int itemsCount;
        public final List<ItemStack> itemStacks = new ArrayList<>();
        public final boolean leveledUp;
        public final int prevLevel;
        public final int newLevel;
        public final long shownAtMs;
        public final long untilMs;

        public BattleResultHologram(int entityId, double x, double y, double z, int exp, int col,
                                    boolean leveledUp, int prevLevel, int newLevel) {
            this.entityId = entityId;
            this.x = x;
            this.y = y;
            this.z = z;
            this.exp = exp;
            this.col = col;
            this.leveledUp = leveledUp;
            this.prevLevel = prevLevel;
            this.newLevel = newLevel;
            this.shownAtMs = System.currentTimeMillis();
            this.untilMs = this.shownAtMs + (leveledUp ? 5200L : 4200L);
        }
    }

    private static final List<BattleResultHologram> ACTIVE_RESULTS = new ArrayList<>();

    private ClientStatsCache() {}

    public static String getDisplayName(String fallback) {
        return (characterName != null && !characterName.isBlank()) ? characterName : fallback;
    }

    public static void syncFromPlayer() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            level = Math.max(1, mc.player.experienceLevel + 1);
            xpNeeded = Math.max(1, mc.player.getXpNeededForNextLevel());
            xp = Math.round(mc.player.experienceProgress * xpNeeded);
        }
    }

    public static synchronized void recordKillResult(int entityId, double x, double y, double z, int gainedExp, int gainedCol) {
        int prevLv = level;
        col += Math.max(0, gainedCol);
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            int curLv = Math.max(1, mc.player.experienceLevel + 1);
            if (curLv > level) {
                statPoints += (curLv - level) * 3;
                level = curLv;
            }
        }
        boolean lvUp = level > prevLv;
        // Deduplicate if same entityId already recorded
        ACTIVE_RESULTS.removeIf(h -> h.entityId == entityId);
        ACTIVE_RESULTS.add(new BattleResultHologram(entityId, x, y, z, gainedExp, gainedCol, lvUp, prevLv, level));
        if (ACTIVE_RESULTS.size() > 8) {
            ACTIVE_RESULTS.remove(0);
        }
    }

    public static synchronized void attachKillDrops(int entityId, Collection<ItemEntity> drops) {
        if (drops == null || drops.isEmpty()) return;
        for (int i = ACTIVE_RESULTS.size() - 1; i >= 0; i--) {
            BattleResultHologram h = ACTIVE_RESULTS.get(i);
            if (h.entityId == entityId) {
                h.itemStacks.clear();
                int total = 0;
                for (ItemEntity ie : drops) {
                    if (ie == null) continue;
                    ItemStack st = ie.getItem();
                    if (st.isEmpty()) continue;
                    total += st.getCount();
                    boolean merged = false;
                    for (ItemStack existing : h.itemStacks) {
                        if (ItemStack.isSameItemSameComponents(existing, st)) {
                            existing.grow(st.getCount());
                            merged = true;
                            break;
                        }
                    }
                    if (!merged) {
                        h.itemStacks.add(st.copy());
                    }
                }
                h.itemsCount = total;
                break;
            }
        }
    }

    public static synchronized List<BattleResultHologram> snapshotActiveResults() {
        long now = System.currentTimeMillis();
        Iterator<BattleResultHologram> it = ACTIVE_RESULTS.iterator();
        while (it.hasNext()) {
            if (now >= it.next().untilMs) it.remove();
        }
        return new ArrayList<>(ACTIVE_RESULTS);
    }

    public static void applyServerSync(int lv, int pts, int s, int v, int a, int st, int c, float maxStam) {
        level = Math.max(1, lv);
        statPoints = Math.max(0, pts);
        str = Math.max(1, s);
        vit = Math.max(1, v);
        agi = Math.max(1, a);
        stam = Math.max(1, st);
        col = Math.max(0, c);
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            var es = com.aincrad.engine.skill.SaoEntityState.get(mc.player);
            es.maxStamina = maxStam;
            es.staminaRegenBonus = (stam - 1) * 0.015F + (level - 1) * 0.004F;
            if (es.stamina > maxStam) es.stamina = maxStam;
        }
    }

    public static void sendAllocateStat(int statIdx) {
        if (statPoints <= 0) return;
        statPoints--;
        switch (statIdx) {
            case 0 -> str++;
            case 1 -> vit++;
            case 2 -> agi++;
            case 3 -> stam++;
        }
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(
                new com.aincrad.ui.combat.SaoPlayerStatsManager.C2SAllocateStat(statIdx));
    }
}
