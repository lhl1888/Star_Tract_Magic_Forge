package com.startractmagic.core;

import java.util.function.DoubleSupplier;

/**
 * 突破考验的纯逻辑状态机（不含任何 Minecraft 依赖，服务端和自检脚本共用）。
 *
 * 流程：
 * - 进界面时指针停在中间，绿框已经摇好但不动；
 * - start() 后指针开始匀速往复，每 tick 由 tick() 推进；
 * - press() 判定一次"按空格"：指针在绿框内 → 命中，绿框换位置并变窄；不在 → 失误；
 * - 命中 HITS_REQUIRED 次算成功，失误 MAX_MISSES 次算失败。
 */
public class BreakthroughSession {

    /** 一次按键判定的结果 */
    public enum PressResult {
        /** 还没开始 / 已经结束 / 处于按键冷却，这次按下不算数 */
        IGNORED,
        /** 命中 */
        HIT,
        /** 失误（指针不在绿框里） */
        MISS,
        /** 第 7 次命中，突破成功 */
        SUCCESS,
        /** 失误次数用完，突破失败 */
        FAIL
    }

    /** 这局是怎么结束的 */
    public enum EndReason {
        NONE,
        SUCCESS,
        MISS_LIMIT,
        /** 一直没按键，自动结束（不算失败、不进冷却） */
        IDLE_TIMEOUT
    }

    private final int stageIndex;
    private final int tier;
    private final double speed;
    private final DoubleSupplier random01;
    private final Thermometer thermometer;

    /** 最近几次的指针位置，用于判定容错 */
    private final double[] recent = new double[BreakthroughConfig.HIT_TOLERANCE_TICKS + 1];
    private int recentIndex;

    private double zoneLow;
    private double zoneHigh;

    private int hits;
    private int misses;
    private int pressLock;
    private int idleTicks;

    private boolean started;
    private boolean finished;
    private boolean success;
    private EndReason endReason = EndReason.NONE;

    /**
     * @param stageIndex 当前境界序号（决定指针速度）
     * @param tier       魔法阶数（一/二/三阶，同境界内越高越快；升大境界时传 1）
     * @param random01   返回 [0,1) 随机数的函数，由调用方提供（服务端用玩家随机源）
     */
    public BreakthroughSession(int stageIndex, int tier, DoubleSupplier random01) {
        this.stageIndex = stageIndex;
        this.tier = Math.max(1, Math.min(3, tier));
        this.random01 = random01;
        this.speed = BreakthroughConfig.pointerSpeed(stageIndex, this.tier);
        this.thermometer = new Thermometer(
                BreakthroughConfig.POINTER_START, 1, this.speed);

        // 先摇第一段的绿框
        this.zoneLow = 0.0D;
        this.zoneHigh = 0.0D;
        rollZone(0);

        java.util.Arrays.fill(recent, -1.0D);
        recent[0] = thermometer.getPosition();
    }

    /** 玩家按了任意键：指针开始动 */
    public void start() {
        if (started || finished) {
            return;
        }

        started = true;
        idleTicks = 0;
    }

    /** 每 tick 推进一次 */
    public void tick() {
        if (finished) {
            return;
        }

        // 还没开始：只数等待时间
        if (!started) {
            idleTicks++;

            if (idleTicks >= BreakthroughConfig.IDLE_CANCEL_TICKS) {
                finished = true;
                success = false;
                endReason = EndReason.IDLE_TIMEOUT;
            }

            return;
        }

        if (pressLock > 0) {
            pressLock--;
        }

        thermometer.step();
        pushRecent(thermometer.getPosition());
    }

    /** 玩家按了空格：判定一次 */
    public PressResult press() {
        if (!started || finished) {
            return PressResult.IGNORED;
        }

        // 按键冷却中，直接忽略（防止一路狂按）
        if (pressLock > 0) {
            return PressResult.IGNORED;
        }

        pressLock = BreakthroughConfig.PRESS_LOCK_TICKS;

        boolean hit = false;
        for (double position : recent) {
            if (position >= 0.0D && position >= zoneLow && position <= zoneHigh) {
                hit = true;
                break;
            }
        }

        if (hit) {
            hits++;

            if (hits >= BreakthroughConfig.HITS_REQUIRED) {
                finished = true;
                success = true;
                endReason = EndReason.SUCCESS;
                return PressResult.SUCCESS;
            }

            // 命中之后：绿框换个位置并变窄
            rollZone(hits);
            return PressResult.HIT;
        }

        misses++;

        if (misses >= BreakthroughConfig.MAX_MISSES) {
            finished = true;
            success = false;
            endReason = EndReason.MISS_LIMIT;
            return PressResult.FAIL;
        }

        return PressResult.MISS;
    }

    /**
     * 摇一个新的绿框。
     *
     * @param hitIndex 第几次命中后摇（0 表示开局那次）
     */
    private void rollZone(int hitIndex) {
        double height = BreakthroughConfig.zoneHeightForHit(hitIndex);
        double minLow = BreakthroughConfig.ZONE_MARGIN;
        double maxLow = 1.0D - BreakthroughConfig.ZONE_MARGIN - height;

        if (maxLow <= minLow) {
            maxLow = minLow;
        }

        double low = minLow;
        double oldLow = hitIndex == 0 ? -1.0D : zoneLow;

        for (int attempt = 0; attempt < 24; attempt++) {
            low = minLow + random01.getAsDouble() * (maxLow - minLow);

            // 换位置要明显：和上一段至少分开半个绿框
            boolean moved = hitIndex == 0
                    || Math.abs(low - oldLow) >= Math.max(0.06D, height * 0.5D);

            // 开局那段别盖住指针的起始位置，避免"一按就中"
            boolean awayFromStart = hitIndex != 0
                    || BreakthroughConfig.POINTER_START < low - 0.04D
                    || BreakthroughConfig.POINTER_START > low + height + 0.04D;

            if (moved && awayFromStart) {
                break;
            }
        }

        this.zoneLow = low;
        this.zoneHigh = low + height;
    }

    private void pushRecent(double position) {
        // 环形覆盖：最旧的一格被最新位置挤掉，未填过的格子留着 -1 当哨兵
        recentIndex = (recentIndex + 1) % recent.length;
        recent[recentIndex] = position;
    }

    // ------------------------------------------------------------------
    // 读取状态（界面和网络包都用这些）
    // ------------------------------------------------------------------

    public boolean isStarted() {
        return started;
    }

    public boolean isFinished() {
        return finished;
    }

    public boolean isSuccess() {
        return success;
    }

    public EndReason getEndReason() {
        return endReason;
    }

    public double getPointer() {
        return thermometer.getPosition();
    }

    public int getPointerDirection() {
        return thermometer.getDirection();
    }

    public double getSpeed() {
        return speed;
    }

    public double getZoneLow() {
        return zoneLow;
    }

    public double getZoneHigh() {
        return zoneHigh;
    }

    public int getHits() {
        return hits;
    }

    public int getMisses() {
        return misses;
    }

    public boolean isInZone() {
        return thermometer.getPosition() >= zoneLow && thermometer.getPosition() <= zoneHigh;
    }
}
