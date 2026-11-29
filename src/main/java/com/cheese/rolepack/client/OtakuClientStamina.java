package com.cheese.rolepack.client;

import com.cheese.rolepack.role.OtakuRoleData;
import io.wifi.starrailexpress.api.data.RoleData;
import io.wifi.starrailexpress.util.PlayerStaminaGetter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * 滚动期间的<b>客户端</b>体力回填。
 *
 * <p>为什么服务端写回不够：SRE 的体力消耗发生在 {@code Player#aiStep} 里
 * （{@code sprintingTicks -= 1}），而 <b>{@code aiStep} 在客户端也会跑</b>。
 * 体力条（HUD）读的是客户端自己的那份值，服务端写回不会每 tick 同步下来，
 * 所以玩家看到体力还在掉。</p>
 *
 * <p>这里在客户端每 tick 也做一次「掐掉疾跑 + 把体力写回滚动开始值」，
 * 两端一起保证<b>翻滚全程体力条纹丝不动</b>。</p>
 */
public final class OtakuClientStamina {

    private OtakuClientStamina() {
    }

    /** 客户端每 tick 调用。 */
    public static void tick() {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null) {
            return;
        }
        OtakuRoleData data;
        try {
            data = RoleData.getNullable(OtakuRoleData.class, player);
        } catch (Throwable ignored) {
            return;
        }
        if (data == null || !data.isRolling()) {
            return;
        }
        float target = data.getRollStamina();
        if (target < 0.0F) {
            return;
        }
        // 关掉疾跑，避免 SRE 的消耗分支被触发
        player.setSprinting(false);
        writeStamina(player, target);

        // 每 tick 上报移动输入（服务端靠它做加速度；vanilla 的 zza/xxa 只在按键变化时更新）
        try {
            float forward = player.input != null ? player.input.forwardImpulse : 0.0F;
            float strafe = player.input != null ? player.input.leftImpulse : 0.0F;
            net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(
                    new com.cheese.rolepack.content.item.OtakuMovePayload(forward, strafe));
        } catch (Throwable ignored) {
            // 网络未就绪时忽略
        }
    }

    private static void writeStamina(Player player, float value) {
        try {
            if (player instanceof PlayerStaminaGetter getter) {
                getter.starrailexpress$setStamina(value);
            }
        } catch (Throwable ignored) {
            // 没有体力系统时忽略
        }
    }
}
