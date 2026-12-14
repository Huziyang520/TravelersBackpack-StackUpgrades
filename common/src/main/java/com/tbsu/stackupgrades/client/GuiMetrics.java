/*
 * This file is part of Stack Upgrades, an addon for Traveler's Backpack.
 * SPDX-License-Identifier: MIT
 *
 * 本文件为原创代码，以 MIT 协议发布（见 LICENSE）。
 * 注意：mixin/ 目录下的注入层类采用 LGPL-3.0-or-later OR MIT 双许可。
 */

package com.tbsu.stackupgrades.client;

import com.tbsu.stackupgrades.mixin.client.AbstractContainerScreenAccessor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/**
 * GUI origin and size of a container screen. The loaders do not agree on whether
 * the screen exposes getters for them, so the fields are read through the accessor.
 */
public final class GuiMetrics {
    private GuiMetrics() {
    }

    public static int left(AbstractContainerScreen<?> screen) {
        return ((AbstractContainerScreenAccessor) screen).tbstackupgrades$guiLeft();
    }

    public static int top(AbstractContainerScreen<?> screen) {
        return ((AbstractContainerScreenAccessor) screen).tbstackupgrades$guiTop();
    }

    public static int width(AbstractContainerScreen<?> screen) {
        return ((AbstractContainerScreenAccessor) screen).tbstackupgrades$imageWidth();
    }

    public static int height(AbstractContainerScreen<?> screen) {
        return ((AbstractContainerScreenAccessor) screen).tbstackupgrades$imageHeight();
    }
}
