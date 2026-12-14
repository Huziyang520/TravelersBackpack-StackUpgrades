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
import com.tiviacz.travelersbackpack.inventory.menu.slot.UpgradeLockableSlotItemHandler;
import com.tbsu.stackupgrades.client.StackUpgradeWarning;
import com.tbsu.stackupgrades.util.UpgradeRemovalGuard;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Refuses clicks on an upgrade slot while oversized stacks would be left
 * behind, and shows the warning as a red banner (the action bar is not rendered
 * while a container screen is open).
 */
@Mixin(net.minecraft.client.gui.screens.inventory.AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin {
    @Inject(method = "slotClicked(Lnet/minecraft/client/gui/components/inventory/SlotWidget;IILnet/minecraft/world/inventory/ContainerInput;)V", at = @At("HEAD"), cancellable = true)
    private void tbstackupgrades$guardUpgradeSlotClick(SlotWidget slotWidget, int slotId, int buttonNum,
                                                       ContainerInput containerInput, CallbackInfo ci) {
        if (containerInput != ContainerInput.PICKUP && containerInput != ContainerInput.QUICK_MOVE) {
            return;
        }

        Slot slot = slotWidget.slot();
        if (!(slot instanceof UpgradeLockableSlotItemHandler lockable) || lockable.isHidden) {
            return;
        }

        BackpackWrapper wrapper = lockable.menu == null ? null : lockable.menu.getWrapper();
        int index = slot.getContainerSlot();
        if (UpgradeRemovalGuard.blocksRemoval(wrapper, index)) {
            StackUpgradeWarning.show(UpgradeRemovalGuard.remainingLimit(wrapper, index));
            ci.cancel();
        }
    }
}
