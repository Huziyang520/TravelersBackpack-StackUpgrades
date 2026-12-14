/*
 * This file is part of Stack Upgrades, an addon for Traveler's Backpack.
 *
 * License: SPDX-License-Identifier: LGPL-3.0-or-later OR MIT
 *
 * This class is part of the Mixin layer and injects into Traveler's Backpack
 * (LGPL-3.0) and/or Minecraft classes at runtime. It is deliberately licensed
 * under LGPL-3.0-or-later so that even the strictest reading of the LGPL
 * (mixin = modification of the library) is satisfied; the MIT option remains
 * available to downstream users. See THIRD-PARTY-NOTICES.md and LICENSE.
 *
 * 本类属于 Mixin 注入层，运行时注入 Traveler's Backpack（LGPL-3.0）与 Minecraft 类。
 * 为满足 LGPL 最严格的解读，本层特意采用 LGPL-3.0-or-later 许可（同时保留 MIT 选项）。
 */

package com.tbsu.stackupgrades.mixin.client;

import com.tiviacz.travelersbackpack.inventory.BackpackWrapper;
import com.tbsu.stackupgrades.util.SlotLimitProvider;
import com.tbsu.stackupgrades.util.StackLimitProvider;
import com.tbsu.stackupgrades.util.StackLimits;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Adds a "amount / capacity" line to the tooltip of backpack slots, mirroring
 * Sophisticated Backpacks.
 * <p>
 * 26.4 builds slot tooltips through {@code SlotWidget.TooltipProvider} instead
 * of {@code AbstractContainerScreen#getTooltipFromContainerItem}, so the line is
 * appended to the tooltip the widget is about to display.
 */
@Mixin(SlotWidget.class)
public abstract class SlotWidgetMixin {
    @Redirect(method = "updateTooltip", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/inventory/SlotWidget$TooltipProvider;forSlot(Lnet/minecraft/world/inventory/Slot;)Lnet/minecraft/client/gui/components/Tooltip;"))
    private Tooltip tbstackupgrades$appendCapacity(SlotWidget.TooltipProvider provider, Slot slot) {
        Tooltip tooltip = provider.forSlot(slot);
        if (tooltip == null || slot == null || slot.getItem().isEmpty()) {
            return tooltip;
        }
        if (!(slot instanceof SlotLimitProvider slotProvider)) {
            return tooltip;
        }

        StackLimitProvider limitProvider = slotProvider.tbsu$limitProvider();
        if (limitProvider == null) {
            return tooltip;
        }

        BackpackWrapper wrapper = limitProvider.tbsu$getBackpackWrapper();
        if (wrapper == null) {
            return tooltip;
        }

        double multiplier = StackLimits.multiplier(wrapper);
        if (multiplier <= 1.0D) {
            return tooltip;
        }

        ItemStack stack = slot.getItem();
        int capacity = StackLimits.capacity(stack, multiplier);
        if (capacity <= stack.getMaxStackSize()) {
            return tooltip;
        }

        List<Component> lines = new ArrayList<>(Screen.getTooltipFromItem(Minecraft.getInstance(), stack));
        lines.add(Component.translatable("tooltip.tbstackupgrades.capacity",
                        format(stack.getCount()), format(capacity))
                .withStyle(ChatFormatting.DARK_AQUA));
        return Tooltip.createForItem(lines, stack);
    }

    private static String format(int value) {
        return String.format(Locale.ROOT, "%,d", value);
    }
}
