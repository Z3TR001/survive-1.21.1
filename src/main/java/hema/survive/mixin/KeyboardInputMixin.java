package hema.survive.mixin;

import hema.survive.Body.BodyState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.input.Input;
import net.minecraft.client.input.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin {

    @Inject(method = "tick", at = @At("TAIL"), require = 0)
    private void survive$hop(CallbackInfo ci) {
        ClientPlayerEntity p = MinecraftClient.getInstance().player;
        if (p == null || !BodyState.oneLegged(p)) return;

        Input in = (Input) (Object) this;
        boolean moving = in.movementForward != 0f || in.movementSideways != 0f;
        if (moving && p.isOnGround() && !p.isTouchingWater() && !p.isClimbing()) {
            in.jumping = true;
        }
    }
}
