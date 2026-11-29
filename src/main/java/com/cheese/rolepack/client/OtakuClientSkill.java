package com.cheese.rolepack.client;

import com.cheese.rolepack.content.item.OtakuRollPayload;
import com.cheese.rolepack.role.OtakuRole;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import org.agmas.noellesroles.client.GKeyRoleSkill;

/**
 * 「肥宅」技能「肉蛋葱鸡」的客户端按键。
 *
 * <p>走 SRE/Noellesroles 的职业技能键钩子
 * {@code GKeyRoleSkill.register(role, beforeRhapsody, handler)}：
 * 只有当前职业是肥宅时才会被调用，返回 {@code true} 表示"按键已被我们消费"，
 * 不再落到 SRE 的通用技能逻辑里。</p>
 *
 * <p>客户端只发一个"我要滚"的请求，剩下的判定与物理都在服务端。</p>
 */
public final class OtakuClientSkill {

    private OtakuClientSkill() {
    }

    public static void register() {
        if (OtakuRole.role() == null) {
            // 职业还没注册（理论上不会发生），安全跳过
            return;
        }
        GKeyRoleSkill.register(OtakuRole.role(), false, (client, gameComponent) -> {
            LocalPlayer player = client.player;
            if (player == null) {
                return false;
            }
            ClientPlayNetworking.send(new OtakuRollPayload());
            return true;
        });
    }

    /** 客户端本地提示（供后续扩展使用，暂未调用）。 */
    @SuppressWarnings("unused")
    private static void hint(String langKey) {
        Minecraft client = Minecraft.getInstance();
        if (client.player != null) {
            client.player.displayClientMessage(Component.translatable(langKey), true);
        }
    }
}
