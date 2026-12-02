package com.cheese.rolepack.role;

import io.wifi.starrailexpress.api.data.RoleDataContext;
import io.wifi.starrailexpress.api.impl.SimpleRoleData;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;

import java.util.HashSet;
import java.util.Set;

/**
 * 「肥宅」的职业数据。
 *
 * <p>记录三类状态：</p>
 * <ul>
 *   <li><b>吃喝次数</b>（{@code eatDrinkCount}）：完成 EAT / DRINK 任务的总次数，
 *       达到 {@link OtakuRole#SKILL_UNLOCK_EAT_DRINK} 解锁技能「肉蛋葱鸡」；</li>
 *   <li><b>锻炼次数</b>（{@code exerciseDone}）：完成 EXERCISE 任务的次数，
 *       达到 {@link OtakuRole#EXERCISE_TO_CLEAR_SLOW} 后解除永久缓慢；</li>
 *   <li><b>滚动状态</b>：剩余 tick、冷却、速度向量。</li>
 * </ul>
 *
 * <p>数据只在<b>本局内</b>有效，不做 NBT 持久化（重开局重置）。</p>
 */
public class OtakuRoleData extends SimpleRoleData {

    /** 累计完成的吃喝任务次数。 */
    private int eatDrinkCount;

    /** 累计完成的锻炼任务次数。 */
    private int exerciseDone;

    /** 缓慢是否已被锻炼解除。 */
    private boolean slowCleared;

    /** 巨化修饰符是否已经绑定成功（避免每 tick 重复加）。 */
    private boolean giantBound;

    /** 巨化修饰符是否已经被锻炼移除。 */
    private boolean giantRemoved;

    /** 上一 tick 各任务是否「已完成」，用于检测 未完成 → 完成 的跳变。 */
    private boolean eatTaskWasDone;
    private boolean drinkTaskWasDone;
    private boolean exerciseTaskWasDone;

    /** 剩余滚动 tick（>0 表示正在滚）。 */
    private int rollTicks;

    /** 技能冷却剩余 tick。 */
    private int rollCooldown;

    /** 滚动开始时记录的体力值（滚动期间不消耗体力，每 tick 恢复到该值）。 */
    private float rollStamina;

    /**
     * 撞墙反弹后的「转向冷却」tick。
     *
     * <p>反弹后如果立刻又按视线方向加速，会马上把速度推回墙里，弹不远。
     * 所以反弹后若干 tick 内只保留惯性，不施加转向加速 —— 撞击越快这个时间越长。</p>
     */
    private int bounceGrace;

    /** 客户端上报的移动输入（前后）与时效。 */
    private float rollInputForward;
    private float rollInputStrafe;
    private int rollInputAge = Integer.MAX_VALUE;

    /** 输入多久没更新就当作"没按方向键"。 */
    public static final int INPUT_TIMEOUT_TICKS = 5;

    /** 上一 tick 的竖直速度（用于判断"刚落地"以触发弹跳）。 */
    private double rollLastVy;

    /** 下一次弹跳允许的最大起跳速度（每次弹跳后乘衰减，保证越弹越低）。 */
    private double rollBounceCap = Double.MAX_VALUE;

    /** 技能期间被上了「原版冷却」的物品，结束时统一解除。 */
    private final Set<Item> lockedItems = new HashSet<>();

    /** 滚动速度（水平 XZ）。 */
    private double rollVelX;
    private double rollVelZ;

    public OtakuRoleData(RoleDataContext context) {
        super(context);
    }

    public int getEatDrinkCount() {
        return eatDrinkCount;
    }

    public void addEatDrink() {
        this.eatDrinkCount++;
        sync();
    }

    public int getExerciseDone() {
        return exerciseDone;
    }

    public void addExercise() {
        this.exerciseDone++;
        sync();
    }

    public boolean isGiantBound() {
        return giantBound;
    }

    public void setGiantBound(boolean giantBound) {
        this.giantBound = giantBound;
    }

    public boolean isGiantRemoved() {
        return giantRemoved;
    }

    public void setGiantRemoved(boolean giantRemoved) {
        this.giantRemoved = giantRemoved;
    }

    public boolean isSlowCleared() {
        return slowCleared;
    }

    public void setSlowCleared(boolean slowCleared) {
        this.slowCleared = slowCleared;
    }

    public boolean isEatTaskWasDone() {
        return eatTaskWasDone;
    }

    public void setEatTaskWasDone(boolean v) {
        this.eatTaskWasDone = v;
    }

    public boolean isDrinkTaskWasDone() {
        return drinkTaskWasDone;
    }

    public void setDrinkTaskWasDone(boolean v) {
        this.drinkTaskWasDone = v;
    }

    public boolean isExerciseTaskWasDone() {
        return exerciseTaskWasDone;
    }

    public void setExerciseTaskWasDone(boolean v) {
        this.exerciseTaskWasDone = v;
    }

    public boolean isRolling() {
        return rollTicks > 0;
    }

    public int getRollTicks() {
        return rollTicks;
    }

    public void setRollTicks(int ticks) {
        this.rollTicks = Math.max(0, ticks);
    }

    public int getRollCooldown() {
        return rollCooldown;
    }

    public void setRollCooldown(int ticks) {
        this.rollCooldown = Math.max(0, ticks);
    }

    public void tickCooldown() {
        if (rollCooldown > 0) {
            rollCooldown--;
        }
    }

    public void setRollInput(float forward, float strafe) {
        this.rollInputForward = forward;
        this.rollInputStrafe = strafe;
        this.rollInputAge = 0;
    }

    /** 取当前有效的输入前后值（过期返回 0）。 */
    public float getRollInputForward() {
        return rollInputAge <= INPUT_TIMEOUT_TICKS ? rollInputForward : 0.0F;
    }

    /** 取当前有效的输入左右值（过期返回 0）。 */
    public float getRollInputStrafe() {
        return rollInputAge <= INPUT_TIMEOUT_TICKS ? rollInputStrafe : 0.0F;
    }

    /** 每 tick 让输入"变旧"。 */
    public void tickRollInputAge() {
        if (rollInputAge < Integer.MAX_VALUE) {
            rollInputAge++;
        }
    }

    public double getRollLastVy() {
        return rollLastVy;
    }

    public void setRollLastVy(double rollLastVy) {
        this.rollLastVy = rollLastVy;
    }

    public double getRollBounceCap() {
        return rollBounceCap;
    }

    public void setRollBounceCap(double rollBounceCap) {
        this.rollBounceCap = rollBounceCap;
    }

    public Set<Item> getLockedItems() {
        return lockedItems;
    }

    public int getBounceGrace() {
        return bounceGrace;
    }

    public void setBounceGrace(int ticks) {
        this.bounceGrace = Math.max(0, ticks);
    }

    public void tickBounceGrace() {
        if (bounceGrace > 0) {
            bounceGrace--;
        }
    }

    public float getRollStamina() {
        return rollStamina;
    }

    public void setRollStamina(float stamina) {
        this.rollStamina = stamina;
    }

    public double getRollVelX() {
        return rollVelX;
    }

    public double getRollVelZ() {
        return rollVelZ;
    }

    public void setRollVelocity(double x, double z) {
        this.rollVelX = x;
        this.rollVelZ = z;
    }

    // ======================= 同步到客户端（HUD 用）=======================

    private static final String TAG_EAT_DRINK = "eatDrink";
    private static final String TAG_EXERCISE = "exercise";
    private static final String TAG_SLOW_CLEARED = "slowCleared";
    private static final String TAG_ROLL_TICKS = "rollTicks";
    private static final String TAG_ROLL_COOLDOWN = "rollCooldown";
    private static final String TAG_ROLL_STAMINA = "rollStamina";

    /**
     * 同步给谁：<b>所有玩家</b>。
     *
     * <p>本地玩家要用它画右下角 HUD；其他玩家也需要它来判断"这个人正在滚"，
     * 从而播放滚动动画（{@code OtakuRollAnimationMixin}）。同步频率由
     * {@code OtakuRole.tickPlayer} 控制（每 20 tick 一次 + 状态变化时一次）。</p>
     */
    @Override
    public boolean shouldSyncWith(ServerPlayer player) {
        return true;
    }

    @Override
    public void writeToSyncNbt(CompoundTag tag, HolderLookup.Provider registryLookup) {
        tag.putInt(TAG_EAT_DRINK, this.eatDrinkCount);
        tag.putInt(TAG_EXERCISE, this.exerciseDone);
        tag.putBoolean(TAG_SLOW_CLEARED, this.slowCleared);
        tag.putInt(TAG_ROLL_TICKS, this.rollTicks);
        tag.putInt(TAG_ROLL_COOLDOWN, this.rollCooldown);
        tag.putFloat(TAG_ROLL_STAMINA, this.rollStamina);
    }

    @Override
    public void readFromSyncNbt(CompoundTag tag, HolderLookup.Provider registryLookup) {
        this.eatDrinkCount = tag.getInt(TAG_EAT_DRINK);
        this.exerciseDone = tag.getInt(TAG_EXERCISE);
        this.slowCleared = tag.getBoolean(TAG_SLOW_CLEARED);
        this.rollTicks = tag.getInt(TAG_ROLL_TICKS);
        this.rollCooldown = tag.getInt(TAG_ROLL_COOLDOWN);
        this.rollStamina = tag.getFloat(TAG_ROLL_STAMINA);
    }
}
