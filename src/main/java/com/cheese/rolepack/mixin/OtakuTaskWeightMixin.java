package com.cheese.rolepack.mixin;

import com.cheese.rolepack.role.OtakuRole;
import io.wifi.starrailexpress.cca.SREPlayerTaskComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

/**
 * 让「肥宅」的任务抽取偏向吃喝。
 *
 * <p>SRE 抽任务的地方是 {@code EntityInteractionBlockEntity#generateRandomTask(ServerPlayer)}，
 * 逻辑是「可用任务列表里去掉已有的，然后<b>均匀随机</b>取一个」：</p>
 * <pre>
 * SREPlayerTaskComponent.Task randomTask = filteredTasks.get(player.getRandom().nextInt(filteredTasks.size()));
 * </pre>
 *
 * <p>没有现成的"按职业加权"钩子，所以在 {@code nextInt(bound)} 这一层做重定向：
 * 我们自己按同样的规则重建一遍候选列表（可用任务 − 已有任务），
 * 然后再按<b>权重</b>选出下标返回给 SRE —— 不修改 SRE 代码，也不需要访问它的私有列表。</p>
 *
 * <p>权重：吃喝（EAT / DRINK）高、锻炼（EXERCISE）低、其它保持中性。</p>
 */
@Mixin(targets = "io.wifi.starrailexpress.content.block_entity.EntityInteractionBlockEntity")
public class OtakuTaskWeightMixin {

    /** 吃喝任务权重。 */
    private static final int WEIGHT_EAT_DRINK = 6;

    /** 锻炼任务权重（低概率）。 */
    private static final int WEIGHT_EXERCISE = 1;

    /** 其它任务权重。 */
    private static final int WEIGHT_OTHER = 3;

    @Redirect(method = "generateRandomTask", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/util/RandomSource;nextInt(I)I"))
    private static int cheeserolepack$weightedTaskIndex(RandomSource random, int bound) {
        ServerPlayer player = cheeserolepack$CURRENT_PLAYER.get();
        if (player == null || bound <= 1 || !OtakuRole.isOtaku(player)) {
            return random.nextInt(bound);
        }
        try {
            List<SREPlayerTaskComponent.Task> candidates = candidatesFor(player, bound);
            if (candidates.isEmpty()) {
                return random.nextInt(bound);
            }
            int total = 0;
            int[] weights = new int[candidates.size()];
            for (int i = 0; i < candidates.size(); i++) {
                weights[i] = weightOf(candidates.get(i));
                total += weights[i];
            }
            int roll = random.nextInt(total);
            for (int i = 0; i < candidates.size(); i++) {
                roll -= weights[i];
                if (roll < 0) {
                    return Math.min(i, bound - 1);
                }
            }
        } catch (Throwable ignored) {
            // 任何异常都退回原版均匀随机
        }
        return random.nextInt(bound);
    }

    /** 重建 SRE 的候选列表顺序：可用任务里去掉玩家已经有的。 */
    private static List<SREPlayerTaskComponent.Task> candidatesFor(ServerPlayer player, int bound) {
        List<SREPlayerTaskComponent.Task> available =
                new ArrayList<>(SREPlayerTaskComponent.Task.getAvailableTasksList());
        if (available.isEmpty()) {
            return List.of();
        }
        SREPlayerTaskComponent component = SREPlayerTaskComponent.KEY.get(player);
        if (component != null) {
            available.removeIf(component.tasks::containsKey);
        }
        if (available.isEmpty()) {
            // 与 SRE 一致：全都做过就退回完整列表
            available = new ArrayList<>(SREPlayerTaskComponent.Task.getAvailableTasksList());
        }
        // 防御：长度必须与 bound 对齐，否则放弃加权（返回空 → 调用方回退随机）
        if (available.size() != bound) {
            return List.of();
        }
        return available;
    }

    private static int weightOf(SREPlayerTaskComponent.Task task) {
        return switch (task) {
            case EAT, DRINK -> WEIGHT_EAT_DRINK;
            case EXERCISE -> WEIGHT_EXERCISE;
            default -> WEIGHT_OTHER;
        };
    }

    /**
     * 当前线程正在为哪个玩家抽任务（ThreadLocal 避免单机集成服/多线程下串扰或残留引用）。
     */
    @Unique
    private static final ThreadLocal<ServerPlayer> cheeserolepack$CURRENT_PLAYER = new ThreadLocal<>();

    @Inject(method = "generateRandomTask", require = 0, at = @At("HEAD"), remap = false)
    private static void cheeserolepack$capturePlayer(ServerPlayer player,
            CallbackInfoReturnable<Object> cir) {
        cheeserolepack$CURRENT_PLAYER.set(player);
    }

    @Inject(method = "generateRandomTask", require = 0, at = @At("RETURN"), remap = false)
    private static void cheeserolepack$clearPlayer(ServerPlayer player,
            CallbackInfoReturnable<Object> cir) {
        cheeserolepack$CURRENT_PLAYER.remove();
    }
}
