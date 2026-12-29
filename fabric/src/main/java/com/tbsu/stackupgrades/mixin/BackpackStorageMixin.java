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
import com.tiviacz.travelersbackpack.inventory.handler.StorageAccessWrapper;
import com.tbsu.stackupgrades.util.StackLimitProvider;
import com.tbsu.stackupgrades.util.StackLimits;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Fabric transfer API input into the placed backpack.
 *
 * <p>{@code insert} caps every call at the item's own max stack size before it
 * reaches the backpack slot, so an upgraded slot can never fill past one vanilla
 * stack: the rest is pushed into the next slot instead.</p>
 */
@Mixin(targets = "com.tiviacz.travelersbackpack.init.ModBlockEntityTypes$BackpackStorage")
public abstract class BackpackStorageMixin implements StackLimitProvider {
    @Shadow
    @Final
    private StorageAccessWrapper backingStorage;

    @Override
    public void tbsu$setBackpackWrapper(BackpackWrapper wrapper) {
    }

    @Override
    public BackpackWrapper tbsu$getBackpackWrapper() {
        return this.backingStorage.wrapper;
    }

    @Override
    public int tbsu$size() {
        return this.backingStorage.getSlots();
    }

    @Override
    public ItemStack tbsu$stack(int index) {
        return this.backingStorage.getStackInSlot(index);
    }

    @Redirect(method = "insert(Lnet/fabricmc/fabric/api/transfer/v1/item/ItemVariant;JLnet/fabricmc/fabric/api/transfer/v1/transaction/TransactionContext;)J",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/Item;getDefaultMaxStackSize()I"))
    private int tbstackupgrades$insertCapacity(Item item) {
        int itemMax = item.getDefaultMaxStackSize();
        double multiplier = StackLimits.multiplier(this.backingStorage.wrapper);
        if (multiplier <= 1.0D) {
            return itemMax;
        }
        return Math.max(itemMax, StackLimits.capacity(itemMax, multiplier));
    }
}
