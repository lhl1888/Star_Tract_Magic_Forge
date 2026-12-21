package com.startractmagic;

import com.startractmagic.core.BreakthroughConfig;
import com.startractmagic.core.BreakthroughSession;
import com.startractmagic.core.MagicElement;
import com.startractmagic.network.FinishBreakthroughPayload;
import com.startractmagic.network.ModNetwork;
import com.startractmagic.network.OpenBreakthroughPayload;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * 突破考验（服务端判定）—— 判定式小游戏。
 *
 * 用在两处：
 * 1. 解锁下一阶魔法（小境界突破，二阶/三阶）；
 * 2. 晋升大境界（学徒→初阶→中阶……）。
 *
 * 规则：
 * - 指针匀速上下往复，绿框随机位置；
 * - 指针进绿框的瞬间按空格算命中，绿框换位置并变窄；
 * - 7 次命中 → 成功；3 次按错 → 失败（60 秒冷却）。
 *
 * 真正的规则计算都在 {@link BreakthroughSession}（纯 Java），
 * 这个类只负责接玩家、发提示、发网络包、结算。
 */
public class BreakthroughChallenge {

    /** 这次考验是给谁用的 */
    public enum Kind {
        /** 解锁下一阶魔法 */
        UNLOCK_TIER,
        /** 晋升大境界 */
        ADVANCE_STAGE
    }

    private final ServerPlayer player;
    private final Kind kind;
    private final MagicElement element;
    private final int tier;
    private final int stageIndex;
    private final BreakthroughSession session;

    private boolean finished;
    private boolean success;

    public BreakthroughChallenge(ServerPlayer player,
                                 Kind kind,
                                 MagicElement element,
                                 int tier) {
        this.player = player;
        this.kind = kind;
        this.element = element;
        this.tier = tier;

        this.stageIndex = MageManager.getMageData(player).getStage().getIndex();

        this.session = new BreakthroughSession(
                stageIndex, tier, () -> player.getRandom().nextDouble());
    }

    /**
     * 每 tick 推进一次。
     *
     * @return true 表示还在进行，false 表示已经结束
     */
    public boolean tick() {
        if (finished) {
            return false;
        }

        session.tick();

        if (!session.isFinished()) {
            return true;
        }

        switch (session.getEndReason()) {
            case SUCCESS -> finish(true);

            case MISS_LIMIT -> finish(false);

            case IDLE_TIMEOUT -> {
                // 一直没按键：直接结束，不算失败也不进冷却
                finished = true;
                success = false;
                MageManager.stopBreakthrough(player);

                // 通知客户端：弹"已结束"并自动关界面，别让玩家卡在静止的画面里
                ModNetwork.sendToPlayer(new FinishBreakthroughPayload(false), player);

                player.displayClientMessage(
                        Component.literal("突破考验超时自动结束（不算失败）。"), true);
            }

            default -> finish(session.isSuccess());
        }

        return false;
    }

    /** 玩家按了任意键：指针开始动 */
    public void start() {
        if (finished) {
            return;
        }

        boolean wasStarted = session.isStarted();
        session.start();

        if (!wasStarted && session.isStarted()) {
            player.displayClientMessage(
                    Component.literal("突破开始：指针会一直动，进绿框的瞬间按空格！"), true);
        }
    }

    /** 玩家按了空格：判定一次 */
    public void press() {
        if (finished) {
            return;
        }

        BreakthroughSession.PressResult result = session.press();

        switch (result) {
            case HIT -> player.displayClientMessage(
                    Component.literal("命中 " + session.getHits() + "/"
                            + BreakthroughConfig.HITS_REQUIRED + "，绿框已换位置"),
                    true);

            case MISS -> player.displayClientMessage(
                    Component.literal("按早了/按晚了！指针不在绿框里 —— 突破失败。"),
                    true);

            case SUCCESS -> finish(true);

            case FAIL -> finish(false);

            default -> {
                // IGNORED：冷却中或还没开始，什么都不做
            }
        }
    }

    private void finish(boolean result) {
        if (finished) {
            return;
        }

        finished = true;
        success = result;

        MageManager.completeBreakthrough(player, result, kind, element, tier);
        MageManager.stopBreakthrough(player);

        // 关键：结算包在这里发。等 tick 循环发是不行的——
        // 这一刻挑战已经从缓存里移除，tick 那边根本看不到它，
        // 界面就会一直停在最后一帧不动（之前"要点 ESC 才退出"的 bug 就是这个）。
        ModNetwork.sendToPlayer(new FinishBreakthroughPayload(result), player);
    }

    /** 主动放弃 / 死亡时取消，不算失败，也不进冷却 */
    public void cancel() {
        if (finished) {
            return;
        }

        finished = true;
        success = false;
        MageManager.stopBreakthrough(player);
    }

    /** 打包成本次状态，用来同步给客户端（每 tick 发一次，客户端只做显示） */
    public OpenBreakthroughPayload toPayload() {
        return new OpenBreakthroughPayload(
                kind.ordinal(),
                tier,
                stageIndex,
                (float) session.getZoneLow(),
                (float) session.getZoneHigh(),
                (float) session.getSpeed(),
                session.getHits(),
                session.getMisses(),
                BreakthroughConfig.HITS_REQUIRED,
                BreakthroughConfig.MAX_MISSES,
                (float) session.getPointer(),
                session.getPointerDirection(),
                session.isStarted() ? 1 : 0
        );
    }

    public Kind getKind() {
        return kind;
    }

    public int getTier() {
        return tier;
    }

    public boolean isFinished() {
        return finished;
    }

    public boolean isSuccess() {
        return success;
    }
}
