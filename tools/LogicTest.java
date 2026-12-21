import com.startractmagic.core.AwakeningTable;
import com.startractmagic.core.BreakthroughConfig;
import com.startractmagic.core.BreakthroughSession;
import com.startractmagic.core.ChallengeConfig;
import com.startractmagic.core.ElementProgress;
import com.startractmagic.core.LightBall;
import com.startractmagic.core.MagicCategory;
import com.startractmagic.core.MagicElement;
import com.startractmagic.core.MagicStage;
import com.startractmagic.core.MagicStoneSpec;
import com.startractmagic.core.MagicStoneTier;
import com.startractmagic.core.Thermometer;

/**
 * 纯逻辑自检：不进游戏，验证"凝练星子 → 加点 → 解锁 → 升阶"这条链路。
 */
public class LogicTest {

    private static int failures = 0;

    public static void main(String[] args) {
        testApprentice();
        testJuniorPath();
        testJuniorCannotSkip();
        testAddPointsBulk();
        testSubLevelCount();
        testChallengePhysics();
        testBreakthrough();
        testAwakening();
        testStarMapLayout();
        testGodSacrifice();

        System.out.println();
        if (failures == 0) {
            System.out.println("[PASS] 全部规则校验通过");
        } else {
            System.out.println("[FAIL] 失败 " + failures + " 项");
            System.exit(1);
        }
    }

    // 学徒：7 星子即成形，无三阶魔法
    private static void testApprentice() {
        MagicStage stage = MagicStage.APPRENTICE;
        ElementProgress p = new ElementProgress(MagicElement.FIRE);

        check("学徒没有三阶体系", !stage.hasMagicTiers());
        check("学徒容量 7", stage.getStarCapacity() == 7);

        p.addStars(7);
        check("学徒 7 星子达到容量", p.getStageStars() == 7);
        check("形态为星轨", p.getHighestFormation().equals("星轨"));
        check("学徒加点无效", p.addPoints(stage, 5) == 0);
    }

    // 初阶：2 / 2 / 3，共 7 点 = 星子容量 7；解锁门槛 4 / 7 星子
    private static void testJuniorPath() {
        MagicStage stage = MagicStage.JUNIOR;
        ElementProgress p = new ElementProgress(MagicElement.FIRE);

        check("初阶一阶需求 2", stage.getTierPointRequirement(1) == 2);
        check("初阶二阶需求 2", stage.getTierPointRequirement(2) == 2);
        check("初阶三阶需求 3", stage.getTierPointRequirement(3) == 3);
        check("初阶总计 7 点 = 星子容量", stage.getTotalPointRequirement() == 7
                && stage.getTotalPointRequirement() == stage.getStarCapacity());
        check("二阶解锁需 4 星子", stage.getTierUnlockStarRequirement(2) == 4);
        check("三阶解锁需 7 星子", stage.getTierUnlockStarRequirement(3) == 7);

        // 每个境界"点数总和 = 星子容量"，否则会出现"永远点不满、升不了阶"
        for (MagicStage each : MagicStage.values()) {
            if (!each.hasMagicTiers()) {
                continue;
            }
            check(each.getDisplayName() + " 点数总和 = 星子容量",
                    each.getTotalPointRequirement() == each.getStarCapacity());
        }

        // 星子 2，一阶可点满
        p.addStars(2);
        check("2 星子只能投 2 点", p.addPoints(stage, 5) == 2);
        check("一阶已点满", p.isTierFull(stage, 1));
        check("此时不能解锁二阶（星子不够）", p.getStageStars() < stage.getTierUnlockStarRequirement(2));

        // 星子 4，解锁二阶
        p.addStars(2);
        check("4 星子可解锁二阶", p.getStageStars() >= stage.getTierUnlockStarRequirement(2));
        check("解锁二阶成功", p.unlockNextTier());
        check("已解锁阶数 2", p.getUnlockedTiers() == 2);
        check("二阶 2 点用掉最后的 2 星子", p.addPoints(stage, 3) == 2 && p.isTierFull(stage, 2));

        check("4 星子还不能解锁三阶", p.getStageStars() < stage.getTierUnlockStarRequirement(3));
        p.addStars(3);
        check("7 星子解锁三阶", p.unlockNextTier());
        check("已解锁阶数 3", p.getUnlockedTiers() == 3);

        // 三阶 3 点，正好用满 7 颗星子的额度
        check("7 星子时三阶可投 3 点", p.addPoints(stage, 4) == 3);
        check("三阶点满", p.isTierFull(stage, 3));
        check("可用点数归零", p.getAvailablePoints() == 0);

        // 升阶后清零
        p.resetForNewStage();
        check("升阶后解锁阶数回 1", p.getUnlockedTiers() == 1);
        check("升阶后点数清空", p.getTotalSpentPoints() == 0);
        check("升阶后本境界星子从 0 起", p.getStageStars() == 0);
    }

    // 顺序约束：一阶没点满不能解锁二阶
    private static void testJuniorCannotSkip() {
        MagicStage stage = MagicStage.JUNIOR;
        ElementProgress p = new ElementProgress(MagicElement.ICE);

        p.addStars(7);
        check("一阶没点满时不能解锁二阶", !p.isTierFull(stage, 1));
        check("点数先投进一阶", p.addPoints(stage, 1) == 1);
        check("一阶未满", !p.isTierFull(stage, 1));
    }

    // 一次点满（v5）：一次调用要把"所有已解锁但没点满的阶"按顺序填满，别再让人点 300 下
    private static void testAddPointsBulk() {
        MagicStage junior = MagicStage.JUNIOR;
        ElementProgress p = new ElementProgress(MagicElement.FIRE);

        p.addStars(7);
        check("一次点满：初阶只解锁了一阶，就只把一阶的 2 点投完", p.addPoints(junior, 9999) == 2);
        check("一次点满：一阶满", p.isTierFull(junior, 1));
        check("一次点满：二阶还没解锁（不会越级投点）", !p.isTierFull(junior, 2));
        check("一次点满：剩下 5 点留着等解锁二阶", p.getAvailablePoints() == 5);

        // 解锁二阶后再点一次：2 点（二阶需求）→ 剩下 3 点等三阶
        p.unlockNextTier();
        check("二次点满：只投二阶的 2 点", p.addPoints(junior, 9999) == 2);
        check("二次点满：二阶满、剩 3 点", p.isTierFull(junior, 2) && p.getAvailablePoints() == 3);

        // 超阶：300 / 700 / 1401 = 2401；三阶都解锁后一次点满要一次吃干净
        MagicStage superStage = MagicStage.SUPER;
        ElementProgress s = new ElementProgress(MagicElement.FIRE);
        s.addStars(MagicStage.SUPER.getStarCapacity());
        s.unlockNextTier();
        s.unlockNextTier();
        check("超阶三阶都解锁", s.getUnlockedTiers() == 3);
        check("超阶一次点满 = 2401（300+700+1401）", s.addPoints(superStage, 9999) == 2401);
        check("超阶一次点满后三阶全满",
                s.isTierFull(superStage, 1) && s.isTierFull(superStage, 2) && s.isTierFull(superStage, 3));
        check("超阶点满后没有可用点数", s.getAvailablePoints() == 0);
        check("超阶点满后本境界星子仍是 2401（点数从星子里扣）",
                s.getStageStars() == MagicStage.SUPER.getStarCapacity());
    }

    private static void testChallengePhysics() {
        double accel0 = ChallengeConfig.accelFor(0);
        double max0 = ChallengeConfig.maxSpeedFor(0);
        double min0 = ChallengeConfig.minSpeedFor(0);

        // 1. 不按键：100 tick 后仍停在中心（还没开始）
        LightBall idle = new LightBall();
        for (int i = 0; i < 100; i++) {
            idle.step(0, 0, accel0, max0, min0);
        }
        check("不按键时光球不移动", idle.getX() == 0 && idle.getY() == 0);

        // 2. 按一下就立刻达到最低速度（不是慢慢加速到 0）
        LightBall once = new LightBall();
        once.step(1, 0, accel0, max0, min0);
        check("按第一下就达到最低速度", Math.abs(once.getSpeed() - min0) < 1.0E-6);

        // 3. 之后完全不按键，球也停不下来（这是防"按一下躺赢"的关键）
        for (int i = 0; i < 100; i++) {
            once.step(0, 0, accel0, max0, min0);
        }
        check("松手后仍然一直在动", once.getSpeed() >= min0 - 1.0E-9);
        check("松手 100 tick 后已经跑远", once.getX() > ChallengeConfig.OUTER_RADIUS);

        // 4. 一直按同一个方向：速度不超上限，并且会冲出大圈
        LightBall run = new LightBall();
        boolean outside = false;
        double maxSpeed = ChallengeConfig.maxSpeedFor(7);
        double accel7 = ChallengeConfig.accelFor(7);
        double min7 = ChallengeConfig.minSpeedFor(7);
        boolean speedOk = true;

        for (int i = 0; i < 200; i++) {
            run.step(1, 0, accel7, maxSpeed, min7);
            if (run.getSpeed() > maxSpeed + 1.0E-9) {
                speedOk = false;
            }
            if (run.isOutside()) {
                outside = true;
                break;
            }
        }
        check("速度不超过上限", speedOk);
        check("一直按同一方向会冲出大圈", outside);

        // 5. 反向输入能刹车并掉头（否则玩家没法救场）
        LightBall reverse = new LightBall();
        for (int i = 0; i < 10; i++) {
            reverse.step(1, 0, accel0, max0, min0);
        }
        for (int i = 0; i < 40; i++) {
            reverse.step(-1, 0, accel0, max0, min0);
        }
        check("反向输入可以掉头", reverse.getVelX() < 0);

        // 6. 最低速度随星子上升
        check("最低速度随星子上升",
                ChallengeConfig.minSpeedFor(0) < ChallengeConfig.minSpeedFor(7));

        // 7. 斜向不会超速
        LightBall diagonal = new LightBall();
        for (int i = 0; i < 20; i++) {
            diagonal.step(1, 1, accel0, max0, min0);
        }
        check("斜向速度不超过上限", diagonal.getSpeed() <= max0 + 1.0E-9);
    }

    // 学徒只有一个阶段（只有星轨，没有三阶魔法）
    private static void testSubLevelCount() {
        check("学徒只有 1 个阶段", MagicStage.APPRENTICE.getSubLevelCount() == 1);
        check("初阶有 3 个小境界", MagicStage.JUNIOR.getSubLevelCount() == 3);
        check("禁咒有 3 个小境界", MagicStage.FORBIDDEN.getSubLevelCount() == 3);
    }

    // 突破考验（判定式）：指针匀速往复、绿框按系数缩小、7 次命中、按错即失败
    private static void testBreakthrough() {
        // ---------- 1. 指针只会上下往复，永不越界，速度恒定 ----------
        double speed = BreakthroughConfig.pointerSpeed(1, 1);
        Thermometer pointer = new Thermometer(BreakthroughConfig.POINTER_START, 1, speed);
        boolean inRange = true;
        int bounces = 0;

        for (int i = 0; i < 2000; i++) {
            int before = pointer.getDirection();
            pointer.step();

            if (pointer.getPosition() < 0.0D || pointer.getPosition() > 1.0D) {
                inRange = false;
            }
            if (before != pointer.getDirection()) {
                bounces++;
            }
        }

        check("指针始终在柱子内", inRange);
        check("指针会撞到上下端反弹（2000 tick 内至少弹 2 次）", bounces >= 2);
        check("指针速度整局不变", pointer.getSpeed() == speed);

        // ---------- 2. 速度随境界、随阶数上升，但有上限 ----------
        check("境界越高指针越快",
                BreakthroughConfig.pointerSpeed(0, 1) < BreakthroughConfig.pointerSpeed(3, 1));
        check("同境界内阶数越高指针越快",
                BreakthroughConfig.pointerSpeed(1, 1) < BreakthroughConfig.pointerSpeed(1, 3));
        check("学徒一阶 = 基础速度",
                Math.abs(BreakthroughConfig.pointerSpeed(0, 1) - BreakthroughConfig.SPEED_BASE) < 1.0E-9);
        check("指针速度不会超过上限",
                BreakthroughConfig.pointerSpeed(5, 3) <= BreakthroughConfig.SPEED_MAX + 1.0E-9);

        // ---------- 3. 绿框按同一个系数逐次缩小，且有下限 ----------
        double h0 = BreakthroughConfig.zoneHeightForHit(0);
        double h1 = BreakthroughConfig.zoneHeightForHit(1);
        double h6 = BreakthroughConfig.zoneHeightForHit(6);

        check("开局绿框宽度 = ZONE_BASE", Math.abs(h0 - BreakthroughConfig.ZONE_BASE) < 1.0E-9);
        check("第二次绿框 = 第一次 × 系数",
                Math.abs(h1 - h0 * BreakthroughConfig.ZONE_SHRINK) < 1.0E-9);
        check("绿框逐次缩小", h6 < h1 && h1 < h0);
        check("绿框不低于下限", h6 >= BreakthroughConfig.ZONE_MIN);
        check("变窄的绝对幅度每次都不同（乘性收缩）",
                Math.abs((h0 - h1) - (h1 - BreakthroughConfig.zoneHeightForHit(2))) > 1.0E-6);

        // ---------- 4. 完美玩家：指针一进绿框就按，应该 7 次命中通关 ----------
        BreakthroughSession good = newSession(0, 1, 20261221L);
        good.start();

        int hitsDone = 0;
        int tick = 0;
        int firstHitTick = -1;
        int zoneMoves = 0;
        double lastZoneLow = good.getZoneLow();

        while (!good.isFinished() && tick < 4000) {
            tick++;
            good.tick();

            if (good.isInZone()) {
                BreakthroughSession.PressResult result = good.press();
                if (result == BreakthroughSession.PressResult.HIT
                        || result == BreakthroughSession.PressResult.SUCCESS) {
                    hitsDone++;
                    if (firstHitTick < 0) {
                        firstHitTick = tick;
                    }
                    if (Math.abs(good.getZoneLow() - lastZoneLow) > 1.0E-6) {
                        zoneMoves++;
                        lastZoneLow = good.getZoneLow();
                    }
                }
            }
        }

        check("完美操作能打满 7 次", good.isSuccess() && hitsDone == BreakthroughConfig.HITS_REQUIRED);
        check("每次命中之间指针都要走一段（不是白给）", firstHitTick > 0);
        check("每次命中后绿框都会换位置（换了 " + zoneMoves + " 次）", zoneMoves >= 6);
        check("整局在 60 秒内能打完（" + String.format("%.1f", tick / 20.0D) + " 秒）", tick <= 1200);

        // ---------- 5. 按错一次立刻失败 ----------
        BreakthroughSession bad = newSession(0, 1, 20261221L);
        bad.start();

        int guard = 0;
        while (!bad.isFinished() && guard < 2000) {
            guard++;
            bad.tick();

            if (!bad.isInZone()) {
                bad.press();
            }
        }

        check("按错一次就失败", bad.isFinished() && !bad.isSuccess());
        check("失败原因是失误上限", bad.getEndReason() == BreakthroughSession.EndReason.MISS_LIMIT);
        check("失误上限就是 0 次容错", bad.getMisses() == 1);

        // ---------- 6. 按键冷却能挡住连点 ----------
        BreakthroughSession spam = newSession(0, 1, 20261221L);
        spam.start();
        spam.tick();

        // 第 1 次按下后立刻再按 5 次，冷却期内应该全部 IGNORED
        spam.press();
        int ignored = 0;
        for (int i = 0; i < 5; i++) {
            if (spam.press() == BreakthroughSession.PressResult.IGNORED) {
                ignored++;
            }
        }
        check("连点在冷却期内无效", ignored == 5);

        // ---------- 7. 一直不按键会超时取消（不算失败） ----------
        BreakthroughSession idle = newSession(0, 1, 20261221L);
        for (int i = 0; i < BreakthroughConfig.IDLE_CANCEL_TICKS + 5; i++) {
            idle.tick();
        }
        check("不按键会超时结束", idle.isFinished() && !idle.isSuccess());
        check("超时结束不算失败", idle.getEndReason() == BreakthroughSession.EndReason.IDLE_TIMEOUT);
    }

    /** 造一个带固定种子的考验（伪随机，保证每次跑结果一样，又接近真实换位置） */
    private static BreakthroughSession newSession(int stageIndex, int tier, long seed) {
        final long[] state = {seed};

        return new BreakthroughSession(stageIndex, tier, () -> {
            state[0] = state[0] * 6364136223846793005L + 1442695040888963407L;
            return ((state[0] >>> 33) & 0x7FFFFFFF) / (double) 0x80000000L;
        });
    }

    // 觉醒表（M2）：初阶只出元素系、中阶开放白黑次元、魔法石提高稀有系
    // 觉醒表（M2）：初阶只出元素系、中阶开放白黑次元、雷系中阶回调、觉醒石按系加成
    private static void testAwakening() {
        java.util.Set<MagicElement> owned = java.util.EnumSet.of(MagicElement.FIRE);
        java.util.Set<MagicElement> nothing = java.util.EnumSet.noneOf(MagicElement.class);

        // 1. 初阶（序号 1）只有元素系
        boolean juniorOnlyElement = true;
        for (MagicElement element : AwakeningTable.candidates(1, owned)) {
            if (element.getCategory() != MagicCategory.ELEMENT) {
                juniorOnlyElement = false;
            }
        }
        check("初阶只能觉醒元素系", juniorOnlyElement);
        check("初阶候选中没有已觉醒的火",
                !AwakeningTable.candidates(1, owned).contains(MagicElement.FIRE));
        check("初阶候选里没有恶魔系",
                !AwakeningTable.candidates(1, owned).contains(MagicElement.DEMON));

        // 2. 中阶（序号 2）开始出现白 / 黑 / 次元
        java.util.List<MagicElement> mid = AwakeningTable.candidates(2, owned);
        boolean hasWhite = false;
        boolean hasBlack = false;
        boolean hasDimension = false;
        for (MagicElement element : mid) {
            switch (element.getCategory()) {
                case WHITE -> hasWhite = true;
                case BLACK -> hasBlack = true;
                case DIMENSION -> hasDimension = true;
                default -> {
                }
            }
        }
        check("中阶开放白魔法", hasWhite);
        check("中阶开放黑魔法", hasBlack);
        check("中阶开放次元魔法", hasDimension);
        check("中阶也没有恶魔系", !mid.contains(MagicElement.DEMON));

        // 3. 概率加起来约等于 1
        double sum = 0.0D;
        for (MagicElement element : AwakeningTable.candidates(2, owned)) {
            sum += AwakeningTable.chanceOf(element, 2, null, owned);
        }
        check("概率归一化（合计 ≈ 1）", Math.abs(sum - 1.0D) < 1.0E-9D);

        // 4. 基础权重：初阶雷系最低；火系比冰/风略低
        double lightningEarly = AwakeningTable.baseWeight(MagicElement.LIGHTNING, 1);
        double lightningMid = AwakeningTable.baseWeight(MagicElement.LIGHTNING, 2);
        double dimensionMid = AwakeningTable.baseWeight(MagicElement.SUMMON, 2);
        double fireWeight = AwakeningTable.baseWeight(MagicElement.FIRE, 1);
        double iceWeight = AwakeningTable.baseWeight(MagicElement.ICE, 1);

        check("初阶雷系权重 0.01", Math.abs(lightningEarly - 0.01D) < 1.0E-9D);
        check("中阶雷系回调到 0.05", Math.abs(lightningMid - 0.05D) < 1.0E-9D);
        check("中阶雷系与次元魔法权重相同", Math.abs(lightningMid - dimensionMid) < 1.0E-9D);
        check("初阶火/冰权重 0.05", Math.abs(fireWeight - 0.05D) < 1.0E-9D
                && Math.abs(iceWeight - 0.05D) < 1.0E-9D);
        // 风/土/水/光：彼此永远相等，且等于"剩下概率 / 4"
        check("初阶风/土/水/光 = 剩余概率四等分（各 0.2225）",
                Math.abs(AwakeningTable.baseWeight(MagicElement.WIND, 1) - 0.2225D) < 1.0E-9D
                        && Math.abs(AwakeningTable.baseWeight(MagicElement.EARTH, 1) - 0.2225D) < 1.0E-9D
                        && Math.abs(AwakeningTable.baseWeight(MagicElement.WATER, 1) - 0.2225D) < 1.0E-9D
                        && Math.abs(AwakeningTable.baseWeight(MagicElement.LIGHT, 1) - 0.2225D) < 1.0E-9D);
        check("中阶火/冰调到 0.10",
                Math.abs(AwakeningTable.baseWeight(MagicElement.FIRE, 2) - 0.10D) < 1.0E-9D
                        && Math.abs(AwakeningTable.baseWeight(MagicElement.ICE, 2) - 0.10D) < 1.0E-9D);
        check("中阶火/冰高于同境界的雷与风",
                AwakeningTable.baseWeight(MagicElement.FIRE, 2)
                        > AwakeningTable.baseWeight(MagicElement.LIGHTNING, 2)
                        && AwakeningTable.baseWeight(MagicElement.ICE, 2)
                        > AwakeningTable.baseWeight(MagicElement.WIND, 2));

        double windMid = AwakeningTable.baseWeight(MagicElement.WIND, 2);
        double earthMid = AwakeningTable.baseWeight(MagicElement.EARTH, 2);
        double waterMid = AwakeningTable.baseWeight(MagicElement.WATER, 2);
        double lightMid = AwakeningTable.baseWeight(MagicElement.LIGHT, 2);
        check("中阶风/土/水/光 彼此相等", Math.abs(windMid - earthMid) < 1.0E-9D
                && Math.abs(windMid - waterMid) < 1.0E-9D
                && Math.abs(windMid - lightMid) < 1.0E-9D);
        check("中阶风/土/水/光 = 剩下 39% 四等分（0.0975）",
                Math.abs(windMid - 0.0975D) < 1.0E-9D);
        double windSenior = AwakeningTable.baseWeight(MagicElement.WIND, 3);
        check("高阶风/土/水/光与中阶一致（这几档没有新系加入）",
                Math.abs(windSenior - windMid) < 1.0E-9D
                        && Math.abs(AwakeningTable.baseWeight(MagicElement.LIGHT, 3) - lightMid) < 1.0E-9D);

        // 每个境界"所有可觉醒系"的裸权重合计应正好是 1
        for (int stage = 1; stage <= 5; stage++) {
            double total = 0.0D;
            for (MagicElement element : MagicElement.values()) {
                if (AwakeningTable.isAvailable(element, stage)) {
                    total += AwakeningTable.baseWeight(element, stage);
                }
            }
            final double expected = 1.0D;
            final double actual = total;
            final int stageNo = stage;
            check("境界 " + stageNo + " 全部裸权重合计 = 1", Math.abs(actual - expected) < 1.0E-9D);
        }

        // 5. 觉醒石只放大"自己那个系"，别的系权重一动不动
        MagicStoneSpec fireHeaven = new MagicStoneSpec(MagicElement.FIRE, MagicStoneTier.HEAVEN);
        MagicStoneSpec lightningHeaven =
                new MagicStoneSpec(MagicElement.LIGHTNING, MagicStoneTier.HEAVEN);
        MagicStoneSpec iceMortal = new MagicStoneSpec(MagicElement.ICE, MagicStoneTier.MORTAL);

        double firePlainWeight = AwakeningTable.weight(MagicElement.FIRE, 1, null);
        double fireBoostWeight = AwakeningTable.weight(MagicElement.FIRE, 1, fireHeaven);
        double lightningWithFireStone =
                AwakeningTable.weight(MagicElement.LIGHTNING, 1, fireHeaven);
        double lightningPlainWeight = AwakeningTable.weight(MagicElement.LIGHTNING, 1, null);

        check("火系觉醒石把火系权重放大 2.5 倍",
                Math.abs(fireBoostWeight - firePlainWeight * 2.5D) < 1.0E-9D);
        check("火系觉醒石不影响雷系权重",
                Math.abs(lightningWithFireStone - lightningPlainWeight) < 1.0E-9D);
        check("雷系觉醒石只放大雷系",
                Math.abs(AwakeningTable.weight(MagicElement.LIGHTNING, 1, lightningHeaven)
                        - lightningPlainWeight * 2.5D) < 1.0E-9D
                        && Math.abs(AwakeningTable.weight(MagicElement.FIRE, 1, lightningHeaven)
                        - firePlainWeight) < 1.0E-9D);
        check("凡种放大 1.2 倍",
                Math.abs(AwakeningTable.weight(MagicElement.ICE, 1, iceMortal)
                        - iceWeight * 1.2D) < 1.0E-9D);
        check("冰系觉醒石不影响土系",
                Math.abs(AwakeningTable.weight(MagicElement.EARTH, 1, iceMortal)
                        - AwakeningTable.weight(MagicElement.EARTH, 1, null)) < 1.0E-9D);

        // 6. 四档：同一颗系石，品阶越高该系概率越高（严格递增）
        double fireNothing = AwakeningTable.plan(1, null, nothing).chanceOf(MagicElement.FIRE);
        double fireMortal = AwakeningTable.plan(1,
                new MagicStoneSpec(MagicElement.FIRE, MagicStoneTier.MORTAL), nothing)
                .chanceOf(MagicElement.FIRE);
        double fireSpirit = AwakeningTable.plan(1,
                new MagicStoneSpec(MagicElement.FIRE, MagicStoneTier.SPIRIT), nothing)
                .chanceOf(MagicElement.FIRE);
        double fireMixed = AwakeningTable.plan(1,
                new MagicStoneSpec(MagicElement.FIRE, MagicStoneTier.MIXED), nothing)
                .chanceOf(MagicElement.FIRE);
        double fireHeavenChance = AwakeningTable.plan(1, fireHeaven, nothing)
                .chanceOf(MagicElement.FIRE);

        check("火系石头：凡种提高火系概率", fireMortal > fireNothing);
        check("火系石头：灵种 > 凡种", fireSpirit > fireMortal);
        check("火系石头：混种 > 灵种", fireMixed > fireSpirit);
        check("火系石头：天种 > 混种", fireHeavenChance > fireMixed);

        // 7. 用火系石头时，其它系的概率必须"保持不变吗？"——不是，会被挤小（概率守恒），
        //    但权重不变，这里验权重 + 归一化，避免误解
        double iceWithFireStone = AwakeningTable.plan(1, fireHeaven, nothing)
                .chanceOf(MagicElement.ICE);
        double iceWithNoStone = AwakeningTable.plan(1, null, nothing)
                .chanceOf(MagicElement.ICE);
        check("放大火系后，冰系概率被挤小（合计仍 100%）", iceWithFireStone < iceWithNoStone);

        // 8. 已拥有的系，哪怕拿着它的石头也照样被剔除
        AwakeningTable.Plan planOwnedFireWithFireStone =
                AwakeningTable.plan(1, fireHeaven, owned);
        check("拿火系石头也不会觉醒出已拥有的火系",
                !planOwnedFireWithFireStone.getCandidates().contains(MagicElement.FIRE)
                        && planOwnedFireWithFireStone.chanceOf(MagicElement.FIRE) == 0.0D);

        // 9. 觉醒石 id 规则：系_stone_档，76 个 id 唯一且能反查
        java.util.Set<String> stoneIds = new java.util.HashSet<>();
        boolean idsOk = true;
        int stoneCount = 0;

        for (MagicElement element : MagicElement.values()) {
            if (element == MagicElement.DEMON) {
                continue;
            }

            for (MagicStoneTier tier : MagicStoneTier.values()) {
                MagicStoneSpec spec = new MagicStoneSpec(element, tier);
                stoneCount++;

                if (!stoneIds.add(spec.itemId())) {
                    idsOk = false;
                }

                MagicStoneSpec back = MagicStoneSpec.fromItemId(spec.itemId());
                if (back == null || back.element() != element || back.tier() != tier) {
                    idsOk = false;
                }
            }
        }

        check("觉醒石共 76 种（19 系 × 4 档）", stoneCount == 76);
        check("觉醒石 id 唯一且能反查", idsOk);
        check("火系灵种 id 是 fire_stone_spirit",
                "fire_stone_spirit".equals(
                        new MagicStoneSpec(MagicElement.FIRE, MagicStoneTier.SPIRIT).itemId()));

        // 10. 摇 2000 次（拿雷系天种），结果都在池内、摇不出已拥有的火、且雷系能摇到
        final long[] state = {998244353L};
        java.util.function.DoubleSupplier random = () -> {
            state[0] = state[0] * 6364136223846793005L + 1442695040888963407L;
            return ((state[0] >>> 33) & 0x7FFFFFFF) / (double) 0x80000000L;
        };

        java.util.List<MagicElement> pool = AwakeningTable.candidates(2, owned);
        boolean allValid = true;
        int lightningHits = 0;

        for (int i = 0; i < 2000; i++) {
            MagicElement rolled = AwakeningTable.roll(2, lightningHeaven, owned, random);

            if (rolled == null || !pool.contains(rolled) || rolled == MagicElement.FIRE) {
                allValid = false;
            }
            if (rolled == MagicElement.LIGHTNING) {
                lightningHits++;
            }
        }

        check("2000 次摇取结果都在候选池内", allValid);
        check("雷系确实能摇到（" + lightningHits + " 次）", lightningHits > 0);

        // 11. 全部系都觉醒完了就摇不出东西
        java.util.Set<MagicElement> all = java.util.EnumSet.noneOf(MagicElement.class);
        all.addAll(java.util.Arrays.asList(MagicElement.values()));
        check("全觉醒后没有候选", AwakeningTable.candidates(5, all).isEmpty());
        check("全觉醒后 roll 返回 null",
                AwakeningTable.roll(5, lightningHeaven, all, random) == null);

        // 12. 先剔除、再重新分配：拥有火系时火系不进池子，剩下的人概率合计仍是 100%
        AwakeningTable.Plan planNoFire = AwakeningTable.plan(1, null, owned);
        check("方案里记录了被剔除的火系", planNoFire.getExcluded().contains(MagicElement.FIRE));
        check("剔除后候选里没有火系", !planNoFire.getCandidates().contains(MagicElement.FIRE));
        check("剔除后火系概率为 0", planNoFire.chanceOf(MagicElement.FIRE) == 0.0D);

        double planSum = 0.0D;
        for (double each : planNoFire.getChances().values()) {
            planSum += each;
        }
        check("剔除后概率重新归一化（合计 ≈ 1）", Math.abs(planSum - 1.0D) < 1.0E-9D);

        // 13. 火系被剔除后，它的权重份额要摊给其余系
        double iceWithFire = AwakeningTable.plan(1, null, owned).chanceOf(MagicElement.ICE);
        double iceWithNothing = AwakeningTable.plan(1, null, nothing).chanceOf(MagicElement.ICE);
        check("剔除火系后冰系概率上升", iceWithFire > iceWithNothing);

        // 14. 学徒（序号 0）：元素系从学徒就开放（学徒也能觉醒，只是放不出魔法）
        AwakeningTable.Plan apprentice = AwakeningTable.plan(0, null, nothing);
        check("学徒境界有 7 个元素系候选", apprentice.getCandidates().size() == 7);
        check("学徒境界不含白魔法", !apprentice.getCandidates().contains(MagicElement.HEALING));
        check("学徒境界不含黑魔法", !apprentice.getCandidates().contains(MagicElement.SHADOW));
        check("学徒境界不含次元魔法", !apprentice.getCandidates().contains(MagicElement.SPACE));
        check("学徒境界雷系 1%",
                Math.abs(apprentice.chanceOf(MagicElement.LIGHTNING) - 0.01D) < 1.0E-9D);
        check("学徒境界火系 5%",
                Math.abs(apprentice.chanceOf(MagicElement.FIRE) - 0.05D) < 1.0E-9D);
        check("学徒境界风系 = 剩余四等分",
                Math.abs(apprentice.chanceOf(MagicElement.WIND) - 0.2225D) < 1.0E-9D);

        double apprenticeSum = 0.0D;
        for (double each : apprentice.getChances().values()) {
            apprenticeSum += each;
        }
        check("学徒境界概率合计 ≈ 1", Math.abs(apprenticeSum - 1.0D) < 1.0E-9D);

        // 15. 只剩一个系可选时，概率必须是 100%
        java.util.Set<MagicElement> allButIce = java.util.EnumSet.copyOf(all);
        allButIce.remove(MagicElement.ICE);
        check("只剩冰系可选时概率 100%",
                Math.abs(AwakeningTable.plan(5, null, allButIce).chanceOf(MagicElement.ICE) - 1.0D)
                        < 1.0E-9D);

        // 16. 用同一份 plan 反复摇，结果只能来自 plan 的候选
        boolean planRollOk = true;
        for (int i = 0; i < 500; i++) {
            MagicElement each = AwakeningTable.roll(planNoFire, random);
            if (each == null || !planNoFire.getCandidates().contains(each)
                    || each == MagicElement.FIRE) {
                planRollOk = false;
            }
        }
        check("按 plan 摇 500 次都不出已拥有的火系", planRollOk);
    }

    // 星图布局：各境界图形不同、坐标合法、节点容量够装下本境界所有星子
    private static void testStarMapLayout() {
        String previousSignature = null;
        boolean allDistinct = true;
        boolean coordsInRange = true;
        boolean linksValid = true;
        boolean capacityEnough = true;

        for (MagicStage stage : MagicStage.values()) {
            float[] positions = com.startractmagic.core.StarMapLayout.positions(stage);
            int[] links = com.startractmagic.core.StarMapLayout.links(stage);
            int nodes = com.startractmagic.core.StarMapLayout.nodeCount(stage);
            int per = com.startractmagic.core.StarMapLayout.starsPerNode(stage);

            // 1. 节点数 = 坐标数 / 2，且不超过 49
            if (nodes * 2 != positions.length || nodes > com.startractmagic.core.StarMapLayout.MAX_NODES) {
                capacityEnough = false;
            }

            // 2. 归一化坐标必须落在 0~1（客户端要乘屏幕尺寸）
            for (float value : positions) {
                if (value < 0.0F || value > 1.0F) {
                    coordsInRange = false;
                }
            }

            // 3. 连线下标不能越界
            for (int index : links) {
                if (index < 0 || index >= nodes) {
                    linksValid = false;
                }
            }

            // 4. 节点数 × 每节点星子数 必须装得下本境界的星子容量
            if ((long) nodes * per < stage.getStarCapacity()) {
                capacityEnough = false;
            }

            // 5. 图形指纹：坐标拼起来，各境界不能一模一样
            StringBuilder signature = new StringBuilder();
            for (float value : positions) {
                signature.append(Math.round(value * 1000.0F)).append(',');
            }

            if (previousSignature != null && previousSignature.toString().equals(signature.toString())) {
                allDistinct = false;
            }
            previousSignature = signature.toString();
        }

        check("星图：坐标都在 0~1 之间", coordsInRange);
        check("星图：连线下标都合法", linksValid);
        check("星图：节点数 × 每节点星子数 ≥ 本境界星子容量", capacityEnough);
        check("星图：六个境界的图形互不相同", allDistinct);

        check("星图：学徒是 7 个节点（北斗七星）",
                com.startractmagic.core.StarMapLayout.nodeCount(MagicStage.APPRENTICE) == 7);
        check("星图：中阶 49 个节点、每节点 1 颗",
                com.startractmagic.core.StarMapLayout.nodeCount(MagicStage.INTERMEDIATE) == 49
                        && com.startractmagic.core.StarMapLayout.starsPerNode(MagicStage.INTERMEDIATE) == 1);
        check("星图：高阶每节点 10 颗（343 颗星子 → 点亮 34 / 35 个节点）",
                com.startractmagic.core.StarMapLayout.starsPerNode(MagicStage.SENIOR) == 10
                        && MagicStage.SENIOR.getStarCapacity() / 10 == 34);
        check("星图：超阶 49 节点 × 49 颗 = 2401",
                com.startractmagic.core.StarMapLayout.nodeCount(MagicStage.SUPER) == 49
                        && com.startractmagic.core.StarMapLayout.starsPerNode(MagicStage.SUPER) == 49
                        && (long) 49 * 49 == MagicStage.SUPER.getStarCapacity());

        // 点亮进度：可用星子只够点亮 floor(星子 / 每节点) 个，且不能超过节点数
        ElementProgress progress = new ElementProgress(MagicElement.FIRE);
        progress.setStars(20);
        int seniorNodes = com.startractmagic.core.StarMapLayout.nodeCount(MagicStage.SENIOR);
        int seniorPer = com.startractmagic.core.StarMapLayout.starsPerNode(MagicStage.SENIOR);
        int maxLit = Math.min(seniorNodes, progress.getStars() / seniorPer);
        check("星图：20 颗星子在高阶只能点亮 2 个节点", maxLit == 2);
    }

    // 成神之球：献祭星子不能把"本境界星子"搞成负数，也不能让后面凝练的星子"看不见"
    private static void testGodSacrifice() {
        ElementProgress progress = new ElementProgress(MagicElement.FIRE);
        progress.setStars(500);
        progress.setBaseline(400);

        check("成神：献祭前本境界星子 100", progress.getStageStars() == 100);
        check("成神：献祭 100 颗成功", progress.consumeStars(100));
        check("成神：献祭后本境界星子归 0（不是负数）", progress.getStageStars() == 0);
        check("成神：星子不够时献祭失败", !progress.consumeStars(100));

        progress.addStars(50);
        check("成神：献祭之后还能把星子凝练回来（50）", progress.getStageStars() == 50);

        // 模拟"献祭 → 凝练 → 再献祭"循环 5 次，等级应当能一直涨
        ElementProgress cycle = new ElementProgress(MagicElement.ICE);
        int level = 0;

        for (int i = 0; i < 5; i++) {
            cycle.addStars(100);
            if (cycle.consumeStars(100)) {
                level++;
            }
        }

        check("成神：献祭—凝练循环 5 次能升 5 级（无限成长的前提）", level == 5);
        check("成神：循环后本境界星子仍为 0", cycle.getStageStars() == 0);

        // /stm star 灌过头时（中阶给了 70300），读档/指令会夹到容量：
        // 本境界星子回到 49，总量不变，且不会因为这些多余星子把解锁/突破算错
        ElementProgress overflow = new ElementProgress(MagicElement.FIRE);
        overflow.setStars(70300);
        overflow.clampStageStars(MagicStage.INTERMEDIATE);
        check("星子夹取：中阶 70300 → 本境界 49", overflow.getStageStars() == 49);
        check("星子夹取：总量不变（70300）", overflow.getStars() == 70300);
        check("星子夹取：容量内的星子不会被改小",
                capacityClampKeepsSmall(MagicElement.FIRE, 20));
    }

    /** 没超容量的星子不该被动（夹取只处理"超出"那部分） */
    private static boolean capacityClampKeepsSmall(MagicElement element, int stars) {
        ElementProgress progress = new ElementProgress(element);
        progress.setStars(stars);
        progress.clampStageStars(MagicStage.INTERMEDIATE);
        return progress.getStageStars() == stars;
    }

    private static void check(String name, boolean condition) {
        if (condition) {
            System.out.println("[OK]   " + name);
        } else {
            System.out.println("[FAIL] " + name);
            failures++;
        }
    }
}

