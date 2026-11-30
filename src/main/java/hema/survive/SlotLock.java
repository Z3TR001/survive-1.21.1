package hema.survive;

import hema.survive.Body.BodyState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;

public final class SlotLock {
    private SlotLock() {
    }

    public static final int OFF_HAND_INDEX = 40;

    public static boolean mainBroken(PlayerEntity p) {
        return BodyState.mainHandLocked(p);
    }

    public static boolean offBroken(PlayerEntity p) {
        return BodyState.offHandLocked(p);
    }

    public static boolean anyBroken(PlayerEntity p) {
        return offBroken(p);
    }

    public static boolean isLocked(PlayerEntity p, int invIndex) {
        if (BodyState.exempt(p)) return false;
        if (invIndex >= 0 && invIndex <= 8) return mainBroken(p);
        if (invIndex == OFF_HAND_INDEX) return offBroken(p);
        return false;
    }

    public static void throwOut(ServerPlayerEntity p, PlayerInventory inv, int slot) {
        ItemStack stack = inv.getStack(slot);
        if (stack.isEmpty())
            return;
        inv.setStack(slot, ItemStack.EMPTY);
        p.dropItem(stack, true, false);
    }

}