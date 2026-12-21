package com.startractmagic.core;

import java.util.ArrayList;
import java.util.List;

/**
 * 星图（星子嵌入图）的节点布局。
 *
 * 每个大境界一套完全不同的图形，节点坐标一律用 0~1 的归一化值，
 * 客户端按自己的屏幕大小放大，所以任何分辨率都不会错位。
 *
 * <pre>
 * 学徒   北斗七星（折线，参照草稿里的星空图）
 * 初阶   椭圆星环（一圈 7 颗，首尾相连 = "星轨"真的绕起来）
 * 中阶   7 × 7 星图网格（蛇形连线）
 * 高阶   5 组小星座，每组 7 颗（343 星子 → 每节点 10 颗 → 35 个节点）
 * 超阶   中心 + 三环 曼荼罗（1 + 8 + 16 + 24 = 49）
 * 禁咒   四臂旋涡（1 + 4 × 12 = 49）
 * </pre>
 *
 * 节点数上限固定 49（按用户要求），星子太多时提高"每节点星子数"：
 * 学徒/初阶/中阶 = 1，高阶 = 10，超阶/禁咒 = 49。
 */
public final class StarMapLayout {

    /** 星图最多画多少个节点（再多屏幕上就糊了） */
    public static final int MAX_NODES = 49;

    private static final int STAGES = MagicStage.values().length;

    /** 下标 = 境界序号，值 = {x0,y0,x1,y1,...} */
    private static final float[][] POSITIONS = new float[STAGES][];

    /** 下标 = 境界序号，值 = {a0,b0,a1,b1,...}（要连线的两个节点） */
    private static final int[][] LINKS = new int[STAGES][];

    static {
        buildApprentice();
        buildJunior();
        buildIntermediate();
        buildSenior();
        buildSuper();
        buildForbidden();
    }

    private StarMapLayout() {
    }

    // =====================================================================
    // 对外查询
    // =====================================================================

    /** 这个境界的星图有几个节点 */
    public static int nodeCount(MagicStage stage) {
        if (stage == null) {
            return 7;
        }

        return POSITIONS[stage.getIndex()].length / 2;
    }

    /** 这个境界每点亮一个节点要几颗星子 */
    public static int starsPerNode(MagicStage stage) {
        if (stage == null) {
            return 1;
        }

        return switch (stage) {
            case APPRENTICE, JUNIOR, INTERMEDIATE -> 1;
            case SENIOR -> 10;
            case SUPER, FORBIDDEN -> 49;
        };
    }

    /** 这个境界的形态名（星轨 / 星图 / 星座 / 星宫 / 星宿） */
    public static String formName(MagicStage stage) {
        if (stage == null) {
            return "星轨";
        }

        return switch (stage) {
            case APPRENTICE, JUNIOR -> "星轨";
            case INTERMEDIATE -> "星图";
            case SENIOR -> "星座";
            case SUPER -> "星宫";
            case FORBIDDEN -> "星宿";
        };
    }

    /** 归一化坐标（长度 = 节点数 × 2） */
    public static float[] positions(MagicStage stage) {
        if (stage == null) {
            return POSITIONS[0].clone();
        }

        return POSITIONS[stage.getIndex()].clone();
    }

    /** 连线（长度 = 连线数 × 2） */
    public static int[] links(MagicStage stage) {
        if (stage == null) {
            return LINKS[0].clone();
        }

        return LINKS[stage.getIndex()].clone();
    }

    // =====================================================================
    // 各境界图形
    // =====================================================================

    /** 学徒：北斗七星 —— 天枢、天璇、天玑、天权、玉衡、开阳、摇光 */
    private static void buildApprentice() {
        float[] xy = {
                0.24F, 0.20F,   // 天枢
                0.34F, 0.36F,   // 天璇
                0.44F, 0.34F,   // 天玑
                0.55F, 0.48F,   // 天权
                0.64F, 0.51F,   // 玉衡
                0.74F, 0.59F,   // 开阳
                0.85F, 0.68F    // 摇光
        };

        int[] links = {0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5, 6};

        POSITIONS[MagicStage.APPRENTICE.getIndex()] = xy;
        LINKS[MagicStage.APPRENTICE.getIndex()] = links;
    }

    /** 初阶：一条向外盘旋的星轨（彗尾式螺旋），7 颗沿轨迹甩出去 */
    private static void buildJunior() {
        int count = 7;
        float[] xy = new float[count * 2];
        int[] links = new int[count * 2];

        for (int i = 0; i < count; i++) {
            double angle = Math.toRadians(-100.0D + i * 62.0D);
            double radius = 0.085D + i * 0.045D;

            xy[i * 2] = (float) (0.50D + Math.cos(angle) * radius * 1.18D);
            xy[i * 2 + 1] = (float) (0.52D + Math.sin(angle) * radius * 0.94D);

            if (i < count - 1) {
                links[i * 2] = i;
                links[i * 2 + 1] = i + 1;
            }
        }

        // 最后一对留空（长度固定 count*2，末尾补 -1 会被跳过）
        links[(count - 1) * 2] = count - 1;
        links[(count - 1) * 2 + 1] = count - 1;

        POSITIONS[MagicStage.JUNIOR.getIndex()] = xy;
        LINKS[MagicStage.JUNIOR.getIndex()] = links;
    }

    /** 中阶：中心 + 两条对数旋臂（1 + 24 + 24 = 49），像一片旋涡星云 */
    private static void buildIntermediate() {
        List<Float> points = new ArrayList<>();
        List<Integer> linkList = new ArrayList<>();

        points.add(0.50F);
        points.add(0.50F);

        int perArm = 24;
        double[] armStart = {Math.toRadians(-95.0D), Math.toRadians(85.0D)};

        for (int arm = 0; arm < 2; arm++) {
            int base = 1 + arm * perArm;

            // 中心连到旋臂第一颗
            linkList.add(0);
            linkList.add(base);

            for (int i = 0; i < perArm; i++) {
                double t = (i + 1) / (double) perArm;
                double angle = armStart[arm] + t * Math.PI * 2.15D;
                double radius = 0.105D + Math.pow(t, 0.92D) * 0.365D;

                points.add((float) (0.50D + Math.cos(angle) * radius * 1.10D));
                points.add((float) (0.50D + Math.sin(angle) * radius * 0.92D));

                if (i > 0) {
                    linkList.add(base + i - 1);
                    linkList.add(base + i);
                }
            }
        }

        POSITIONS[MagicStage.INTERMEDIATE.getIndex()] = toFloatArray(points);
        LINKS[MagicStage.INTERMEDIATE.getIndex()] = toArray(linkList);
    }

    /** 高阶：5 组形状各不相同的星座，每组 7 颗（北斗 / 仙后 W / 风筝 / 三角 / 天鹅） */
    private static void buildSenior() {
        float[][] shapes = {
                // 0 北斗式折线：0 天枢 … 6 摇光
                {0.00F, 0.35F, 0.20F, 0.56F, 0.38F, 0.50F, 0.56F, 0.70F,
                        0.74F, 0.66F, 0.88F, 0.86F, 1.00F, 1.00F},
                // 1 仙后 W
                {0.00F, 0.20F, 0.17F, 0.82F, 0.34F, 0.34F, 0.50F, 0.86F,
                        0.66F, 0.38F, 0.83F, 0.84F, 1.00F, 0.24F},
                // 2 风筝：0 顶 1 左上 2 右上 3 中 4 左下 5 右下 6 底
                {0.50F, 0.00F, 0.14F, 0.34F, 0.86F, 0.34F, 0.50F, 0.52F,
                        0.14F, 0.74F, 0.86F, 0.74F, 0.50F, 1.00F},
                // 3 三角：0 顶 1 右下 2 左下 3 中 4 左内 5 右内 6 底中
                {0.50F, 0.02F, 0.97F, 0.80F, 0.03F, 0.80F, 0.50F, 0.44F,
                        0.26F, 0.62F, 0.74F, 0.62F, 0.50F, 0.92F},
                // 4 天鹅：0 头 1 颈 2 身 3 左翼 4 右翼 5 尾 6 尾端
                {0.50F, 0.00F, 0.50F, 0.30F, 0.50F, 0.58F, 0.14F, 0.34F,
                        0.86F, 0.34F, 0.50F, 0.82F, 0.50F, 1.00F}
        };

        // 每组的连线（不一定是顺序串，星座要按自己的骨架连）
        int[][] localLinks = {
                {0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5, 6},                  // 北斗
                {0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5, 6},                  // W
                {0, 1, 1, 3, 3, 2, 2, 0, 3, 4, 4, 6, 6, 5, 5, 3},      // 风筝
                {0, 1, 1, 2, 2, 0, 3, 4, 4, 5, 5, 3, 4, 6, 6, 5},      // 三角 + 内三角
                {0, 1, 1, 2, 2, 5, 5, 6, 1, 3, 1, 4}                   // 天鹅
        };

        float[][] anchors = {
                {0.02F, 0.04F, 0.24F, 0.22F},
                {0.36F, 0.02F, 0.24F, 0.20F},
                {0.72F, 0.06F, 0.24F, 0.24F},
                {0.03F, 0.56F, 0.26F, 0.26F},
                {0.70F, 0.52F, 0.26F, 0.30F}
        };

        float[] xy = new float[35 * 2];
        List<Integer> linkList = new ArrayList<>();

        for (int group = 0; group < anchors.length; group++) {
            float ox = anchors[group][0];
            float oy = anchors[group][1];
            float w = anchors[group][2];
            float h = anchors[group][3];
            float[] shape = shapes[group];
            int base = group * 7;

            for (int i = 0; i < 7; i++) {
                int index = base + i;
                xy[index * 2] = ox + shape[i * 2] * w;
                xy[index * 2 + 1] = oy + shape[i * 2 + 1] * h;
            }

            for (int link : localLinks[group]) {
                linkList.add(base + link);
            }
        }

        POSITIONS[MagicStage.SENIOR.getIndex()] = xy;
        LINKS[MagicStage.SENIOR.getIndex()] = toArray(linkList);
    }

    /** 超阶：圆形的星宫曼荼罗（中心 + 8 + 16 + 24），每环错开半格、半径带呼吸 */
    private static void buildSuper() {
        List<Float> points = new ArrayList<>();
        List<Integer> linkList = new ArrayList<>();

        points.add(0.50F);
        points.add(0.50F);

        int[] ringCounts = {8, 16, 24};
        float[] ringRadius = {0.17F, 0.30F, 0.43F};
        int base = 1;

        for (int ring = 0; ring < ringCounts.length; ring++) {
            int count = ringCounts[ring];
            double step = Math.PI * 2.0D / count;
            double offset = -Math.PI / 2.0D + ring * step * 0.5D;

            for (int i = 0; i < count; i++) {
                double angle = offset + i * step;
                // 半径做 ±4% 的呼吸起伏，看上去不像圆规画的正圆
                double breathe = 1.0D + Math.sin(i * 2.3D + ring * 1.7D) * 0.04D;
                float r = (float) (ringRadius[ring] * breathe);

                points.add((float) (0.5D + Math.cos(angle) * r));
                points.add((float) (0.5D + Math.sin(angle) * r * 0.88D));

                linkList.add(base + i);
                linkList.add(base + (i + 1) % count);
            }

            // 相邻两环之间拉几根辐条，层次更像"宫"
            if (ring > 0) {
                int previousBase = base - (ringCounts[ring - 1]);
                int spokes = 8;

                for (int s = 0; s < spokes; s++) {
                    int inner = previousBase + s * ringCounts[ring - 1] / spokes;
                    int outer = base + s * count / spokes;
                    linkList.add(inner);
                    linkList.add(outer);
                }
            }

            base += count;
        }

        POSITIONS[MagicStage.SUPER.getIndex()] = toFloatArray(points);
        LINKS[MagicStage.SUPER.getIndex()] = toArray(linkList);
    }

    /** 禁咒：四臂旋涡（中心 + 4 × 12 = 49），臂往外加速张开 */
    private static void buildForbidden() {
        List<Float> points = new ArrayList<>();
        List<Integer> linkList = new ArrayList<>();

        points.add(0.50F);
        points.add(0.50F);

        int arms = 4;
        int perArm = 12;
        int base = 1;

        for (int arm = 0; arm < arms; arm++) {
            double armOffset = arm * (Math.PI * 2.0D / arms);

            for (int i = 0; i < perArm; i++) {
                double t = (i + 1) / (double) perArm;
                // 每条臂只扫 85° 左右，四条臂之间留出空隙，旋涡才分得开
                double angle = armOffset + t * 1.48D;
                double radius = 0.06D + Math.pow(t, 1.18D) * 0.41D;

                points.add((float) (0.5D + Math.cos(angle) * radius));
                points.add((float) (0.5D + Math.sin(angle) * radius * 0.90D));

                int index = base + i;

                linkList.add(i == 0 ? 0 : index - 1);
                linkList.add(index);
            }

            base += perArm;
        }

        POSITIONS[MagicStage.FORBIDDEN.getIndex()] = toFloatArray(points);
        LINKS[MagicStage.FORBIDDEN.getIndex()] = toArray(linkList);
    }

    // =====================================================================
    // 小工具
    // =====================================================================

    private static int[] toArray(List<Integer> values) {
        int[] result = new int[values.size()];
        for (int i = 0; i < result.length; i++) {
            result[i] = values.get(i);
        }
        return result;
    }

    private static float[] toFloatArray(List<Float> values) {
        float[] result = new float[values.size()];
        for (int i = 0; i < result.length; i++) {
            result[i] = values.get(i);
        }
        return result;
    }
}
