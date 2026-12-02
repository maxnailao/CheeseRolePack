package com.cheese.rolepack.mixin.client;

import com.cheese.rolepack.role.OtakuRoleData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.wifi.starrailexpress.api.data.RoleData;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 「肉蛋葱鸡」的滚动动画 —— <b>连续翻滚</b>（不再有"站直"的停顿）。
 *
 * <h2>为什么绕身体中心转</h2>
 * <p>{@code setupRotations} 里 PoseStack 的原点在<b>脚底</b>。直接旋转就是「绕脚趾抡」，
 * 头画大圆、脚不动，像被抡起来的棍子。所以这里先把模型平移到<b>腰部高度</b>
 * （{@link #ROLL_PIVOT}）再旋转，最后用一个补偿平移把脚底放回目标高度 ——
 * 这就是「绕点 P 旋转 = T(P) · R · T(−P)」的标准做法。</p>
 *
 * <h2>这一版的变化：连续</h2>
 * <p>上一版是「翻一个跟头（360°）→ 站直滑行 → 再翻」。现在改成<b>匀速连续旋转</b>：
 * 角度随时钟线性累加并取模 360°，只要还在滚就一直转，节奏不断。
 * 同时叠加一个与旋转同周期的轻微起伏（滚到"上方"时抬高一点），让滚动更有重量感。</p>
 *
 * <h2>补偿量推导</h2>
 * <p>脚底点 {@code (0,0,0)} 依次经过 {@code +worldOffset → +pivot → R → ×scale → +t3}，
 * 要求最终落在 {@code worldOffset}，解得 {@code t3 = worldOffset*(1-scale) - scale*pivot}。</p>
 */
@Mixin(LivingEntityRenderer.class)
public class OtakuRollAnimationMixin {

    /** 旋转轴心高度（格）—— 相对脚底。0.95 大致是腰部，绕着它翻最像"人滚"。 */
    private static final double ROLL_PIVOT = 0.78D;

    /** 蜷缩缩放：<1 时身体变小，视觉上像缩成一团。 */
    private static final float ROLL_SCALE = 1.1F;

    /** 滚动时整体下移（格），让"球"贴地。 */
    private static final double ROLL_DROP = 0.45D;

    /** 滚动时的起伏幅度（格）：与旋转同周期，转一圈起伏一次。 */
    private static final double ROLL_LIFT = 0.07D;

    @Inject(method = "setupRotations", at = @At("TAIL"), require = 0)
    private void cheeserolepack$rollAnimation(LivingEntity entity, PoseStack poseStack, float ageInTicks,
            float rotationYaw, float partialTick, float scale, CallbackInfo ci) {
        if (!(entity instanceof Player player) || !isRolling(player)) {
            return;
        }

        // —— 全角度旋转 ——
        // OtakuRollSpin 累加的是【世界坐标系】里的旋转，而 setupRotations 所在的局部坐标系
        // 已经被"实体朝向 yaw"转过一次（EntityRenderDispatcher 在 render 前会做
        // mulPose(Axis.YP.rotationDegrees(180 - yaw))）。所以要把世界旋转换算回局部：
        //
        // 整条渲染链是  Y · R · (S·T)   （Y 是 yaw，S 是 scale(-1,-1,1)，T 是脚下的平移）。
        // 目标是在世界坐标里把整个人转 W：
        //     Y · R · (S·T) = W · Y · (S·T)   =>   R = Yinv · W · Y
        // 也就是说只需要用 Y 做一次共轭，后面的 S 与 T 会自然约掉。
        // （之前漏了这一步，导致翻滚方向跟着朝向乱：往前走却往后滚、往右走却往前滚。）
        org.joml.Quaternionf w = com.cheese.rolepack.client.OtakuRollSpin.getRotation(player);
        org.joml.Quaternionf y = new org.joml.Quaternionf()
                .rotateY((float) Math.toRadians(180.0D - rotationYaw));
        org.joml.Quaternionf rotation = new org.joml.Quaternionf(y).conjugate()
                .mul(w)
                .mul(y);
        // 起伏跟着累计角度走：每转一圈起伏一次
        double phase = Math.toRadians(com.cheese.rolepack.client.OtakuRollSpin.getTotalDegrees(player));
        double lift = Math.sin(phase) * ROLL_LIFT;

        double worldOffset = lift - ROLL_DROP;
        double s = ROLL_SCALE;
        // 让脚底最终仍落在 worldOffset 的补偿量
        double t3 = worldOffset * (1.0D - s) - s * ROLL_PIVOT;

        poseStack.translate(0.0D, worldOffset, 0.0D);       // 1) 整体抬/压
        poseStack.translate(0.0D, ROLL_PIVOT, 0.0D);        // 2) 移到身体轴心
        poseStack.mulPose(rotation);                        // 3) 全角度旋转（绕与速度垂直的轴）
        poseStack.scale((float) s, (float) s, (float) s);   // 4) 蜷起来
        poseStack.translate(0.0D, t3, 0.0D);                // 5) 回位，脚底贴 worldOffset
    }

    /** 从同步数据里读"是不是在滚"。 */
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
