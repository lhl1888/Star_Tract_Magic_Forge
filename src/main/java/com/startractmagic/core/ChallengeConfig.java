package com.startractmagic.core;

/**
 * 星子点亮小游戏的共用参数。
 *
 * 客户端和服务端都用这一份常量，保证两边的光球运动完全一致
 * （服务端判定成败，客户端只负责画面）。
 *
 * 手感设计（v0.4）：
 * - 进界面球停在圆心，按第一个方向键才开始计时；
 * - 一旦开始，球就"刹不住"：速度永远不会低于最低速度，一直保持移动；
 * - 按方向键给加速度，可以转向、加速，速度有上限；
 * - 球碰到大圈边缘 = 立即失败（不是弹回来），所以必须一直操作；
 * - 撑满 10 秒且结束时球在绿圈内 = 成功。
 *
 * 已凝练的星子越多，加速度、速度上限、最低速度都越高，越难控。
 */
public final class ChallengeConfig {

    /** 考验时长：10 秒 = 200 tick（从玩家第一次按方向键开始算） */
    public static final int DURATION_TICKS = 200;

    /** 危险区外圈半径（碰到就是失败） */
    public static final double OUTER_RADIUS = 100.0D;

    /** 安全区半径（结束时球要在这个范围内） */
    public static final double SAFE_RADIUS = 28.0D;

    /** 起步加速度：一颗星子都没有时，每 tick 给速度加多少 */
    public static final double BASE_ACCEL = 0.24D;

    /** 每多凝练一颗星子，加速度增加多少 */
    public static final double ACCEL_PER_STAR = 0.06D;

    /** 起步最大速度（0 星子时） */
    public static final double BASE_MAX_SPEED = 3.0D;

    /** 每多凝练一颗星子，速度上限增加多少（7 星时约 5.4） */
    public static final double MAX_SPEED_PER_STAR = 0.34D;

    /** 最低速度：球永远不会停下，0 星子时也有这么快 */
    public static final double BASE_MIN_SPEED = 1.15D;

    /** 每多凝练一颗星子，最低速度增加多少（7 星时约 2.0） */
    public static final double MIN_SPEED_PER_STAR = 0.12D;

    /** 进界面后一直不按方向键，最多等 20 秒，超时自动取消（不扣魔能） */
    public static final int WAIT_INPUT_TIMEOUT_TICKS = 400;

    /** 离边缘只剩这么多时，动作栏开始报警 */
    public static final double EDGE_WARNING_DISTANCE = 25.0D;

    private ChallengeConfig() {
    }

    /**
     * 当前难度对应的加速度。
     *
     * @param stars 本境界已凝练的星子数
     */
    public static double accelFor(int stars) {
        return BASE_ACCEL + Math.max(0, stars) * ACCEL_PER_STAR;
    }

    /**
     * 当前难度对应的速度上限。
     *
     * @param stars 本境界已凝练的星子数
     */
    public static double maxSpeedFor(int stars) {
        return BASE_MAX_SPEED + Math.max(0, stars) * MAX_SPEED_PER_STAR;
    }

    /**
     * 当前难度对应的最低速度（漂移速度，球不会低于它）。
     *
     * @param stars 本境界已凝练的星子数
     */
    public static double minSpeedFor(int stars) {
        return BASE_MIN_SPEED + Math.max(0, stars) * MIN_SPEED_PER_STAR;
    }
}
