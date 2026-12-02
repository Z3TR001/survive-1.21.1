package hema.survive;

import hema.survive.Body.BodyPart;
import hema.survive.Body.BodyState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsage;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.UseAction;
import net.minecraft.world.World;


public class BodyItem extends Item {
    private final BodyTreat.Kind kind;
    private final int useTicks;

    public BodyItem(Settings settings, BodyTreat.Kind kind, int useTicks) {
        super(settings);
        this.kind = kind;
        this.useTicks = useTicks;
    }

    @Override
    public UseAction getUseAction(ItemStack stack) {
        return UseAction.BRUSH;
    }

    @Override
    public int getMaxUseTime(ItemStack stack, LivingEntity user) {
        return useTicks;
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        BodyData d = BodyState.view(user);
        if (BodyTreat.target(kind, d) == null) {
            if (!world.isClient) user.sendMessage(Text.translatable(BodyTreat.whyNot(kind, d)), true);
            return TypedActionResult.fail(stack);
        }
        return ItemUsage.consumeHeldItem(world, user, hand);
    }

    @Override
    public ItemStack finishUsing(ItemStack stack, World world, LivingEntity user) {
        if (!world.isClient && user instanceof ServerPlayerEntity self) {
            BodyPart part = BodyTreat.treat(kind, self);
            if (part != null) {
                self.sendMessage(Text.translatable(kind.doneKey, part.displayName()), true);
                stack.decrementUnlessCreative(1, self);
            }
        }
        return stack;
    }

    @Override
    public ActionResult useOnEntity(ItemStack stack, PlayerEntity user, LivingEntity entity, Hand hand) {
        if (!(entity instanceof PlayerEntity other)) return ActionResult.PASS;
        if (BodyTreat.target(kind, BodyState.view(other)) == null) return ActionResult.PASS;
        if (user.getWorld().isClient) return ActionResult.SUCCESS;
        if (user.getItemCooldownManager().isCoolingDown(this)) return ActionResult.FAIL;

        if (other instanceof ServerPlayerEntity victim && user instanceof ServerPlayerEntity medic) {
            BodyPart part = BodyTreat.treat(kind, victim);
            if (part == null) return ActionResult.FAIL;
            victim.sendMessage(Text.translatable("message.survive.treated_by", medic.getDisplayName(),
                    part.displayName()), true);
            medic.sendMessage(Text.translatable("message.survive.treated_other", victim.getDisplayName(),
                    part.displayName()), true);
            stack.decrementUnlessCreative(1, medic);
            medic.getItemCooldownManager().set(this, 30);
            return ActionResult.SUCCESS;
        }
        return ActionResult.PASS;
    }
}
