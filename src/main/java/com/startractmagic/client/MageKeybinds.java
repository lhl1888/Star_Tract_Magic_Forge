package com.startractmagic.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

/**
 * 按键绑定：K = 打开法师面板。
 *
 * 1.20.1 的 Forge 用 KeyMapping + RegisterKeyMappingsEvent 注册（见 ClientSetup），
 * 玩家自己可以在"选项 → 控制"里改成别的键。
 */
public final class MageKeybinds {

    /** 分类名显示在控制设置里 */
    public static final String CATEGORY = "key.categories.star_tract_magic";

    public static final KeyMapping OPEN_PANEL = new KeyMapping(
            "key.star_tract_magic.mage_panel",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_K,
            CATEGORY);

    private MageKeybinds() {
    }
}
