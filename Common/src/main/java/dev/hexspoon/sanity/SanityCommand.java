package dev.hexspoon.sanity;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionLevel;

import java.util.function.Predicate;

/**
 * /hexspoon sanity get|set|add|reset —— 查询与管理员调整理智值。
 */
public final class SanityCommand {
    private SanityCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        Predicate<CommandSourceStack> any = src -> src.permissions()
            .hasPermission(new Permission.HasCommandLevel(PermissionLevel.byId(0)));
        Predicate<CommandSourceStack> admin = src -> hasAdmin(src);

        dispatcher.register(Commands.literal("hexspoon")
            .then(Commands.literal("sanity")
                .requires(any)
                .then(Commands.literal("get")
                    .executes(SanityCommand::getSelf)
                    .then(Commands.argument("player", EntityArgument.player())
                        .executes(ctx -> getOther(ctx, EntityArgument.getPlayer(ctx, "player")))))
                .then(Commands.literal("set")
                    .requires(admin)
                    .then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("value", DoubleArgumentType.doubleArg(0.0, 100000.0))
                            .executes(ctx -> set(ctx, EntityArgument.getPlayer(ctx, "player"),
                                DoubleArgumentType.getDouble(ctx, "value"))))))
                .then(Commands.literal("add")
                    .requires(admin)
                    .then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("delta", DoubleArgumentType.doubleArg(-100000.0, 100000.0))
                            .executes(ctx -> add(ctx, EntityArgument.getPlayer(ctx, "player"),
                                DoubleArgumentType.getDouble(ctx, "delta"))))))
                .then(Commands.literal("reset")
                    .requires(admin)
                    .then(Commands.argument("player", EntityArgument.player())
                        .executes(ctx -> reset(ctx, EntityArgument.getPlayer(ctx, "player")))))
            )
        );
    }

    private static boolean hasAdmin(CommandSourceStack source) {
        return source.permissions().hasPermission(new Permission.HasCommandLevel(PermissionLevel.byId(2)));
    }

    private static int getSelf(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            source.sendFailure(Component.translatable("hexspoon.command.sanity.player_only"));
            return 0;
        }
        return report(source, player);
    }

    private static int getOther(CommandContext<CommandSourceStack> ctx, ServerPlayer target) {
        CommandSourceStack source = ctx.getSource();
        ServerPlayer self = source.getPlayer();
        if ((self == null || !self.getUUID().equals(target.getUUID())) && !hasAdmin(source)) {
            source.sendFailure(Component.translatable("hexspoon.command.sanity.no_permission"));
            return 0;
        }
        return report(source, target);
    }

    private static int report(CommandSourceStack source, ServerPlayer target) {
        double sanity = SanityManager.getSanity(target);
        double max = SanityManager.getMaxSanity(target);
        String stage = SanityManager.stageName(target);
        String lock = String.format("%.1f", SanityManager.isLockActive(target)
            ? (SanityStore.getLockEnd(target) - target.level().getGameTime()) / 20.0 : 0.0);
        source.sendSystemMessage(Component.translatable("hexspoon.command.sanity.get",
            target.getName().getString(),
            String.format("%.1f", sanity),
            String.format("%.1f", max),
            stage,
            lock));
        return 1;
    }

    private static int set(CommandContext<CommandSourceStack> ctx, ServerPlayer target, double value) {
        SanityManager.adminSet(target, value);
        ctx.getSource().sendSystemMessage(Component.translatable("hexspoon.command.sanity.set",
            target.getName().getString(), String.format("%.1f", SanityManager.getSanity(target))));
        return 1;
    }

    private static int add(CommandContext<CommandSourceStack> ctx, ServerPlayer target, double delta) {
        SanityManager.adminAdd(target, delta);
        ctx.getSource().sendSystemMessage(Component.translatable("hexspoon.command.sanity.add",
            target.getName().getString(), String.format("%.1f", SanityManager.getSanity(target))));
        return 1;
    }

    private static int reset(CommandContext<CommandSourceStack> ctx, ServerPlayer target) {
        SanityManager.adminReset(target);
        ctx.getSource().sendSystemMessage(Component.translatable("hexspoon.command.sanity.reset",
            target.getName().getString()));
        return 1;
    }
}
