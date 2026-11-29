package com.cheese.rolepack.client;

/**
 * 「强制潜行」的客户端计时器（炸鸡效果）。
 *
 * <p>由 {@link com.cheese.rolepack.content.item.ForceSneakPayload} 的客户端接收器写入剩余 tick，
 * 由 {@code OtakuForceSneakMixin} 每 tick 读取并强制 {@code LocalPlayer#setShiftKeyDown(true)}。</p>
 *
 * <p><b>不禁止抬头</b>：只强制蹲下状态，视角旋转完全不受影响。</p>
 */
public final class OtakuForceSneak {

    /** 剩余强制潜行的 tick。 */
    private static int remaining;

    private OtakuForceSneak() {
    }

    /** 开始强制潜行 N tick（取较大值，避免连续两次吃炸鸡时被缩短）。 */
    public static void force(int ticks) {
        remaining = Math.max(remaining, ticks);
    }

    /** 客户端每 tick 调用，递减计时。 */
    public static void tick() {
        if (remaining > 0) {
            remaining--;
        }
    }

    /** 当前是否处于强制潜行状态。 */
    public static boolean isForced() {
        return remaining > 0;
    }

    /** 主动清除（例如死亡/换世界）。 */
    public static void clear() {
        remaining = 0;
    }
}
