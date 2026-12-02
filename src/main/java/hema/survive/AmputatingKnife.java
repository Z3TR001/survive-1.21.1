package hema.survive;

import hema.survive.Body.BodyPart;
import hema.survive.Body.BodyState;
import hema.survive.Body.HitLocator;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.UseAction;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

public class AmputatingKnife extends Item {
    private static final int OTHER_HOLD_TICKS = 40;
    private static final int SELF_COOLDOWN_TICKS = 20;

    public static Consumer<Hand> openSelector = hand -> {
    };

    private static final Map<UUID, UUID> TARGETS = new HashMap<>();

    public AmputatingKnife(Settings settings) {
        super(settings);
    }

    public static void register() {
        ServerPlayNetworking.registerGlobalReceiver(KnifePayload.Cut.ID, (payload, ctx) ->
                ctx.server().execute(() -> cutSelf(ctx.player(), payload.part(), payload.hand())));
    }

    public static BodyPart holdingArm(PlayerEntity p, Hand hand) {
        Arm arm = hand == Hand.MAIN_HAND ? p.getMainArm() : p.getMainArm().getOpposite();
        return arm == Arm.RIGHT ? BodyPart.RIGHT_ARM : BodyPart.LEFT_ARM;
    }

    private static void cutSelf(ServerPlayerEntity p, int partIdx, int handIdx) {
        if (!p.isAlive() || partIdx < 0 || partIdx >= BodyPart.ALL.length || handIdx < 0 || handIdx > 1)
            return;
        Hand hand = handIdx == 0 ? Hand.MAIN_HAND : Hand.OFF_HAND;
        if (!p.getStackInHand(hand).isOf(SurviveItems.AMPUTATING_KNIFE))
            return;
        if (p.getItemCooldownManager().isCoolingDown(SurviveItems.AMPUTATING_KNIFE))
            return;

        BodyPart part = BodyPart.ALL[partIdx];
        if (!part.isLimb()) {
            p.sendMessage(Text.translatable("message.survive.nothing_to_cut"), true);
            return;
        }

        BodyPart holding = holdingArm(p, hand);
        if (part == holding) {
            String arm = holding == BodyPart.RIGHT_ARM ? "right" : "left";
            String slot = hand == Hand.MAIN_HAND ? "main" : "off";
            p.sendMessage(Text.translatable("message.survive.cut_blocked." + arm + "_" + slot), true);
            return;
        }

        if (BodyData.of(p).gone(part)) {
            p.sendMessage(Text.translatable("message.survive.nothing_to_cut"), true);
            return;
        }

        BodyDamage.applyDirect(p, part, 1000f);
        p.sendMessage(Text.translatable("message.survive.amputated_self", part.displayName()), true);
        p.getItemCooldownManager().set(SurviveItems.AMPUTATING_KNIFE, SELF_COOLDOWN_TICKS);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (world.isClient) {
            openSelector.accept(hand);
            return TypedActionResult.consume(stack);
        }
        return TypedActionResult.pass(stack);
    }

    @Override
    public UseAction getUseAction(ItemStack stack) {
        return UseAction.BRUSH;
    }

    @Override
    public int getMaxUseTime(ItemStack stack, LivingEntity user) {
        return OTHER_HOLD_TICKS;
    }

    @Override
    public ActionResult useOnEntity(ItemStack stack, PlayerEntity user, LivingEntity entity, Hand hand) {
        if (!(entity instanceof PlayerEntity other) || BodyState.exempt(other))
            return ActionResult.FAIL;

        if (!user.getWorld().isClient && other instanceof ServerPlayerEntity victim)
            TARGETS.put(user.getUuid(), victim.getUuid());
        user.setCurrentHand(hand);
        return ActionResult.CONSUME;
    }

    @Override
    public void onStoppedUsing(ItemStack stack, World world, LivingEntity user, int remainingUseTicks) {
        if (!world.isClient)
            TARGETS.remove(user.getUuid());
    }

    @Override
    public ItemStack finishUsing(ItemStack stack, World world, LivingEntity user) {
        if (world.isClient || !(user instanceof ServerPlayerEntity medic))
            return stack;

        UUID victimId = TARGETS.remove(medic.getUuid());
        ServerPlayerEntity victim = victimId == null ? null : medic.server.getPlayerManager().getPlayer(victimId);
        if (victim == null || !victim.isAlive() || BodyState.exempt(victim) || victim.squaredDistanceTo(medic) > 36.0) {
            medic.sendMessage(Text.translatable("message.survive.nothing_to_cut"), true);
            return stack;
        }

        BodyPart part = HitLocator.aimedLimb(victim, medic);
        if (part == null || BodyData.of(victim).gone(part)) {
            medic.sendMessage(Text.translatable("message.survive.nothing_to_cut"), true);
            return stack;
        }

        BodyDamage.applyDirect(victim, part, 1000f);
        victim.sendMessage(Text.translatable("message.survive.amputated_by", medic.getDisplayName(),
                part.displayName()), true);
        medic.sendMessage(Text.translatable("message.survive.amputated_other", victim.getDisplayName(),
                part.displayName()), true);
        return stack;
    }
}
