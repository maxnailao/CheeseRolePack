package com.cheese.rolepack.client;

import io.wifi.starrailexpress.event.AllowOtherCameraType;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/**
 * 翻滚期间的<b>强制第三人称背部视角</b>（参考 SRE「咸鱼」的做法）。
 *
 * <p>实现方式：注册 SRE 的 {@link AllowOtherCameraType} 事件 —— 这是 SRE 提供的官方钩子，
 * 咸鱼、观影模式等都用它来锁定视角。当本地玩家处于翻滚状态时返回
 * {@code THIRD_PERSON_BACK}，其余时候返回 {@code NO_CHANGE}（不干预玩家自己的视角设置）。</p>
 *
 * <p>技能中断或结束（{@link RollAnimState} 里没有这个玩家了）时，
 * 主动把视角<b>切回第一人称</b>，符合"结束后恢复第一人称"的要求。</p>
 */
public final class OtakuRollCamera {

    /** 本次翻滚是否由我们强制切过视角。 */
    private static boolean forced;

    private OtakuRollCamera() {
    }

    /** 客户端初始化时调用一次。 */
    public static void register() {
        AllowOtherCameraType.EVENT.register((original, localPlayer) -> {
            if (localPlayer != null && RollAnimState.isRolling(localPlayer)) {
                return AllowOtherCameraType.ReturnCameraType.THIRD_PERSON_BACK;
            }
            return AllowOtherCameraType.ReturnCameraType.NO_CHANGE;
        });
    }

    /** 客户端每 tick 调用：检测翻滚开始/结束，结束时恢复第一人称。 */
    public static void tick() {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        boolean rolling = player != null && RollAnimState.isRolling(player);

        if (rolling) {
            forced = true;
            return;
        }
        if (forced) {
            forced = false;
            try {
                // 技能结束/中断：恢复第一人称
                client.options.setCameraType(CameraType.FIRST_PERSON);
            } catch (Throwable ignored) {
                // 选项不可用时忽略
            }
        }
    }

    /** 断开连接/退服时重置强制第三人称标志。 */
    public static void reset() {
        forced = false;
    }
}
