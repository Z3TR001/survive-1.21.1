package hema.survive;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import hema.survive.Body.BodyPart;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.command.CommandSource;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

public final class Command {
    private Command() {
    }

    private static List<String> partNames() {
        List<String> names = new ArrayList<>();
        for (BodyPart p : BodyPart.ALL) names.add(p.key);
        return names;
    }

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(CommandManager.literal("survive")
                        .requires(src -> src.hasPermissionLevel(2))
                        .then(CommandManager.literal("status").executes(Command::status))
                        .then(CommandManager.literal("thirst")
                                .then(CommandManager.literal("set")
                                        .then(CommandManager.argument("value", IntegerArgumentType.integer(0, Thirst.MAX))
                                                .executes(ctx -> {
                                                    ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                                                    Thirst.set(p, IntegerArgumentType.getInteger(ctx, "value"));
                                                    Thirst.sync(p, Heat.drainPerSecond(p));
                                                    int now = Thirst.get(p);
                                                    ctx.getSource().sendFeedback(() -> Text.literal("Thirst set to " + now), false);
                                                    return 1;
                                                }))))
                        .then(CommandManager.literal("blood")
                                .then(CommandManager.literal("set")
                                        .then(CommandManager.argument("value", FloatArgumentType.floatArg(0f, 100f))
                                                .executes(ctx -> {
                                                    ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                                                    BodyData d = BodyData.of(p);
                                                    d.blood = FloatArgumentType.getFloat(ctx, "value");
                                                    d.dirty = true;
                                                    ctx.getSource().sendFeedback(() -> Text.literal("Blood set to " + Math.round(d.blood) + "%"), false);
                                                    return 1;
                                                }))))
                        .then(CommandManager.literal("body")
                                .executes(Command::body)
                                .then(CommandManager.literal("reset").executes(ctx -> {
                                    ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                                    BodyData.of(p).reset();
                                    ctx.getSource().sendFeedback(() -> Text.literal("Body reset"), false);
                                    return 1;
                                }))
                                .then(CommandManager.literal("sever")
                                        .then(CommandManager.argument("part", StringArgumentType.word())
                                                .suggests((c, b) -> CommandSource.suggestMatching(partNames(), b))
                                                .executes(ctx -> {
                                                    ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                                                    BodyPart part = BodyPart.byKey(StringArgumentType.getString(ctx, "part"));
                                                    if (part == null) return fail(ctx);
                                                    BodyDamage.applyDirect(p, part, 1000f);
                                                    ctx.getSource().sendFeedback(() -> Text.literal("Destroyed " + part.key), false);
                                                    return 1;
                                                })))
                                .then(CommandManager.literal("set")
                                        .then(CommandManager.argument("part", StringArgumentType.word())
                                                .suggests((c, b) -> CommandSource.suggestMatching(partNames(), b))
                                                .then(CommandManager.argument("value", FloatArgumentType.floatArg(0f, 100f))
                                                        .executes(ctx -> {
                                                            ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                                                            BodyPart part = BodyPart.byKey(StringArgumentType.getString(ctx, "part"));
                                                            if (part == null) return fail(ctx);
                                                            BodyData d = BodyData.of(p);
                                                            float v = FloatArgumentType.getFloat(ctx, "value");
                                                            if (v < d.hp(part)) BodyDamage.applyDirect(p, part, d.hp(part) - v);
                                                            else d.setHp(part, v);
                                                            ctx.getSource().sendFeedback(() -> Text.literal(part.key + " set to " + Math.round(v) + "%"), false);
                                                            return 1;
                                                        })))))));
    }

    private static int fail(CommandContext<ServerCommandSource> ctx) {
        ctx.getSource().sendError(Text.literal("Unknown body part. Use: head, torso, right_arm, left_arm, right_leg, left_leg"));
        return 0;
    }

    private static int body(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
        ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
        BodyData d = BodyData.of(p);
        StringBuilder sb = new StringBuilder();
        for (BodyPart part : BodyPart.ALL) {
            sb.append(part.key).append(' ');
            if (d.gone(part)) sb.append("GONE");
            else sb.append(Math.round(d.hp(part))).append('%');
            if (d.prosthetic(part)) sb.append(" [prosthetic]");
            if (d.bleeding(part)) sb.append(" [bleeding]");
            sb.append(" | ");
        }
        sb.append("blood ").append(Math.round(d.blood)).append('%');
        String msg = sb.toString();
        ctx.getSource().sendFeedback(() -> Text.literal(msg), false);
        return 1;
    }

    private static int status(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
        ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
        String msg = "Thirst " + Thirst.get(p) + "/" + Thirst.MAX + ", drain " + Heat.drainPerSecond(p) + "/s";
        ctx.getSource().sendFeedback(() -> Text.literal(msg), false);
        return 1;
    }
}