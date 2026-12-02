package com.cheese.rolepack.content.item;

import io.wifi.starrailexpress.cca.SREPlayerMoodComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import org.agmas.noellesroles.component.FoodDrinkGlowComponent;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * 饮料类食物（可乐 / 雪碧 / 芬达）。
 *
 * <p><b>为什么不给它 FOOD 组件</b>：SRE 判定"吃东西任务"（{@code Task.EAT}）的地方是
 * {@code Player#eat(...)} 的注入 —— 只要物品带 FOOD 组件就算"吃"，
 * 会误完成吃东西任务。而"喝东西任务"只有药水/蜂蜜瓶才会触发。所以饮料这里不带 FOOD，
 * 改为手动实现：喝的动作、喝水音、回饱食度、完成喝东西任务。</p>
 *
 * <p>另外支持：</p>
 * <ul>
 *   <li>{@code loopSound}：喝的过程中循环播放（可乐），打断就停（客户端控制器负责停）；</li>
 *   <li>{@code finishSound}：喝完播放一声（雪碧 xuebi）；</li>
 *   <li>{@code onFinished}：喝完的附加效果（可乐夜视 / 雪碧速度 II）。</li>
 * </ul>
 */
public class DrinkItem extends Item {

    /** 喝一口需要的 tick（原版食物/药水都是 32）。 */
    private static final int USE_DURATION = 32;

    private final int nutrition;
    private final float saturation;

    /** 使用过程中循环播放的音效（可空）。 */
    private final @Nullable SoundEvent loopSound;

    /** 喝完播放的音效（可空）。 */
    private final @Nullable SoundEvent finishSound;

    /** 喝完的附加效果（可空）。 */
    private final @Nullable Consumer<ServerPlayer> onFinished;

    /** 物品介绍的语言键（可空）。 */
    private final @Nullable String tooltipKey;

    /** 喝完音效的播放音量（默认 1.0，可单独调低某些饮料）。 */
    private float finishSoundVolume = 1.0F;

    public DrinkItem(Properties properties, int nutrition, float saturation) {
        this(properties, nutrition, saturation, null, null, null);
    }

    /** 只要音效、不需要额外效果的便捷构造（芬达用）。 */
    public DrinkItem(Properties properties, int nutrition, float saturation,
            @Nullable SoundEvent loopSound, @Nullable SoundEvent finishSound) {
        this(properties, nutrition, saturation, loopSound, finishSound, null);
    }

    public DrinkItem(Properties properties, int nutrition, float saturation,
            @Nullable SoundEvent loopSound, @Nullable SoundEvent finishSound,
            @Nullable Consumer<ServerPlayer> onFinished) {
        this(properties, nutrition, saturation, loopSound, finishSound, onFinished, null);
    }

    public DrinkItem(Properties properties, int nutrition, float saturation,
            @Nullable SoundEvent loopSound, @Nullable SoundEvent finishSound,
            @Nullable Consumer<ServerPlayer> onFinished, @Nullable String tooltipKey) {
        super(properties);
        this.nutrition = nutrition;
        this.saturation = saturation;
        this.loopSound = loopSound;
        this.finishSound = finishSound;
        this.onFinished = onFinished;
        this.tooltipKey = tooltipKey;
    }

    /**
     * 设置"喝完音效"的音量（链式调用）。
     *
     * <p>雪碧的 xuebi 比其它音效响，所以单独调低一点。</p>
     */
    public DrinkItem withFinishVolume(float volume) {
        this.finishSoundVolume = Math.max(0.0F, volume);
        return this;
    }

    /** 使用中循环播放的音效（没有就返回 null）。 */
    public @Nullable SoundEvent getLoopSound() {
        return loopSound;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context,
            java.util.List<net.minecraft.network.chat.Component> tooltip, net.minecraft.world.item.TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        if (tooltipKey != null) {
            tooltip.add(net.minecraft.network.chat.Component.translatable(tooltipKey)
                    .withStyle(net.minecraft.ChatFormatting.GRAY));
        }
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.DRINK;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return USE_DURATION;
    }

    @Override
    public SoundEvent getDrinkingSound() {
        return SoundEvents.GENERIC_DRINK;
    }

    @Override
    public SoundEvent getEatingSound() {
        return SoundEvents.GENERIC_DRINK;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!(entity instanceof Player player)) {
            return stack;
        }
        if (!level.isClientSide) {
            if (nutrition > 0) {
                player.getFoodData().eat(nutrition, saturation);
            }
            // 肥宅喝到了：计入"吃喝"进度
            com.cheese.rolepack.role.OtakuRole.onConsumed(player);
            // 完成 SRE 的「喝东西」任务
            try {
                SREPlayerMoodComponent.KEY.get(player).drinkCocktail();
            } catch (Throwable ignored) {
            }
            try {
                FoodDrinkGlowComponent.playerDrink(player, stack);
            } catch (Throwable ignored) {
            }
            // 喝完的音效（雪碧）
            if (finishSound != null) {
                // 用"实体锚定"的播放方式：声音绑定在玩家身上，
                // 附近玩家听到的声音会【跟随饮用者移动】，而不是固定在他喝完那一刻的位置。
                level.playSound(null, player, finishSound,
                        SoundSource.PLAYERS, finishSoundVolume, 1.0F);
            }
            // 喝完的附加效果
            if (onFinished != null && player instanceof ServerPlayer sp) {
                onFinished.accept(sp);
            }
            level.playSound(null, player,
                    SoundEvents.GENERIC_DRINK, SoundSource.PLAYERS, 0.5F, 1.0F);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        return stack;
    }
}
