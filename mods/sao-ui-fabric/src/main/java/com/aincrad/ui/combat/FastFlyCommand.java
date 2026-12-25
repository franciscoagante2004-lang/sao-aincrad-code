package com.aincrad.ui.combat;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * /fastfly [1..10] command to boost creative/spectator flight speed for exploring Floor 1.
 */
public final class FastFlyCommand {
    private FastFlyCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("fastfly")
                .requires(src -> src.hasPermission(2))
                .executes(ctx -> setSpeed(ctx.getSource(), 3.0F))
                .then(Commands.argument("multiplier", FloatArgumentType.floatArg(0.5F, 10.0F))
                        .executes(ctx -> setSpeed(ctx.getSource(), FloatArgumentType.getFloat(ctx, "multiplier")))));
    }

    private static int setSpeed(CommandSourceStack source, float mult) {
        if (source.getEntity() instanceof ServerPlayer sp) {
            sp.getAbilities().setFlyingSpeed(0.05F * mult);
            sp.onUpdateAbilities();
            source.sendSuccess(() -> Component.literal("§b[SAO] Velocidade de voo ajustada para " + mult + "x."), false);
            return 1;
        }
        return 0;
    }
}
