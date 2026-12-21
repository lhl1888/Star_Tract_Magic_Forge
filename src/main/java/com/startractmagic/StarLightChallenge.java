package com.startractmagic;

import com.startractmagic.core.ChallengeConfig;
import com.startractmagic.core.ElementProgress;
import com.startractmagic.core.LightBall;
import com.startractmagic.core.MagicElement;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * 星子点亮考验（服务端判定）。
 *
 * 规则（v0.4）：
 * 1. 进界面不马上计时，玩家第一次按方向键才开始 10 秒倒计时；
 * 2. 一旦开始，光球就一直保持移动（最低速度不为 0），松手也停不下来；
 * 3. 方向键给加速度，可以转向；星子越多加速度和速度越高，越难控；
 * 4. 光球冲出大圈 → 立即失败；
 * 5. 撑满 10 秒且结束瞬间在绿圈内 → 成功，得一颗星子；
 * 6. 失败不扣星子，只清空魔能；一直不按方向键 20 秒自动取消（魔能保留）。
 */
public class StarLightChallenge {

    private final ServerPlayer player;
    private final LightBall ball = new LightBall();

    /** 本次难度：进入考验时本境界已经凝练了几颗星子 */
    private final int stars;
    private final double accel;
    private final double maxSpeed;
    private final double minSpeed;

    private double inputX;
    private double inputY;

    private int elapsedTicks;
    private int idleTicks;
    private boolean started;
    private boolean finished;
    private boolean success;

    public StarLightChallenge(ServerPlayer player, int stars) {
        this.player = player;
        this.stars = Math.max(0, stars);
        this.accel = ChallengeConfig.accelFor(this.stars);
        this.maxSpeed = ChallengeConfig.maxSpeedFor(this.stars);
        this.minSpeed = ChallengeConfig.minSpeedFor(this.stars);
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

        // ---------- 还没开始：等玩家按第一个方向键 ----------
        if (!started) {
            if (inputX == 0 && inputY == 0) {
                idleTicks++;

                if (idleTicks >= ChallengeConfig.WAIT_INPUT_TIMEOUT_TICKS) {
                    player.displayClientMessage(
                            Component.literal("星子考验超时自动结束（魔能保留，可重新凝练）。"), true);
                    cancel();
                    return false;
                }

                return true;
            }

            started = true;
            player.displayClientMessage(
                    Component.literal("星子考验开始！光球会一直移动，别让它冲出大圈。"), true);
        }

        // ---------- 进行中 ----------
        elapsedTicks++;
        ball.step(inputX, inputY, accel, maxSpeed, minSpeed);

        // 冲出大圈：立即失败
        if (ball.isOutside()) {
            fail("光球冲出星轨！");
            return false;
        }

        // 每秒一次状态提示（动作栏，不刷聊天框）
        if (elapsedTicks % 20 == 0 && elapsedTicks < ChallengeConfig.DURATION_TICKS) {
            int remainSeconds = (ChallengeConfig.DURATION_TICKS - elapsedTicks + 19) / 20;

            String position;
            if (ball.isInSafeZone()) {
                position = "在安全区";
            } else if (ball.getDistance() > ChallengeConfig.OUTER_RADIUS - ChallengeConfig.EDGE_WARNING_DISTANCE) {
                position = "快到边缘！";
            } else {
                position = "在大圈内";
            }

            player.displayClientMessage(
                    Component.literal("星子点亮：" + position + "，剩余 " + remainSeconds + " 秒"),
                    true
            );
        }

        if (elapsedTicks >= ChallengeConfig.DURATION_TICKS) {
            finish();
            return false;
        }

        return true;
    }

    /** 时间到：按是否在绿圈内结算 */
    public void finish() {
        if (finished) {
            return;
        }

        finished = true;
        success = ball.isInSafeZone();

        MageData data = MageManager.getMageData(player);

        if (success) {
            // 星子凝到"面板当前选中的那个系"上（学徒期一般就是主修，觉醒第二个系后可以分别攒）
            MagicElement target = data.getViewElement();
            data.addStars(target, 1);
            data.setMagicEnergy(0);

            MageManager.saveMageData(player, data);

            ElementProgress progress = data.getProgress(target);

            player.displayClientMessage(
                    Component.literal("星子点亮成功！" + target.getFullName()
                            + " 星子 " + progress.getStageStars() + "/" + data.getStarCapacity()
                            + "（总 " + progress.getStars() + "）"),
                    true
            );

            if (data.canAdvanceStage()) {
                player.displayClientMessage(
                        Component.literal("星轨已成，可用 /stm advance 突破下一境界！"),
                        false
                );
            } else if (target != data.getPrimaryElement()) {
                player.displayClientMessage(
                        Component.literal("提示：升阶按「最高系」判定，现在是 "
                                + data.getPrimaryElement().getFullName()
                                + "（" + data.getProgress(data.getPrimaryElement()).getStageStars()
                                + "/" + data.getStarCapacity() + "）；把要主练的系练到最高即可。"),
                        false
                );
            }
        } else {
            data.setMagicEnergy(0);
            MageManager.saveMageData(player, data);

            player.displayClientMessage(
                    Component.literal("星子点亮失败：结束时球不在绿圈内，重新凝练再来一次。"),
                    true
            );
        }

        MageManager.stopStarChallenge(player);
    }

    /** 冲出大圈等中途失败：立即结算为失败 */
    private void fail(String reason) {
        finished = true;
        success = false;

        MageData data = MageManager.getMageData(player);
        data.setMagicEnergy(0);
        MageManager.saveMageData(player, data);

        player.displayClientMessage(
                Component.literal(reason + "考验失败，魔能清零，重新凝练再来一次。"),
                false
        );

        MageManager.stopStarChallenge(player);
    }

    /** 玩家退出、死亡或主动放弃时取消（不扣魔能，可以直接重来） */
    public void cancel() {
        if (finished) {
            return;
        }

        finished = true;
        success = false;
        MageManager.stopStarChallenge(player);
    }

    public void setInput(double x, double y) {
        this.inputX = x;
        this.inputY = y;
    }

    public boolean isSuccess() {
        return success;
    }

    public boolean isFinished() {
        return finished;
    }

    public boolean isStarted() {
        return started;
    }

    public int getStars() {
        return stars;
    }

    public ServerPlayer getPlayer() {
        return player;
    }
}
