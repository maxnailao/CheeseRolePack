package com.cheese.rolepack.content.item;

import com.cheese.rolepack.CheeseRolePack;
import com.cheese.rolepack.role.OtakuRole;
import com.cheese.rolepack.role.OtakuRoleData;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * 「肉蛋葱鸡」滚动期间的<b>移动输入包</b>（C2S，{@code cheeserolepack:otaku_move}）。
 *
 * <p>为什么需要它：滚动完全由玩家输入驱动，但服务端的 {@code Player#zza/xxa}
 * 只在客户端发送 {@code ServerboundPlayerInputPacket} 时才更新（按键变化时才发），
 * 读到的常常是 0 —— 表现就是"按着 W 也不加速"。</p>
 *
 * <p>所以滚动期间由客户端<b>每 tick</b>主动上报当前的前后/左右输入，
 * 服务端按最近的输入驱动加速度；超过 {@link OtakuRoleData#INPUT_TIMEOUT_TICKS}
 * 没收到就当没有输入（防止掉线后一直往一个方向冲）。</p>
 */
public record OtakuMovePayload(float forward, float strafe) implements CustomPacketPayload {

    public static final Type<OtakuMovePayload> ID = new Type<>(CheeseRolePack.id("otaku_move"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OtakuMovePayload> CODEC = StreamCodec.ofMember(
            (OtakuMovePayload payload, RegistryFriendlyByteBuf buf) -> {
                buf.writeFloat(payload.forward());
                buf.writeFloat(payload.strafe());
            },
            (RegistryFriendlyByteBuf buf) -> new OtakuMovePayload(buf.readFloat(), buf.readFloat()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void handle(OtakuMovePayload payload, ServerPlayNetworking.Context context) {
        context.server().execute(() -> {
            ServerPlayer player = context.player();
            if (player == null || !OtakuRole.isOtaku(player)) {
                return;
            }
            OtakuRoleData data = OtakuRole.dataOf(player);
            if (data == null || !data.isRolling()) {
                return;
            }
            float forward = Float.isFinite(payload.forward()) ? Math.max(-1.0F, Math.min(1.0F, payload.forward())) : 0.0F;
            float strafe = Float.isFinite(payload.strafe()) ? Math.max(-1.0F, Math.min(1.0F, payload.strafe())) : 0.0F;
            data.setRollInput(forward, strafe);
        });
    }
}
