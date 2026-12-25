package com.aincrad.ui.entity;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * SAO Training Dummy (Fabric 1.21.4 port of MmmMmmMmmMmm Target Dummy functionality).
 * Shows damage taken in chat/actionbar, regenerates full HP after 3 seconds out of combat,
 * and can be removed by shift-right-clicking.
 */
public class SaoDummyEntity extends Mob {
    private int regenDelayTicks = 0;

    public SaoDummyEntity(EntityType<? extends Mob> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.setCustomName(Component.literal("§bTraining Dummy"));
        this.setCustomNameVisible(false);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 1000.0)
                .add(Attributes.MOVEMENT_SPEED, 0.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.ARMOR, 0.0);
    }

    @Override
    protected void registerGoals() {
        // Stationary training dummy
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        this.setDeltaMovement(0.0, this.getDeltaMovement().y, 0.0);
        if (!this.level().isClientSide) {
            if (this.regenDelayTicks > 0) {
                this.regenDelayTicks--;
            } else if (this.getHealth() < this.getMaxHealth()) {
                this.setHealth(this.getMaxHealth());
            }
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean ok = super.hurtServer(level, source, amount);
        if (ok) {
            this.regenDelayTicks = 60;
            this.setHealth(Math.max(1.0F, this.getHealth()));
            level.playSound(null, this.blockPosition(), SoundEvents.ARMOR_STAND_HIT, SoundSource.NEUTRAL, 0.8F, 1.05F);
            if (source.getEntity() instanceof Player p) {
                p.displayClientMessage(Component.literal(String.format("§b[Dummy] §fDMG: §e%.1f", amount)), true);
            }
        }
        return ok;
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (player.isShiftKeyDown() && !this.level().isClientSide) {
            this.discard();
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }
}
