package com.cheese.rolepack.mixin.client;

import com.cheese.rolepack.client.OtakuForceSneak;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 炸鸡效果：在 1 秒内<b>强制本地玩家潜行</b>。
 *
 * <p>挂在 {@link LocalPlayer#aiStep()} 的 <b>TAIL</b>（原版输入与移动都算完之后）：</p>
 * <ul>
 *   <li>{@code setShiftKeyDown(true)} —— 让实体真的处于"蹲下"状态（姿势/视线高度都随之变化）；</li>
 *   <li>{@code input.shiftKeyDown = true} —— 同步"移动输入"层的蹲下标记，让移速也按潜行算。</li>
 * </ul>
 *
 * <p><b>不禁止抬头</b>：这里完全不碰 {@code xRot/yRot}，鼠标视角照常自由旋转。</p>
 *
 * <p>放在 TAIL 而不是 HEAD：原版 {@code aiStep} 开头会用键盘状态调用 {@code input.tick(...)}
 * 覆盖 {@code shiftKeyDown}，只有放在末尾才不会被覆盖。</p>
 */
@Mixin(LocalPlayer.class)
public class OtakuForceSneakMixin {

    @Inject(method = "aiStep", at = @At("TAIL"), require = 0)
    private void cheeserolepack$forceSneak(CallbackInfo ci) {
        if (!OtakuForceSneak.isForced()) {
            return;
        }
        LocalPlayer self = (LocalPlayer) (Object) this;
        self.setShiftKeyDown(true);
        if (self.input != null) {
            self.input.shiftKeyDown = true;
        }
    }
}
