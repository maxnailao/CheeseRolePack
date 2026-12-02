package com.cheese.rolepack.mixin.client;

import com.cheese.rolepack.role.OtakuRoleData;
import io.wifi.starrailexpress.api.data.RoleData;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 滚动时的「抱膝蜷缩」姿势。
 *
 * <p>在 {@link HumanoidModel#setupAnim} 的 <b>TAIL</b> 注入（即原版动画算完之后覆盖）：
 * 只有"正在滚的玩家"才改姿势，其它情况完全不动。</p>
 *
 * <p>姿势构成（单位：弧度）：</p>
 * <ul>
 *   <li><b>双臂</b>：向前环抱（{@code xRot ≈ -1.4}）、向内收（{@code yRot ±0.55}）、
 *       再叠一点 {@code zRot} 让手臂"扣"在一起 —— 看起来就是双手抱住膝盖；</li>
 *   <li><b>双腿</b>：向前收起（{@code xRot ≈ -1.5}），稍微内外分开；</li>
 *   <li><b>躯干</b>：前倾 {@code 0.35}；<b>头</b>：低下 {@code 0.45}（收下巴）。</li>
 * </ul>
 *
 * <p>体型缩小由渲染器的 {@code ROLL_SCALE} 负责（现在 0.60），
 * 两者叠加就是"缩小的、抱成一团的球"。</p>
 */
@Mixin(HumanoidModel.class)
public class OtakuRollPoseMixin {

    // 注意描述符必须写泛型擦除后的版本：HumanoidModel<T extends LivingEntity>
    // 的 setupAnim 真实描述符是 (Lnet/minecraft/world/entity/LivingEntity;FFFFF)V，
    // 写成 Entity 会 InvalidInjectionException 直接崩客户端（第一版就是这么崩的）。
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",
            at = @At("TAIL"), require = 0)
    private void cheeserolepack$curlPose(LivingEntity entity, float limbSwing, float limbSwingAmount,
            float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        if (!(entity instanceof Player player) || !isRolling(player)) {
            return;
        }
        HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;

        // 双手抱住膝盖：向前 + 向内 + 轻微内扣
        model.rightArm.xRot = -1.40F;
        model.rightArm.yRot = -0.55F;
        model.rightArm.zRot = 0.85F;
        model.leftArm.xRot = -1.40F;
        model.leftArm.yRot = 0.55F;
        model.leftArm.zRot = -0.85F;

        // 双腿收起
        model.rightLeg.xRot = -1.50F;
        model.rightLeg.yRot = 0.18F;
        model.leftLeg.xRot = -1.50F;
        model.leftLeg.yRot = -0.18F;

        // 躯干前倾 + 低头（收下巴）
        model.body.xRot = 0.35F;
        model.head.xRot = 0.45F;
    }

    private static boolean isRolling(Player player) {
        // 优先用服务端广播的动画状态（这样别人也看得见）；本地玩家再兜底读职业数据
        try {
            if (com.cheese.rolepack.client.RollAnimState.isRolling(player)) {
                return true;
            }
        } catch (Throwable ignored) {
        }
        OtakuRoleData data = RoleData.getNullable(OtakuRoleData.class, player);
        return data != null && data.isRolling();
    }
}
