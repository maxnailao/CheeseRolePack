package com.cheese.rolepack.client;

import com.cheese.rolepack.init.ModItems;
import com.cheese.rolepack.init.ModSounds;
import io.wifi.starrailexpress.api.data.RoleData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * 可乐的饮用音效：<b>为每个正在喝可乐的玩家维护一个可随时停止的循环音</b>。
 *
 * <h2>为什么改成纯客户端</h2>
 * <p>之前是「客户端自己循环 + 服务端每 20 tick 广播一次一次性音效」。服务端广播出去的是
 * <b>普通一次性音效</b>，客户端无法叫停 —— 所以中途取消饮用时，最后一次广播的那个音还在
 * 自己播完，听感就是"没有立刻中断"。</p>
 *
 * <p>现在完全由客户端负责：</p>
 * <ul>
 *   <li>每个客户端每 tick 扫描房间里<b>所有</b>正在用可乐的玩家（原版会把
 *       {@code isUsingItem()} 与使用中的物品同步给其他客户端）；</li>
 *   <li>为每个人建一个 {@code looping=true} 的 3D 音效实例（{@link SoundInstance.Attenuation#LINEAR}，
 *       音量 1.0，与掏刀同一档），<b>别人也能听见</b>；</li>
 *   <li>一旦某人不再使用可乐（松开 / 喝完 / 被换手 / 死亡 / 离开视野），
 *       立即 {@code stop} 那个实例 —— <b>取消饮用是瞬时静音</b>。</li>
 * </ul>
 */
public final class ColaUseSound {

    /** 每个玩家 id -> 该玩家当前的循环音实例。 */
    private static final Map<Integer, SoundInstance> PLAYING = new HashMap<>();

    private ColaUseSound() {
    }

    /** 客户端每 tick 调用。 */
    public static void tick() {
        Minecraft client = Minecraft.getInstance();
        ClientLevel level = client.level;
        if (level == null) {
            stopAll(client);
            return;
        }

        Set<Integer> alive = new HashSet<>();
        for (Player player : level.players()) {
            int id = player.getId();
            boolean drinkingCola = player.isUsingItem() && player.getUseItem().is(ModItems.COLA);
            if (drinkingCola) {
                alive.add(id);
                if (!PLAYING.containsKey(id)) {
                    start(client, player);
                }
            } else {
                stop(client, id);
            }
        }

        // 离开世界 / 死亡的玩家：清掉残留
        for (Integer id : new HashSet<>(PLAYING.keySet())) {
            if (!alive.contains(id)) {
                stop(client, id);
            }
        }
    }

    private static void start(Minecraft client, Player player) {
        try {
            SoundInstance instance = new SimpleSoundInstance(
                    ModSounds.FOOD_COLA.getLocation(),
                    SoundSource.PLAYERS,
                    1.0F, 1.0F,
                    SoundInstance.createUnseededRandom(),
                    true,                                     // 循环
                    0,
                    SoundInstance.Attenuation.LINEAR,         // 3D：距离越远越轻
                    player.getX(), player.getY() + 1.0D, player.getZ(),
                    false);                                   // 世界坐标（非相对）
            client.getSoundManager().play(instance);
            PLAYING.put(player.getId(), instance);
        } catch (Throwable ignored) {
            // 音频引擎不可用时忽略
        }
    }

    private static void stop(Minecraft client, int playerId) {
        SoundInstance instance = PLAYING.remove(playerId);
        if (instance == null) {
            return;
        }
        try {
            client.getSoundManager().stop(instance);
        } catch (Throwable ignored) {
        }
    }

    private static void stopAll(Minecraft client) {
        for (Integer id : new HashSet<>(PLAYING.keySet())) {
            stop(client, id);
        }
    }
}
