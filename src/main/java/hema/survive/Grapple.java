package hema.survive;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

public final class Grapple {
    private Grapple() {
    }

    private static final double RANGE = 36.0;
    private static final double SPEED = 0.7;
    private static final double REACH = 1.6;
    private static final int MAX_TICKS = 160;
    private static final int STUCK_TICKS = 15;

    private static final class State {
        Vec3d target;
        RegistryKey<World> world;
        int ticks;
        int stuck;
        double lastDist = Double.MAX_VALUE;
    }

    private static final Map<UUID, State> ACTIVE = new HashMap<>();

    public static boolean active(ServerPlayerEntity p) {
        return ACTIVE.containsKey(p.getUuid());
    }

    public static void register() {
        ServerPlayNetworking.registerGlobalReceiver(GrapplePayloads.Key.ID, (payload, ctx) ->
                ctx.server().execute(() -> toggle(ctx.player())));

        ServerTickEvents.END_SERVER_TICK.register(Grapple::tick);

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                ACTIVE.remove(handler.getPlayer().getUuid()));

        EntityTrackingEvents.START_TRACKING.register((tracked, viewer) -> {
            if (tracked instanceof ServerPlayerEntity target) {
                State s = ACTIVE.get(target.getUuid());
                if (s != null) sendTo(viewer, target, true, s.target);
            }
        });
    }

    private static void toggle(ServerPlayerEntity p) {
        if (!p.isAlive() || p.isSpectator() || !BodyData.of(p).hook())
            return;

        State cur = ACTIVE.remove(p.getUuid());
        if (cur != null) {
            stop(p, cur);
            return;
        }

        HitResult hit = p.raycast(RANGE, 0.0f, false);
        if (hit.getType() != HitResult.Type.BLOCK) {
            p.sendMessage(Text.translatable("message.survive.hook_miss"), true);
            return;
        }

        State s = new State();
        s.target = hit.getPos();
        s.world = p.getServerWorld().getRegistryKey();
        ACTIVE.put(p.getUuid(), s);
        ModSounds.play(p, SoundEvents.ITEM_CROSSBOW_SHOOT, 1.0f, 0.8f);
        announce(p, true, s.target);
    }

    private static void stop(ServerPlayerEntity p, State s) {
        ModSounds.play(p, SoundEvents.BLOCK_CHAIN_HIT, 1.0f, 1.2f);
        announce(p, false, s.target);
    }

    private static void tick(MinecraftServer server) {
        if (ACTIVE.isEmpty())
            return;

        Iterator<Map.Entry<UUID, State>> it = ACTIVE.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, State> en = it.next();
            State s = en.getValue();
            ServerPlayerEntity p = server.getPlayerManager().getPlayer(en.getKey());
            if (p == null) {
                it.remove();
                continue;
            }
            if (!p.isAlive() || p.isSpectator() || p.hasVehicle() || !BodyData.of(p).hook()
                    || p.getServerWorld().getRegistryKey() != s.world) {
                it.remove();
                stop(p, s);
                continue;
            }

            Vec3d chest = p.getPos().add(0, p.getHeight() * 0.6, 0);
            Vec3d to = s.target.subtract(chest);
            double dist = to.length();

            if (dist <= REACH || ++s.ticks > MAX_TICKS) {
                p.setVelocity(p.getVelocity().multiply(0.25));
                p.velocityModified = true;
                it.remove();
                stop(p, s);
                continue;
            }

            if (dist > s.lastDist - 0.05) {
                if (++s.stuck > STUCK_TICKS) {
                    it.remove();
                    stop(p, s);
                    continue;
                }
            } else {
                s.stuck = 0;
            }
            s.lastDist = dist;

            p.setVelocity(to.normalize().multiply(SPEED));
            p.velocityModified = true;
            p.fallDistance = 0.0f;
        }
    }

    private static void announce(ServerPlayerEntity p, boolean active, Vec3d target) {
        sendTo(p, p, active, target);
        for (ServerPlayerEntity viewer : PlayerLookup.tracking(p))
            sendTo(viewer, p, active, target);
    }

    private static void sendTo(ServerPlayerEntity viewer, ServerPlayerEntity subject, boolean active, Vec3d t) {
        if (ServerPlayNetworking.canSend(viewer, GrapplePayloads.Sync.ID)) {
            ServerPlayNetworking.send(viewer, new GrapplePayloads.Sync(subject.getId(), active, t.x, t.y, t.z));
        }
    }
}