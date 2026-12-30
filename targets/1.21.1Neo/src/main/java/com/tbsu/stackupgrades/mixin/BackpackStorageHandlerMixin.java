/*
 * This file is part of Stack Upgrades, an addon for Traveler's Backpack.
 *
 * License: SPDX-License-Identifier: LGPL-3.0-or-later OR MIT
 *
 * This class is part of the Mixin layer and injects into Traveler's Backpack
 * (LGPL-3.0) and/or Minecraft classes at runtime.
 */

package com.tbsu.stackupgrades.mixin;

import com.tiviacz.travelersbackpack.inventory.BackpackWrapper;
import com.tbsu.stackupgrades.util.StackLimitProvider;
import com.tbsu.stackupgrades.util.StackLimits;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The storage handler overrides {@code getSlotLimit} with a constant, so the
 * shared {@code StackHandlerMixin} injection never runs for it. The wrapper is
 * read through that mixin's provider so both views share one binding.
 */
@Mixin(targets = "com.tiviacz.travelersbackpack.inventory.BackpackWrapper$1")
public abstract class BackpackStorageHandlerMixin {
    @Inject(method = "getSlotLimit", at = @At("HEAD"), cancellable = true)
    private void tbstackupgrades$getSlotLimit(int slot, CallbackInfoReturnable<Integer> cir) {
        BackpackWrapper wrapper = ((StackLimitProvider) (Object) this).tbsu$getBackpackWrapper();
        if (wrapper == null) {
            return;
        }

        double multiplier = StackLimits.multiplier(wrapper);
        if (multiplier <= 1.0D) {
            return;
        }

        int slots = ((ItemStackHandler) (Object) this).getSlots();
        if (slot < 0 || slot >= slots) {
            return;
        }
        cir.setReturnValue(StackLimits.capacity(((ItemStackHandler) (Object) this).getStackInSlot(slot), multiplier));
    }
}
