package com.cheese.rolepack.content.item;

import com.cheese.rolepack.role.OtakuRole;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * 商店食物（可乐/雪碧/芬达/炸鸡/汉堡/薯条）。
 *
 * <p>除了"不能丢弃"之外，还支持三种附加表现：</p>
 * <ul>
 *   <li>{@code pickupSound}：把该物品<b>切到手上</b>时播放（汉堡用）；</li>
 *   <li>{@code eatSound}：<b>吃完</b>时播放（汉堡用）；</li>
 *   <li>{@code onEaten}：吃完后的额外效果（汉堡的 1 秒无敌）。</li>
 * </ul>
 *
 * <p>所有音效都由<b>服务端</b>在玩家位置用 {@link SoundSource#PLAYERS} 播放，
 * 音量 1.0 —— 与 SRE「小刀掏刀」({@code TMMSounds.ITEM_KNIFE_PREPARE}, 1.0) 同一档，
 * 因此附近玩家都能听见（环境真实音），不是只有自己听到的 UI 音。</p>
 */
public class ShopFoodItem extends Item {

    /** 切到手上时播放的音效（可空）。 */
    private final @Nullable SoundEvent pickupSound;

    /** 吃完时播放的音效（可空）。 */
    private final @Nullable SoundEvent eatSound;

    /** 吃完后的附加效果（可空）。 */
    private final @Nullable Consumer<ServerPlayer> onEaten;

    /** 物品介绍的语言键（可空）。 */
    private final @Nullable String tooltipKey;

    public ShopFoodItem(Properties properties) {
        this(properties, null, null, null, null);
    }

    public ShopFoodItem(Properties properties, @Nullable SoundEvent pickupSound,
            @Nullable SoundEvent eatSound, @Nullable Consumer<ServerPlayer> onEaten) {
        this(properties, pickupSound, eatSound, onEaten, null);
    }

    public ShopFoodItem(Properties properties, @Nullable SoundEvent pickupSound,
            @Nullable SoundEvent eatSound, @Nullable Consumer<ServerPlayer> onEaten,
            @Nullable String tooltipKey) {
        super(properties);
        this.pickupSound = pickupSound;
        this.eatSound = eatSound;
        this.onEaten = onEaten;
        this.tooltipKey = tooltipKey;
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

    /** 切到手上时该播什么（没有就返回 null）。 */
    public @Nullable SoundEvent getPickupSound() {
        return pickupSound;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide && entity instanceof Player player) {
            // 肥宅吃到了：计入"吃喝"进度
            OtakuRole.onConsumed(player);
            if (eatSound != null) {
                level.playSound(null, player.getX(), player.getY(), player.getZ(), eatSound,
                        SoundSource.PLAYERS, 1.0F, 1.0F);
            }
            if (onEaten != null && player instanceof ServerPlayer sp) {
                onEaten.accept(sp);
            }
        }
        return super.finishUsingItem(stack, level, entity);
    }
}
