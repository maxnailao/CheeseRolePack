package com.cheese.rolepack.content.item;

import com.cheese.rolepack.CheeseRolePack;
import com.cheese.rolepack.role.OtakuRole;
import com.cheese.rolepack.role.OtakuRoleData;
import io.wifi.starrailexpress.api.PlayerParticipationFilter;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import org.agmas.noellesroles.init.ModEffects;

/**
 * 「肥宅」技能「肉蛋葱鸡」的发动请求（C2S，{@code cheeserolepack:roll}）。
 *
 * <p>客户端只负责"按下技能键"这一个动作，是否真的能滚、能滚多久、速度多少
 * 全部由服务端 {@link OtakuRole#startRoll} 判定与驱动，客户端无法伪造。</p>
 */
public record OtakuRollPayload() implements CustomPacketPayload {

    public static final Type<OtakuRollPayload> ID = new Type<>(CheeseRolePack.id("roll"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OtakuRollPayload> CODEC = StreamCodec.ofMember(
            (OtakuRollPayload payload, RegistryFriendlyByteBuf buf) -> {
            },
            (RegistryFriendlyByteBuf buf) -> new OtakuRollPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void handle(OtakuRollPayload payload, ServerPlayNetworking.Context context) {
        context.server().execute(() -> {
            ServerPlayer player = context.player();
            if (player == null) {
                return;
            }
            OtakuRoleData data = OtakuRole.dataOf(player);
            if (data == null) {
                return;
            }
            // 技能期间再按一次技能键 → 提前中断
            if (data.isRolling()) {
                OtakuRole.abortRoll(player, data);
                return;
            }
            if (!OtakuRole.isOtaku(player) || !player.isAlive() || player.isSpectator()
                    || PlayerParticipationFilter.isExcluded(player)) {
                return;
            }
            if (player.hasEffect(ModEffects.SAFE_TIME)
                    || player.hasEffect(ModEffects.SKILL_BANED)
                    || player.hasEffect(ModEffects.SKILL_FREEZED)) {
                return;
            }
            if (!OtakuRole.canStartRoll(player, data)) {
                return;
            }
            OtakuRole.startRoll(player, data);
        });
    }
}
