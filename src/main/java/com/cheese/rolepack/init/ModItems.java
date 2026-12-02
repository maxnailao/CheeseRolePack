package com.cheese.rolepack.init;

import com.cheese.rolepack.CheeseRolePack;
import com.cheese.rolepack.content.item.AntiPersonnelMineItem;
import com.cheese.rolepack.content.item.ClaymoreMineItem;
import com.cheese.rolepack.content.item.DrinkItem;
import com.cheese.rolepack.content.item.Rpg7AmmoItem;
import com.cheese.rolepack.content.item.Rpg7Item;
import com.cheese.rolepack.content.item.ShopFoodItem;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;

/**
 * 本模组的物品注册（移植自 Ricord / noellesroles 的 {@code ModItems}：
 * RPG-7 三件套 + 阔剑地雷 + 反人员地雷）。
 *
 * <p>注册 id：{@code cheeserolepack:rpg7}、{@code cheeserolepack:rpg7_ammo}、
 * {@code cheeserolepack:claymore_mine}、{@code cheeserolepack:anti_personnel_mine}；
 * RPG-7 对应的模型是 {@code assets/cheeserolepack/models/item/rpg7.json} 与 {@code rpg7_ammo.json}，
 * 装填状态通过 {@code custom_model_data=1} 切到 {@code rpg7_loaded.json}；
 * 两颗地雷分别是 {@code models/item/claymore_mine.json} 与 {@code anti_personnel_mine.json}。</p>
 */
public final class ModItems {

    /** 薯条吃完回复的 SAN 值（SRE 的 mood 为 0~1，0.10 = 满条的 10 点）。 */
    public static final float FRIES_MOOD_RESTORE = 0.10F;


    /**
     * RPG-7 火箭筒
     * - 右键发射火箭弹，左键装填（最高 1 发，自动消耗背包中的火箭弹）
     * - 初始无弹药，装填后模型显示炮弹部分
     */
    public static final Item RPG7 = register("rpg7",
            new Rpg7Item(new Item.Properties().stacksTo(1)));

    /**
     * RPG-7 火箭弹
     * - 用于装填 RPG-7
     */
    public static final Item RPG7_AMMO = register("rpg7_ammo",
            new Rpg7AmmoItem(new Item.Properties()));

    /**
     * 阔剑地雷
     * - 长按右键 3 秒在脚下布设一颗未布防的地雷，布设后 2 秒冷却
     * - 空手右键地雷布防：布防后画出两条激光线，玩家踩进正面 0.8 格即引爆
     */
    public static final Item CLAYMORE_MINE = register("claymore_mine",
            new ClaymoreMineItem(new Item.Properties().stacksTo(16)));

    /**
     * 反人员地雷（移植自 RKD 的 {@code noellesroles:landmine}）
     * - 长按右键 3 秒在脚下布设，布设即消耗
     * - 布设者离开布设位置 3 秒后<b>自动布防</b>（不需要右键）
     * - 待发后玩家踩上地雷、再离开踩踏位置即引爆（球形 2.5 格）
     */
    public static final Item ANTI_PERSONNEL_MINE = register("anti_personnel_mine",
            new AntiPersonnelMineItem(new Item.Properties().stacksTo(16)));

    private ModItems() {
    }

    // ======================= 食物 =======================

    /** 可乐：饮料，随时可喝（2 点饱食度）。 */
    public static final Item COLA = register("cola",
            new DrinkItem(new Item.Properties(), 2, 0.2F,
                    // loopSound：喝的过程中循环（可随时打断）
                    // finishSound：喝完后播放 cola_done（收尾音，服务端广播、附近可闻）
                    ModSounds.FOOD_COLA, ModSounds.FOOD_COLA_DONE,
                    // 喝完：5 秒夜视
                    sp -> sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                            net.minecraft.world.effect.MobEffects.NIGHT_VISION,
                            5 * 20, 0, false, false, false)),
                    "item.cheeserolepack.cola.tooltip"));

    /** 雪碧。 */
    public static final Item SPRITE = register("sprite",
            new DrinkItem(new Item.Properties(), 2, 0.2F,
                    // loopSound：喝的过程中用 cola 音效（与可乐/芬达一致）
                    // finishSound：喝完仍是 xuebi（音量调低到 0.5）
                    ModSounds.FOOD_COLA, ModSounds.FOOD_XUEBI,
                    // 喝完：5 秒速度 II
                    sp -> sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                            net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED,
                            5 * 20, 1, false, false, true)),
                    "item.cheeserolepack.sprite.tooltip").withFinishVolume(0.5F));

    /** 芬达。 */
    public static final Item FANTA = register("fanta",
            new DrinkItem(new Item.Properties(), 2, 0.2F,
                    // 与可乐同一套音效逻辑：
                    // loopSound  = 喝的过程中循环（打断立即停）
                    // finishSound = 喝完播放 cola_done
                    ModSounds.FOOD_COLA, ModSounds.FOOD_COLA_DONE,
                    // 喝完：5 秒缓降
                    sp -> sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                            net.minecraft.world.effect.MobEffects.SLOW_FALLING,
                            5 * 20, 0, false, false, false)),
                    "item.cheeserolepack.fanta.tooltip"));

    /** 炸鸡：6 点饱食度。 */
    public static final Item FRIED_CHICKEN = register("fried_chicken",
            new ShopFoodItem(new Item.Properties().food(meal(6, 0.8F)),
                    null, null,
                    // 吃完：彩带礼花炮音效 + 强制潜行 1 秒 + 击飞身后的玩家
                    sp -> com.cheese.rolepack.content.FoodSoundServer.friedChickenPopper(sp),
                    "item.cheeserolepack.fried_chicken.tooltip"));

    /** 汉堡：10 点饱食度，最顶饱。 */
    public static final Item BURGER = register("burger",
            new ShopFoodItem(new Item.Properties().food(meal(10, 1.0F)),
                    ModSounds.FOOD_BURGER_GET, ModSounds.FOOD_BURGER_EAT,
                    // 吃完：冒一圈爱心粒子（原"1 秒无敌"已移除）
                    sp -> {
                        if (sp.level() instanceof net.minecraft.server.level.ServerLevel level) {
                            level.sendParticles(net.minecraft.core.particles.ParticleTypes.HEART,
                                    sp.getX(), sp.getY() + 1.2D, sp.getZ(),
                                    12, 0.5D, 0.6D, 0.5D, 0.02D);
                        }
                    },
                    "item.cheeserolepack.burger.tooltip"));

    /** 薯条：5 点饱食度。 */
    public static final Item FRIES = register("fries",
            new ShopFoodItem(new Item.Properties().food(meal(5, 0.6F)),
                    null, null,
                    // 吃完：回复 10 点 SAN（SRE 的 mood 是 0~1 的浮点，任务奖励 MOOD_GAIN = 0.5，
                    // 所以 10 点 = 满条的 0.10）
                    sp -> {
                        try {
                            io.wifi.starrailexpress.cca.SREPlayerMoodComponent.KEY.get(sp)
                                    .addMood(FRIES_MOOD_RESTORE);
                        } catch (Throwable ignored) {
                            // 没有心情组件时忽略
                        }
                    },
                    "item.cheeserolepack.fries.tooltip"));

    /** 正餐食物属性。 */
    private static FoodProperties meal(int nutrition, float saturation) {
        return new FoodProperties.Builder()
                .nutrition(nutrition)
                .saturationModifier(saturation)
                .build();
    }

    private static Item register(String path, Item item) {
        ResourceLocation id = CheeseRolePack.id(path);
        return Registry.register(BuiltInRegistries.ITEM, id, item);
    }

    /** 空方法：仅用于确保本类被类加载，从而执行上面的静态注册。 */
    public static void register() {
        // 触发类加载
        allowDroppingShopFood();
    }

    /**
     * 把商店食物/饮料加入 SRE 的<b>掉落白名单</b>。
     *
     * <p>根本原因：SRE 用 {@code ServerDropManager#onDrop} / 客户端 {@code KeyBindingMixin}
     * 统一管控"能不能丢"，默认<b>一律不允许</b>，只有满足以下之一才放行：</p>
     * <ul>
     *   <li>物品实现了 {@code DropAndClearItem}；</li>
     *   <li>物品注册 id 在 {@link io.wifi.starrailexpress.rules.DropRules#canDropItem} 里；</li>
     *   <li>{@link io.wifi.starrailexpress.rules.DropRules#canDrop} 里有谓词返回 true。</li>
     * </ul>
     *
     * <p>之前我们只删掉了自己写的"禁止丢弃"混入，但 SRE 这层默认拦截依然生效，
     * 所以按 Q 仍然丢不出去。这里把 6 种食物的 id 加进白名单即可。</p>
     *
     * <p>主入口在客户端与服务端都会执行，所以两端名单一致。</p>
     */
    private static void allowDroppingShopFood() {
        try {
            var list = io.wifi.starrailexpress.rules.DropRules.canDropItem;
            String[] paths = {"cola", "sprite", "fanta", "fried_chicken", "burger", "fries"};
            for (String path : paths) {
                String id = CheeseRolePack.id(path).toString();
                if (!list.contains(id)) {
                    list.add(id);
                }
            }
            CheeseRolePack.LOGGER.info("[食物] 已允许丢弃：{}", list);
        } catch (Throwable t) {
            CheeseRolePack.LOGGER.warn("[食物] 注册掉落白名单失败（不影响其它功能）", t);
        }
    }
}
