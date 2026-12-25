package com.aincrad.ui.combat;

import com.aincrad.combat.inventory.SaoItemCategory;
import com.aincrad.ui.SaoUiFabricMod;
import com.aincrad.ui.SaoUiSounds;
import com.aincrad.ui.item.SaoClassWeapons;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * SAO Sheath / Unsheath manager (Z key) for Fabric 1.21.4:
 * - Sheathing stows mainhand + offhand weapons and renders them on the player's back.
 * - Unsheathing (Z or pressing Attack while sheathed) draws them straight back into the hands with metallic SFX.
 */
public final class SaoSheathManager {
    public record SheathedPair(ItemStack main, ItemStack off) {
        public boolean isEmpty() {
            return (main == null || main.isEmpty()) && (off == null || off.isEmpty());
        }
    }

    public record S2CSheathSync(int entityId, ItemStack main, ItemStack off) implements CustomPacketPayload {
        public static final Type<S2CSheathSync> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(SaoUiFabricMod.MOD_ID, "sheath_sync"));
        public static final StreamCodec<RegistryFriendlyByteBuf, S2CSheathSync> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, S2CSheathSync::entityId,
                ItemStack.OPTIONAL_STREAM_CODEC, S2CSheathSync::main,
                ItemStack.OPTIONAL_STREAM_CODEC, S2CSheathSync::off,
                S2CSheathSync::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private static final Map<UUID, SheathedPair> SERVER_CACHE = new ConcurrentHashMap<>();
    private static final Map<UUID, SheathedPair> CLIENT_CACHE = new ConcurrentHashMap<>();

    private SaoSheathManager() {}

    public static void updateClientCache(UUID playerId, ItemStack main, ItemStack off) {
        if ((main == null || main.isEmpty()) && (off == null || off.isEmpty())) {
            CLIENT_CACHE.remove(playerId);
        } else {
            CLIENT_CACHE.put(playerId, new SheathedPair(
                    main != null ? main.copy() : ItemStack.EMPTY,
                    off != null ? off.copy() : ItemStack.EMPTY));
        }
    }

    public static SheathedPair getClientSheathed(UUID playerId) {
        return CLIENT_CACHE.get(playerId);
    }

    public static boolean isClientSheathed(UUID playerId) {
        SheathedPair pair = CLIENT_CACHE.get(playerId);
        return pair != null && !pair.isEmpty();
    }

    public static void clearServer(ServerPlayer sp) {
        SERVER_CACHE.remove(sp.getUUID());
    }

    public static void syncToPlayer(ServerPlayer viewer, ServerPlayer target) {
        SheathedPair pair = SERVER_CACHE.getOrDefault(target.getUUID(), new SheathedPair(ItemStack.EMPTY, ItemStack.EMPTY));
        ServerPlayNetworking.send(viewer, new S2CSheathSync(target.getId(), pair.main(), pair.off()));
    }

    private static void broadcast(ServerPlayer sp, ItemStack main, ItemStack off) {
        S2CSheathSync pkt = new S2CSheathSync(sp.getId(), main, off);
        ServerPlayNetworking.send(sp, pkt);
        for (ServerPlayer watcher : PlayerLookup.tracking(sp)) {
            if (!watcher.getUUID().equals(sp.getUUID())) {
                ServerPlayNetworking.send(watcher, pkt);
            }
        }
    }

    public static void handleToggle(ServerPlayer sp, boolean onlyUnsheath) {
        SheathedPair current = SERVER_CACHE.getOrDefault(sp.getUUID(), new SheathedPair(ItemStack.EMPTY, ItemStack.EMPTY));

        if (!current.isEmpty()) {
            ItemStack curMain = sp.getMainHandItem();
            ItemStack curOff = sp.getOffhandItem();
            Inventory inv = sp.getInventory();

            if (!current.main().isEmpty()) {
                if (curMain.isEmpty()) {
                    sp.setItemSlot(EquipmentSlot.MAINHAND, current.main().copy());
                } else {
                    int selected = inv.selected;
                    if (!inv.add(curMain.copy())) {
                        sp.drop(curMain.copy(), false);
                    }
                    inv.setItem(selected, current.main().copy());
                }
            }
            if (!current.off().isEmpty()) {
                if (curOff.isEmpty()) {
                    sp.setItemSlot(EquipmentSlot.OFFHAND, current.off().copy());
                } else {
                    if (!inv.add(curOff.copy())) {
                        sp.drop(curOff.copy(), false);
                    }
                    sp.setItemSlot(EquipmentSlot.OFFHAND, current.off().copy());
                }
            }
            SERVER_CACHE.remove(sp.getUUID());
            broadcast(sp, ItemStack.EMPTY, ItemStack.EMPTY);
            sp.inventoryMenu.broadcastChanges();
            float spPitch = getSheathPitch(current.main());
            SoundEvent unsheathSnd = isKatana(current.main()) ? SaoUiSounds.EF_KATANA_OUT : SaoUiSounds.EF_SWORD_IN;
            sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                    unsheathSnd, SoundSource.PLAYERS, 0.80F, 1.15F * spPitch);
            sp.displayClientMessage(Component.literal("§b[SAO] §fArma desembainhada"), true);
            return;
        }

        if (onlyUnsheath) return;

        ItemStack main = sp.getMainHandItem();
        ItemStack off = sp.getOffhandItem();
        boolean mainWeapon = !main.isEmpty() && SaoItemCategory.isWeapon(main);
        boolean offWeapon = !off.isEmpty() && SaoItemCategory.isWeapon(off);
        if (!mainWeapon && !offWeapon) {
            sp.displayClientMessage(Component.literal("§7[SAO] Segura uma arma para embainhar (Z)"), true);
            return;
        }

        ItemStack savedMain = mainWeapon ? main.copy() : ItemStack.EMPTY;
        ItemStack savedOff = offWeapon ? off.copy() : ItemStack.EMPTY;
        if (mainWeapon) sp.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        if (offWeapon) sp.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);

        SERVER_CACHE.put(sp.getUUID(), new SheathedPair(savedMain, savedOff));
        broadcast(sp, savedMain, savedOff);
        sp.inventoryMenu.broadcastChanges();
        float spPitch = getSheathPitch(savedMain);
        SoundEvent sheathSnd = isKatana(savedMain) ? SaoUiSounds.EF_KATANA_IN : SaoUiSounds.EF_SWORD_IN;
        sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                sheathSnd, SoundSource.PLAYERS, 0.75F, 0.92F * spPitch);
        sp.displayClientMessage(Component.literal("§b[SAO] §fArma embainhada"), true);
    }

    private static boolean isKatana(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().contains("katana");
    }

    private static float getSheathPitch(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 1.0F;
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        if (id.contains("dagger") || id.contains("rapier")) return 1.35F;
        if (id.contains("greatsword") || id.contains("greataxe") || id.contains("scythe")) return 0.72F;
        return 1.0F;
    }
}
