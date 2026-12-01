package hema.survive;

import hema.survive.Body.BodyState;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.ArrayList;
import java.util.List;

public class SurvivalTick {
    private SurvivalTick() {

    }

    private static final List<Runnable> NEXT_TICK = new ArrayList<>();

    public static void runNextTick(Runnable task) {
        NEXT_TICK.add(task);
    }


    public static void register() {
        ServerPlayConnectionEvents.JOIN.register(((handler, sender, server) ->
                Thirst.sync(handler.getPlayer(), Heat.drainPerSecond(handler.getPlayer()))));
        ServerPlayerEvents.AFTER_RESPAWN.register(((oldPlayer, newPlayer, alive) ->
                Thirst.sync(newPlayer, Heat.drainPerSecond(newPlayer))));
        ServerTickEvents.END_SERVER_TICK.register(SurvivalTick::tick);
    }

    private static void tick(MinecraftServer server) {
        if (!NEXT_TICK.isEmpty()) {
            List<Runnable> tasks = new ArrayList<>(NEXT_TICK);
            NEXT_TICK.clear();
            tasks.forEach(Runnable::run);
        }

        int now = server.getTicks();
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            if ((now + p.getId()) % 5 == 0) {
                Thirst.sync(p, Heat.drainPerSecond(p));
            }
            if (p.isCreative() || p.isSpectator() || !p.isAlive())
                continue;


            boolean noSprint = Thirst.get(p) <= Thirst.SPRINT_LIMIT || BodyState.cannotSprint(p);
            if (p.isSprinting() && noSprint) {
                p.setSprinting(false);
            }
            if ((now + p.getId()) % 20 == 0) {
                everySecond(p);
            }
        }
    }

    private static void everySecond(ServerPlayerEntity p) {
        int drain = Heat.drainPerSecond(p);
        int thirst = Math.max(0, Thirst.get(p) - drain);
        Thirst.set(p, thirst);

        if (thirst <= Thirst.SPRINT_LIMIT) {
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 0, true, false, true));

        }
        if (thirst == 0) {
            p.damage(p.getDamageSources().dryOut(), 1.0f);
        }
        Thirst.sync(p, drain);
    }
}
