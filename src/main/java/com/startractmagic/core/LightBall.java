package com.startractmagic.core;

/**
 * 星子考验里的光球。
 *
 * 运动规则（v0.4：刹不住的车）：
 * 1. 开始前球静止；第一次按方向键后，球立刻获得"最低速度"并一直保持移动；
 * 2. 按住方向键时每 tick 给速度加一个加速度，可以转向、加速，到上限为止；
 * 3. 速度永远不低于最低速度，所以松手也不会停，必须一直操作；
 * 4. 速度方向优先跟随当前输入，避免"反向时卡在零点"；
 * 5. 是否冲出大圈由 {@link #isOutside()} 判断，判定交给上层（出圈直接失败）。
 *
 * 客户端和服务端各自 new 一个，喂同一串输入、同一组参数，
 * 算出来的位置就完全一样；成败以服务端为准。
 */
public class LightBall {

    private double x;
    private double y;
    private double velX;
    private double velY;

    public LightBall() {
        reset();
    }

    /** 回到中心并清空速度 */
    public void reset() {
        this.x = 0;
        this.y = 0;
        this.velX = 0;
        this.velY = 0;
    }

    /**
     * 前进一个 tick。
     *
     * @param inputX   -1 左 / 0 / 1 右
     * @param inputY   -1 上 / 0 / 1 下
     * @param accel    每 tick 的加速度
     * @param maxSpeed 速度上限
     * @param minSpeed 最低速度（球不会比这更慢）
     */
    public void step(double inputX, double inputY, double accel, double maxSpeed, double minSpeed) {
        // 斜向不加速：把输入归一化，保证八个方向手感一致
        double inputLength = Math.sqrt(inputX * inputX + inputY * inputY);

        if (inputLength > 0.0D) {
            if (inputLength > 1.0D) {
                inputX /= inputLength;
                inputY /= inputLength;
            }

            velX += inputX * accel;
            velY += inputY * accel;
        }

        double speed = Math.sqrt(velX * velX + velY * velY);

        // 速度上限
        if (speed > maxSpeed) {
            double scale = maxSpeed / speed;
            velX *= scale;
            velY *= scale;
            speed = maxSpeed;
        }

        // 最低速度：球永远在动
        if (speed < minSpeed) {
            if (inputLength > 0.0D) {
                // 有输入就朝输入方向补齐，避免反向时卡在零点
                velX = inputX * minSpeed;
                velY = inputY * minSpeed;
            } else if (speed > 1.0E-6D) {
                // 没输入就保持原方向，只把速度抬到最低值
                velX = velX / speed * minSpeed;
                velY = velY / speed * minSpeed;
            }
            // 速度为 0 且没有输入：还没开始，保持静止
        }

        x += velX;
        y += velY;
    }

    /** 球心到圆心（安全区中心）的距离 */
    public double getDistance() {
        return Math.sqrt(x * x + y * y);
    }

    /** 是否已经冲出大圈（冲出就失败） */
    public boolean isOutside() {
        return getDistance() > ChallengeConfig.OUTER_RADIUS;
    }

    /** 是否在安全区（绿圈）内 */
    public boolean isInSafeZone() {
        return getDistance() <= ChallengeConfig.SAFE_RADIUS;
    }

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    public double getVelX() {
        return velX;
    }

    public double getVelY() {
        return velY;
    }

    public double getSpeed() {
        return Math.sqrt(velX * velX + velY * velY);
    }
}
