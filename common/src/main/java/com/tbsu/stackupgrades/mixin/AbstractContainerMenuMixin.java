/*
 * This file is part of Stack Upgrades, an addon for Traveler's Backpack.
 *
 * License: SPDX-License-Identifier: LGPL-3.0-or-later OR MIT
 *
 * This class is part of the Mixin layer and injects into Traveler's Backpack
 * (LGPL-3.0) and/or Minecraft classes at runtime.
 */

package com.tbsu.stackupgrades.mixin;

import com.tiviacz.travelersbackpack.inventory.menu.AbstractBackpackMenu;
import com.tbsu.stackupgrades.util.ClickLimits;
import com.tbsu.stackupgrades.util.StackUpgradesConfig;
import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Optional;

/**
 * Click limits for oversized backpack stacks.
 * <p>
 * {@code AbstractContainerMenu} is shared by every container in the game, so each
 * handler first checks that the menu really is a Traveler's Backpack one. Every
 * other container keeps vanilla behaviour, and the calls redirected below stay
 * free for other mods that inject into them.
 * <p>
 * The shift-click merge is not handled here: {@code BackpackBaseMenu} declares its
 * own {@code moveItemStackTo}, so that copy is the one the backpack actually runs.
 */
@Mixin(AbstractContainerMenu.class)
public abstract class AbstractContainerMenuMixin {
    @Shadow
    @Final
    public NonNullList<Slot> slots;

    /** True only for the backpack menus; every handler bails out otherwise. */
    @Unique
    private static boolean tbstackupgrades$inBackpackMenu(Object menu) {
        return menu instanceof AbstractBackpackMenu;
    }

    /** True while the click being handled is the F-key swap into the offhand slot. */
    @Unique
    private static final ThreadLocal<Boolean> tbstackupgrades$offhandSwap = new ThreadLocal<>();

    /** Set when a swap left a remainder in the source slot; the following clear is skipped. */
    @Unique
    private static final ThreadLocal<Boolean> tbstackupgrades$swapKeepsRemainder = new ThreadLocal<>();

    @Inject(method = "clicked", at = @At("HEAD"))
    private void tbstackupgrades$beginClick(int slotId, int button, ContainerInput input, Player player,
                                            CallbackInfo ci) {
        tbstackupgrades$offhandSwap.set(input == ContainerInput.SWAP && button == 40);
        tbstackupgrades$swapKeepsRemainder.set(Boolean.FALSE);
        if (!tbstackupgrades$inBackpackMenu(this)) {
            // Clears whatever a previous click left behind after an exception.
            ClickLimits.endClick();
            return;
        }

        int budget = 0;
        if (input == ContainerInput.QUICK_MOVE && StackUpgradesConfig.shiftTransferLimit
                && slotId >= 0 && slotId < this.slots.size()) {
            ItemStack stack = this.slots.get(slotId).getItem();
            int max = stack.getMaxStackSize();
            if (!stack.isEmpty() && stack.getCount() > max) {
                budget = max;
            }
        }
        ClickLimits.beginClick(button, budget);
    }

    @Inject(method = "clicked", at = @At("RETURN"))
    private void tbstackupgrades$endClick(int slotId, int button, ContainerInput input, Player player,
                                          CallbackInfo ci) {
        ClickLimits.endClick();
    }

    /** Pickup / quick-move of an oversized stack never hands out more than one stack. */
    @Redirect(method = "doClick",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/inventory/Slot;tryRemove(IILnet/minecraft/world/entity/player/Player;)Ljava/util/Optional;"))
    private Optional<ItemStack> tbstackupgrades$clampPickup(Slot slot, int amount, int maxAmount, Player player) {
        int take = tbstackupgrades$inBackpackMenu(this)
                ? ClickLimits.clampPickup(amount, slot.getItem())
                : amount;
        return slot.tryRemove(take, maxAmount, player);
    }

    /**
     * Throwing and pick-all take items out of an oversized slot. Both would
     * otherwise drop a whole 1024 stack as a single entity, which vanilla cannot
     * serialize (counts above 99), so the items would be gone after a reload.
     */
    @Redirect(method = "doClick",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/inventory/Slot;safeTake(IILnet/minecraft/world/entity/player/Player;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack tbstackupgrades$clampSafeTake(Slot slot, int amount, int maxAmount, Player player) {
        int take = tbstackupgrades$inBackpackMenu(this)
                ? ClickLimits.clampExtract(amount, slot.getItem())
                : amount;
        return slot.safeTake(take, maxAmount, player);
    }

    /**
     * Number-key swapping moves the slot contents into the player inventory, which
     * has no oversized-stack support. Split such a stack into regular stacks first
     * so nothing is lost when the world is saved.
     */
    @Redirect(method = "doClick",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/player/Inventory;setItem(ILnet/minecraft/world/item/ItemStack;)V"))
    private void tbstackupgrades$clampInventoryWrite(Inventory inventory, int slot, ItemStack stack) {
        if (!tbstackupgrades$inBackpackMenu(this)
                || stack.isEmpty() || stack.getCount() <= stack.getMaxStackSize()) {
            inventory.setItem(slot, stack);
            return;
        }

        if (Boolean.TRUE.equals(tbstackupgrades$offhandSwap.get())) {
            tbstackupgrades$clampOffhandSwap(inventory, slot, stack);
            return;
        }

        ItemStack remainder = stack.copy();
        int itemMax = Math.max(1, remainder.getMaxStackSize());
        inventory.setItem(slot, remainder.split(Math.min(itemMax, remainder.getCount())));
        if (!remainder.isEmpty()) {
            inventory.placeItemBackInInventory(remainder, net.minecraft.util.Prediction.SERVER_ONLY);
        }
    }

    /**
     * The offhand holds one vanilla stack at most. An oversized source keeps its
     * remainder in place: a matching offhand stack is topped up, otherwise the
     * previous offhand stack goes back to the player inventory.
     */
    @Unique
    private void tbstackupgrades$clampOffhandSwap(Inventory inventory, int slot, ItemStack stack) {
        int itemMax = Math.max(1, stack.getMaxStackSize());
        ItemStack offhand = inventory.getItem(slot);

        if (!offhand.isEmpty() && ItemStack.isSameItemSameComponents(offhand, stack)) {
            int moved = Math.min(itemMax - offhand.getCount(), stack.getCount());
            if (moved > 0) {
                inventory.setItem(slot, offhand.copyWithCount(offhand.getCount() + moved));
                stack.setCount(stack.getCount() - moved);
            }
            tbstackupgrades$swapKeepsRemainder.set(Boolean.TRUE);
            return;
        }

        if (!offhand.isEmpty()) {
            inventory.placeItemBackInInventory(offhand.copy(), net.minecraft.util.Prediction.SERVER_ONLY);
        }
        inventory.setItem(slot, stack.copyWithCount(itemMax));
        stack.setCount(stack.getCount() - itemMax);
        tbstackupgrades$swapKeepsRemainder.set(Boolean.TRUE);
    }

    /** A swap that left a remainder in the slot must not let vanilla clear that remainder. */
    @Redirect(method = "doClick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/Slot;setByPlayer(Lnet/minecraft/world/item/ItemStack;)V"))
    private void tbstackupgrades$keepSwapRemainder(Slot slot, ItemStack newStack) {
        if (Boolean.TRUE.equals(tbstackupgrades$swapKeepsRemainder.get())) {
            tbstackupgrades$swapKeepsRemainder.set(Boolean.FALSE);
            slot.setChanged();
            return;
        }
        slot.setByPlayer(newStack);
    }

    /**
     * A cursor can still end up holding an oversized stack (for example by swapping
     * with a full slot). Vanilla hands the cursor back on close, and a dropped
     * entity is limited to 99 items, so an oversized one would be deleted on save.
     * Hand such a stack back in normal-sized pieces first.
     */
    @Inject(method = "removed", at = @At("HEAD"))
    private void tbstackupgrades$splitOversizedCarried(Player player, CallbackInfo ci) {
        AbstractContainerMenu self = (AbstractContainerMenu) (Object) this;
        ItemStack carried = self.getCarried();
        if (!tbstackupgrades$inBackpackMenu(self)
                || carried.isEmpty() || carried.getCount() <= carried.getMaxStackSize()) {
            return;
        }

        // Only the server decides where the items go; the client menu is closed by
        // the server's packet right after.
        if (player.level().isClientSide()) {
            self.setCarried(ItemStack.EMPTY);
            return;
        }

        ItemStack remainder = carried.copy();
        self.setCarried(ItemStack.EMPTY);
        int itemMax = Math.max(1, remainder.getMaxStackSize());
        while (!remainder.isEmpty()) {
            player.getInventory().placeItemBackInInventory(
                    remainder.split(Math.min(itemMax, remainder.getCount())),
                    net.minecraft.util.Prediction.SERVER_ONLY);
        }
    }
}
