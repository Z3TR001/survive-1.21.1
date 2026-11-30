package hema.survive;

import hema.survive.Body.BodyState;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BowItem;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

public final class HandRestrictions {
    private HandRestrictions() {

    }

    public static boolean isBroken(PlayerEntity p, Hand hand) {
        return hand == Hand.MAIN_HAND ? BodyState.mainHandLocked(p) : BodyState.offHandLocked(p);
    }

    private static void warn(PlayerEntity p, World w) {
        if (!w.isClient)
            p.sendMessage(Text.translatable("message.survive.hand_broken"), true);
    }

    public static void register() {

        UseBlockCallback.EVENT.register((p, w, hand, hit) -> {
            if (isBroken(p, hand)) {
                warn(p, w);
                return ActionResult.FAIL;
            }
            return ActionResult.PASS;
        });

        UseEntityCallback.EVENT.register((p, w, hand, entity, hit) -> {
            if (isBroken(p, hand)) {
                warn(p, w);
                return ActionResult.FAIL;
            }
            return ActionResult.PASS;
        });

        UseItemCallback.EVENT.register((p, w, hand) -> {
            ItemStack stack = p.getStackInHand(hand);
            boolean twoHanded = stack.getItem() instanceof BowItem || stack.getItem() instanceof CrossbowItem;
            if (twoHanded && !BodyState.exempt(p) && BodyState.usableArms(p) < 2) {
                if (!w.isClient)
                    p.sendMessage(Text.translatable("message.survive.two_hands"), true);
                return TypedActionResult.fail(stack);
            }
            return TypedActionResult.pass(stack);
        });

        AttackEntityCallback.EVENT.register((p, w, hand, entity, hit) -> {
            if (BodyState.mainHandLocked(p)) {
                warn(p, w);
                return ActionResult.FAIL;
            }
            return ActionResult.PASS;
        });

        AttackBlockCallback.EVENT.register((p, w, hand, pos, dir) -> {
            if (BodyState.mainHandLocked(p)) {
                warn(p, w);
                return ActionResult.FAIL;
            }
            return ActionResult.PASS;
        });

        PlayerBlockBreakEvents.BEFORE.register((w, p, pos, state, be) ->
                !BodyState.mainHandLocked(p));
    }
}