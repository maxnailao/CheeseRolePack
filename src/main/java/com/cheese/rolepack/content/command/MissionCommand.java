package com.cheese.rolepack.content.command;

import com.cheese.rolepack.CheeseRolePack;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.wifi.starrailexpress.cca.SREPlayerTaskComponent;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Locale;

/**
 * 调试命令：{@code /cheeserolepack:mission set <任务> [玩家]}——
 * 把目标玩家当前的任务<b>刷新</b>为指定任务。
 *
 * <p>同时注册一个别名 {@code /cheesemodpack:mission}（按你给的写法保留）。</p>
 *
 * <p>实现要点：SRE 的任务就是一个 {@code Map<Task, TrainTask>}，</p>
 * <ul>
 *   <li>{@link SREPlayerTaskComponent#tasks} 是 public 的 Map；</li>
 *   <li>每个 {@code Task} 枚举自带 {@code setFunction}（{@code CompoundTag -> TrainTask}），
 *       所以用 {@code task.setFunction.apply(nbt)} 就能造出任务实例；</li>
 *   <li>带计时的任务（睡眠/锻炼/洗澡/呼吸…）从 NBT 读 {@code timer}，
 *       这里按 SRE 的 {@code GameConstants} 默认时长填好，避免 0 tick 立刻完成。</li>
 * </ul>
 */
public final class MissionCommand {

    /** 任务名无效。 */
    private static final SimpleCommandExceptionType ERROR_INVALID_TASK =
            new SimpleCommandExceptionType(Component.translatable("commands.cheeserolepack.mission.invalid"));

    private MissionCommand() {
    }

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            var node = build("cheeserolepack:mission");
            dispatcher.getRoot().addChild(node);
            // 别名：按你要求的 /cheesemodpack:mission
            dispatcher.getRoot().addChild(build("cheesemodpack:mission"));
        });
    }

    private static LiteralCommandNode<CommandSourceStack> build(String literal) {
        return Commands.literal(literal)
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("set")
                        .then(Commands.argument("task", StringArgumentType.word())
                                // 补全：列出所有任务名（小写）
                                .suggests((ctx, builder) -> {
                                    for (SREPlayerTaskComponent.Task task : SREPlayerTaskComponent.Task.values()) {
                                        builder.suggest(task.name().toLowerCase(Locale.ROOT));
                                    }
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> {
                                    ServerPlayer target = ctx.getSource().getPlayer();
                                    if (target == null) {
                                        ctx.getSource().sendFailure(Component.translatable(
                                                "commands.cheeserolepack.mission.need_player"));
                                        return 0;
                                    }
                                    return setTask(ctx, target, StringArgumentType.getString(ctx, "task"));
                                })
                                .then(Commands.argument("players", EntityArgument.players())
                                        .executes(ctx -> {
                                            String taskName = StringArgumentType.getString(ctx, "task");
                                            int count = 0;
                                            for (ServerPlayer target : EntityArgument.getPlayers(ctx, "players")) {
                                                setTask(ctx, target, taskName);
                                                count++;
                                            }
                                            return count;
                                        }))))
                .build();
    }

    /** 把某个玩家的任务清空后设为指定任务。 */
    private static int setTask(CommandContext<CommandSourceStack> ctx, ServerPlayer player, String taskName)
            throws CommandSyntaxException {
        SREPlayerTaskComponent.Task task = parseTask(taskName);
        SREPlayerTaskComponent component = SREPlayerTaskComponent.KEY.get(player);
        if (component == null) {
            throw new SimpleCommandExceptionType(
                    Component.translatable("commands.cheeserolepack.mission.no_component")).create();
        }

        // 刷新 = 先清空现有任务，再放入指定任务
        component.tasks.clear();
        component.tasks.put(task, createTask(task));
        component.sync();

        ctx.getSource().sendSuccess(() -> Component.translatable(
                "commands.cheeserolepack.mission.set",
                task.name().toLowerCase(Locale.ROOT),
                player.getDisplayName()), false);
        CheeseRolePack.LOGGER.info("[任务命令] 已把 {} 的任务刷新为 {}",
                player.getName().getString(), task.name());
        return 1;
    }

    /** 解析任务名（大小写不敏感）。 */
    private static SREPlayerTaskComponent.Task parseTask(String name) throws CommandSyntaxException {
        String upper = name == null ? "" : name.toUpperCase(Locale.ROOT);
        for (SREPlayerTaskComponent.Task task : SREPlayerTaskComponent.Task.values()) {
            if (task.name().equals(upper)) {
                return task;
            }
        }
        throw ERROR_INVALID_TASK.create();
    }

    /** 造一个任务实例，并把计时类任务的 timer 填成 SRE 的默认时长。 */
    private static SREPlayerTaskComponent.TrainTask createTask(SREPlayerTaskComponent.Task task) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("type", task.ordinal());
        tag.putInt("timer", defaultTimer(task));
        return task.setFunction.apply(tag);
    }

    /** 计时类任务的默认 tick 数（与 SRE 的 GameConstants 保持一致）。 */
    private static int defaultTimer(SREPlayerTaskComponent.Task task) {
        var gc = io.wifi.starrailexpress.game.GameConstants.class;
        try {
            return switch (task) {
                case SLEEP -> io.wifi.starrailexpress.game.GameConstants.SLEEP_TASK_DURATION;
                case OUTSIDE -> io.wifi.starrailexpress.game.GameConstants.OUTSIDE_TASK_DURATION;
                case RAED_BOOK -> io.wifi.starrailexpress.game.GameConstants.READ_BOOK_TASK_DURATION;
                case EXERCISE -> io.wifi.starrailexpress.game.GameConstants.EXERCISE_TASK_DURATION;
                case MEDITATE -> io.wifi.starrailexpress.game.GameConstants.MEDITATE_TASK_DURATION;
                case BATHE -> io.wifi.starrailexpress.game.GameConstants.BATHE_TASK_DURATION;
                case TOILET -> io.wifi.starrailexpress.game.GameConstants.TOILET_TASK_DURATION;
                case CHAIR -> io.wifi.starrailexpress.game.GameConstants.CHAIR_TASK_DURATION;
                case BREATHE -> io.wifi.starrailexpress.game.GameConstants.BREATHE_TASK_DURATION;
                case BE_ALONE -> io.wifi.starrailexpress.game.GameConstants.BE_ALONE_TASK_DURATION;
                default -> 20 * 60;
            };
        } catch (Throwable ignored) {
            return 20 * 60;
        }
    }
}
