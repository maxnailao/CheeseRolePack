package com.cheese.rolepack.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;

/**
 * 客户端维护的「谁在翻滚」状态表。
 *
 * <p>数据来源：服务端广播的 {@link com.cheese.rolepack.content.item.RollAnimPayload}。
 * 每个客户端都有一份，所以<b>别人也能看见你在滚</b>。</p>
 *
 * <p>为了容错，每条记录带一个超时（默认 30 秒）：即使"结束"包丢失，
 * 到时间也会自动失效，不会出现某个玩家永远在翻滚的鬼畜画面。</p>
 */
public final class RollAnimState {

    /** 单条记录最长存活 tick（略大于技能 20 秒，用于兜底）。 */
    private static final int TIMEOUT_TICKS = 30 * 20;

    /** 实体 id -> 剩余有效 tick。 */
    private static final Map<Integer, Integer> ACTIVE = new HashMap<>();

    private RollAnimState() {
    }

    /** 收到服务端包：设置/清除某个实体的翻滚状态。 */
    public static void set(int entityId, boolean rolling) {
        if (rolling) {
            ACTIVE.put(entityId, TIMEOUT_TICKS);
        } else {
            ACTIVE.remove(entityId);
        }
    }

    /** 客户端每 tick 调用：递减超时。 */
    public static void tick() {
        if (ACTIVE.isEmpty()) {
            return;
        }
        var iterator = ACTIVE.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            int left = entry.getValue() - 1;
            if (left <= 0) {
                iterator.remove();
            } else {
                entry.setValue(left);
            }
        }
    }

    /** 某个玩家是否正在翻滚（给渲染层用）。 */
    public static boolean isRolling(Player player) {
        return player != null && ACTIVE.containsKey(player.getId());
    }

    /** 主动清空（断开连接/切换世界）。 */
    public static void clear() {
        ACTIVE.clear();
    }

    /** 玩家离开世界时清理（避免 id 复用导致误判）。 */
    public static void clearIfAbsent() {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) {
            ACTIVE.clear();
            return;
        }
        // 实体 id 复用概率极低，这里只在完全没有玩家时整体清空
        if (client.level.players().isEmpty()) {
            ACTIVE.clear();
        }
    }
}
