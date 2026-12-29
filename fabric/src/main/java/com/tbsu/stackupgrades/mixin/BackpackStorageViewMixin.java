/*
 * This file is part of Stack Upgrades, an addon for Traveler's Backpack.
 *
 * License: SPDX-License-Identifier: LGPL-3.0-or-later OR MIT
 *
 * This class is part of the Mixin layer and injects into Traveler's Backpack
 * (LGPL-3.0) and/or Minecraft classes at runtime.
 */

package com.tbsu.stackupgrades.mixin;

import com.tiviacz.travelersbackpack.init.ModBlockEntityTypes;
import com.tbsu.stackupgrades.util.StackLimitProvider;
import com.tbsu.stackupgrades.util.StackLimits;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Single-slot view of the same Fabric transfer storage. Some pipes insert through
 * the view, which repeats the item-max cap of {@link BackpackStorageMixin}.
 */
@Mixin(targets = "com.tiviacz.travelersbackpack.init.ModBlockEntityTypes$BackpackStorage$BackpackStorageView")
public abstract class BackpackStorageViewMixin {
    @Shadow
    @Final
    private ModBlockEntityTypes.BackpackStorage this$0;

    @Redirect(method = "insert(Lnet/fabricmc/fabric/api/transfer/v1/item/ItemVariant;JLnet/fabricmc/fabric/api/transfer/v1/transaction/TransactionContext;)J",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getMaxStackSize()I"),
            require = 0)
    private int tbstackupgrades$insertCapacity(ItemStack stack) {
        int itemMax = stack.getMaxStackSize();
        double multiplier = StackLimits.multiplier(
                ((StackLimitProvider) this.this$0).tbsu$getBackpackWrapper());
        if (multiplier <= 1.0D) {
            return itemMax;
        }
        return Math.max(itemMax, StackLimits.capacity(itemMax, multiplier));
    }
}
