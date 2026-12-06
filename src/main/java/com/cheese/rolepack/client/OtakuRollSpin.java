package com.cheese.rolepack.client;

import com.cheese.rolepack.role.OtakuRoleData;
import io.wifi.starrailexpress.api.data.RoleData;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import org.joml.Quaternionf;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 翻滚的<b>全角度旋转</b>累加器（像球一样，往哪滚就往哪转）。
 *
 * <h2>物理依据：纯滚动不打滑</h2>
 * <p>球心速度 {@code v = (vx, 0, vz)}、接触点在球心下方 R 处，
 * 由 {@code v = ω × (0,-R,0)} 可解出角速度方向：</p>
 * <pre>
 * ω ∝ (-vz, 0, vx)      // 与速度垂直的水平轴，符号决定"往前滚"而不是"往后滚"
 * Δθ = |v| * DEGREES_PER_BLOCK
 * </pre>
 *
 * <h2>为什么在 tick 里累加</h2>
 * <p>{@code setupRotations} 每帧调用，按帧累加会让转速随帧率变化。
 * 所以这里每 tick 累加一个<b>世界坐标系</b>下的四元数；渲染时再由
 * {@code OtakuRollAnimationMixin} 把它换算到模型所在的局部坐标系。</p>
 */
public final class OtakuRollSpin {

    /**
     * 每移动 1 格转多少度（≈ 球半径 {@code 180/(π*100)} ≈ 0.57 格）。
     */
    public static final double DEGREES_PER_BLOCK = 100.0D;

    /**
     * 旋转方向系数（一般保持 1，只在需要整体反向时改成 -1）。
     */
    public static final double AXIS_SIGN = 1.0D;

    /** 实体 id -> 世界坐标系下的累计旋转。 */
    private static final Map<Integer, Quaternionf> ROTATIONS = new ConcurrentHashMap<>();

    /** 实体 id -> 累计转过的总角度（度），仅供起伏相位使用。 */
    private static final Map<Integer, Float> TOTAL_DEGREES = new ConcurrentHashMap<>();

    private OtakuRollSpin() {
    }

    /** 客户端每 tick 调用：按本 tick 的位移与方向累加旋转。 */
    public static void tick() {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) {
            ROTATIONS.clear();
            TOTAL_DEGREES.clear();
            return;
        }
        for (Player player : client.level.players()) {
            int id = player.getId();
            if (!isRolling(player)) {
                ROTATIONS.remove(id);
                TOTAL_DEGREES.remove(id);
                continue;
            }
            double vx = player.getDeltaMovement().x;
            double vz = player.getDeltaMovement().z;
            double speed = Math.sqrt(vx * vx + vz * vz);
            if (speed < 1.0E-4D) {
                continue;   // 没移动就不转
            }

            // 纯滚动不打滑：接触点速度为零 => v_center = -(ω × r_contact)，r_contact = (0,-R,0)
            // 展开后 ω ∝ (vz, 0, -vx)。
            //  验证：v = +Z 时 ω = +X，绕 +X 正向转会让"球顶"朝 +Z 倒 —— 正是向前滚。
            double ax = AXIS_SIGN * (vz / speed);
            double az = AXIS_SIGN * (-vx / speed);

            float deltaDeg = (float) (speed * DEGREES_PER_BLOCK);
            float deltaRad = (float) Math.toRadians(deltaDeg);

            Quaternionf rot = ROTATIONS.computeIfAbsent(id, k -> new Quaternionf());
            // 世界轴：左乘 R_total = R_new · R_old
            rot.premul(new Quaternionf().rotateAxis(deltaRad, (float) ax, 0.0F, (float) az));

            float total = TOTAL_DEGREES.getOrDefault(id, 0.0F) + deltaDeg;
            TOTAL_DEGREES.put(id, total % 360.0F);
        }
    }

    /** 取某个玩家累计的<b>世界坐标系</b>旋转（没有时返回单位四元数）。 */
    public static Quaternionf getRotation(Player player) {
        Quaternionf rot = ROTATIONS.get(player.getId());
        return rot == null ? new Quaternionf() : rot;
    }

    /** 取某个玩家累计转过的总角度（度），用于起伏相位。 */
    public static float getTotalDegrees(Player player) {
        return TOTAL_DEGREES.getOrDefault(player.getId(), 0.0F);
    }

    /** 断开连接/退服时清空客户端旋转缓存。 */
    public static void clear() {
        ROTATIONS.clear();
        TOTAL_DEGREES.clear();
    }

    /** 是否正在翻滚（读同步过来的职业数据）。 */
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
