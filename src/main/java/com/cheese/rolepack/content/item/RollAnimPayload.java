package com.cheese.rolepack.content.item;

import com.cheese.rolepack.CheeseRolePack;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * 服务端 → 客户端：某个玩家<b>开始/结束</b>翻滚动画（S2C，{@code cheeserolepack:roll_anim}）。
 *
 * <p><b>为什么需要这个包</b>：翻滚动画的状态原来是从 {@code OtakuRoleData}（SRE 的职业数据）
 * 里读的。那份数据在本地玩家身上可靠，但<b>别人的职业数据在客户端不一定拿得到</b> ——
 * 结果就是"只有自己看得见自己在滚，别人看你只是蹲着不动"。</p>
 *
 * <p>所以改成：翻滚开始/结束时由服务端<b>广播给同维度所有玩家</b>，
 * 每个客户端各自记一份"实体 id → 是否在滚"的状态（{@code RollAnimState}），
 * 渲染层只读这份状态，跟职业数据无关。</p>
 */
public record RollAnimPayload(int entityId, boolean rolling) implements CustomPacketPayload {

    public static final Type<RollAnimPayload> ID = new Type<>(CheeseRolePack.id("roll_anim"));

    public static final StreamCodec<RegistryFriendlyByteBuf, RollAnimPayload> CODEC = StreamCodec.ofMember(
            (RollAnimPayload payload, RegistryFriendlyByteBuf buf) -> {
                buf.writeVarInt(payload.entityId());
                buf.writeBoolean(payload.rolling());
            },
            (RegistryFriendlyByteBuf buf) -> new RollAnimPayload(buf.readVarInt(), buf.readBoolean()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    /** 把"某玩家在滚/滚完"广播给同维度的所有玩家（含自己）。 */
    public static void broadcast(ServerPlayer player, boolean rolling) {
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        RollAnimPayload payload = new RollAnimPayload(player.getId(), rolling);
        for (ServerPlayer target : level.players()) {
            try {
                net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(target, payload);
            } catch (Throwable ignored) {
                // 单个玩家发包失败不影响其它人
            }
        }
    }
}
