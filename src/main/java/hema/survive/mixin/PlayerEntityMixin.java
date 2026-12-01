package hema.survive.mixin;

import hema.survive.Body.BodyState;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerEntity.class)
public abstract class PlayerEntityMixin {

    @Inject(method = "updatePose", at = @At("HEAD"), cancellable = true)
    private void survive$crawl(CallbackInfo ci) {
        PlayerEntity self = (PlayerEntity) (Object) this;
        if (!BodyState.legless(self)) return;

        EntityPose cur = self.getPose();
        if (cur != EntityPose.STANDING && cur != EntityPose.CROUCHING && cur != EntityPose.SWIMMING)
            return;
        if (self.isFallFlying() || self.hasVehicle() || self.isSleeping())
            return;

        self.setPose(EntityPose.SWIMMING);
        ci.cancel();
    }
}
