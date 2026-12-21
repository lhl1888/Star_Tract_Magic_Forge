package com.startractmagic.core;

/**
 * 突破考验里的"指针"。
 *
 * 位置用 0~1 表示：0 = 柱底，1 = 柱顶。
 * 每 tick 按固定速度往一个方向走，撞到顶点/底点就反弹回来（速度不变，只改方向）。
 * 速度在整局里固定，不加速、不减速 —— 难度靠"绿框变窄"和"境界越高速度越快"来体现。
 *
 * 纯 Java，没有任何 Minecraft 依赖，方便直接跑自检。
 */
public class Thermometer {

    private double position;
    private int direction;
    private final double speed;

    public Thermometer(double startPosition, int direction, double speed) {
        this.position = clamp(startPosition);
        this.direction = direction >= 0 ? 1 : -1;
        this.speed = Math.abs(speed);
    }

    /** 前进一个 tick，撞到两端就反弹 */
    public void step() {
        position += direction * speed;

        // 越界就镜像折回来，方向取反（这样速度大小保持不变）
        if (position > 1.0D) {
            position = 2.0D - position;
            direction = -1;
        } else if (position < 0.0D) {
            position = -position;
            direction = 1;
        }

        position = clamp(position);
    }

    /** 指针是否落在绿框 [low, high] 内 */
    public boolean isInZone(double low, double high) {
        return position >= low && position <= high;
    }

    public double getPosition() {
        return position;
    }

    public int getDirection() {
        return direction;
    }

    public double getSpeed() {
        return speed;
    }

    private static double clamp(double value) {
        if (value < 0.0D) {
            return 0.0D;
        }

        return Math.min(value, 1.0D);
    }
}
