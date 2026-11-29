package com.cheese.rolepack.content.item;

import com.cheese.rolepack.CheeseRolePack;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * 服务端 → 客户端：让本地玩家被<b>强制潜行</b>若干 tick（炸鸡效果）。
 *
 * <p>为什么需要这个包：原版的蹲下是<b>客户端权威</b>的 —— 服务端 {@code setShiftKeyDown(true)}
 * 只改变服务端那份状态（别人看得到你在蹲），本地玩家自己的视角/姿势仍按键盘输入走。
 * 要让"自己也被强制蹲下 1 秒"，必须由客户端把 {@code LocalPlayer#setShiftKeyDown(true)}
 * 强行设上，这正是 {@code OtakuForceSneakMixin} 做的事，本包只负责把时长告诉客户端。</p>
 */
public record ForceSneakPayload(int ticks) implements CustomPacketPayload {

    public static final Type<ForceSneakPayload> ID = new Type<>(CheeseRolePack.id("force_sneak"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ForceSneakPayload> CODEC = StreamCodec.ofMember(
            (ForceSneakPayload payload, RegistryFriendlyByteBuf buf) -> buf.writeVarInt(payload.ticks()),
            (RegistryFriendlyByteBuf buf) -> new ForceSneakPayload(buf.readVarInt()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    /** 服务端发给某个玩家。 */
    public static void sendTo(ServerPlayer player, int ticks) {
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player, new ForceSneakPayload(ticks));
    }
}
