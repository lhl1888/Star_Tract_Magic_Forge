package com.startractmagic;

/**
 * 魔能凝练状态。
 *
 * 右键星尘 5 秒，期间每秒获得 4 点魔能，结束时把剩余的一次性补齐。
 */
public class MagicCondensation {

    private int remainingTicks;
    private final int totalEnergy;
    private int accumulatedEnergy;

    public MagicCondensation(int remainingTicks, int totalEnergy) {
        this.remainingTicks = remainingTicks;
        this.totalEnergy = totalEnergy;
        this.accumulatedEnergy = 0;
    }

    public int getRemainingTicks() {
        return remainingTicks;
    }

    public void decrease() {
        if (remainingTicks > 0) {
            remainingTicks--;
        }
    }

    public int getTotalEnergy() {
        return totalEnergy;
    }

    public int getAccumulatedEnergy() {
        return accumulatedEnergy;
    }

    public void addAccumulatedEnergy(int amount) {
        accumulatedEnergy += amount;
    }

    public int getRemainingEnergy() {
        return Math.max(0, totalEnergy - accumulatedEnergy);
    }
}
