package hema.survive;

import hema.survive.Body.BodyState;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Map;

@Environment(EnvType.CLIENT)
public final class GrappleClient {
    private GrappleClient() {
    }

    private static final Map<Integer, Vec3d> ACTIVE = new HashMap<>();

    public static boolean active(int entityId) {
        return ACTIVE.containsKey(entityId);
    }

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(GrapplePayloads.Sync.ID, (payload, context) -> {
            if (payload.active())
                ACTIVE.put(payload.entityId(), new Vec3d(payload.x(), payload.y(), payload.z()));
            else ACTIVE.remove(payload.entityId());
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ACTIVE.clear());

        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            ClientPlayerEntity p = client.player;
            if (p == null || !BodyState.view(p).hook())
                return;
            while (client.options.swapHandsKey.wasPressed()) {
                ClientPlayNetworking.send(new GrapplePayloads.Key());
            }
        });

        WorldRenderEvents.AFTER_ENTITIES.register(GrappleClient::renderRopes);
    }

    private static Vec3d handPos(PlayerEntity p, float td) {
        Vec3d base = p.getLerpedPos(td);
        double yaw = Math.toRadians(MathHelper.lerpAngleDegrees(td, p.prevBodyYaw, p.bodyYaw));
        double lx = Math.cos(yaw), lz = Math.sin(yaw);
        double fx = -Math.sin(yaw), fz = Math.cos(yaw);
        double h = p.isSneaking() ? 0.60 : 0.85;
        return base.add(lx * 0.40 + fx * 0.20, h, lz * 0.40 + fz * 0.20);
    }

    private static void renderRopes(WorldRenderContext ctx) {
        if (ACTIVE.isEmpty() || ctx.consumers() == null)
            return;
        ClientWorld world = MinecraftClient.getInstance().world;
        if (world == null)
            return;

        float td = ctx.tickCounter().getTickDelta(true);
        Vec3d cam = ctx.camera().getPos();
        MatrixStack.Entry entry = ctx.matrixStack().peek();
        VertexConsumer vc = ctx.consumers().getBuffer(RenderLayer.getLines());

        for (Map.Entry<Integer, Vec3d> en : ACTIVE.entrySet()) {
            Entity e = world.getEntityById(en.getKey());
            if (!(e instanceof PlayerEntity p))
                continue;
            Vec3d from = handPos(p, td).subtract(cam);
            Vec3d to = en.getValue().subtract(cam);
            rope(vc, entry, from, to);
            claw(vc, entry, to);
        }
    }

    private static void rope(VertexConsumer vc, MatrixStack.Entry e, Vec3d a, Vec3d b) {
        Vec3d d = b.subtract(a);
        double len = d.length();
        if (len < 0.01)
            return;
        Vec3d dir = d.multiply(1.0 / len);
        Vec3d ref = Math.abs(dir.y) > 0.9 ? new Vec3d(1, 0, 0) : new Vec3d(0, 1, 0);
        Vec3d side = dir.crossProduct(ref).normalize().multiply(0.018);
        Vec3d up = dir.crossProduct(side).normalize().multiply(0.018);
        Vec3d[] offs = {side, side.negate(), up, up.negate()};

        int segs = Math.max(1, (int) Math.ceil(len / 0.35));
        for (int i = 0; i < segs; i++) {
            Vec3d p0 = a.add(d.multiply((double) i / segs));
            Vec3d p1 = a.add(d.multiply((double) (i + 1) / segs));
            boolean link = (i & 1) == 0;
            int r = link ? 150 : 205, g = link ? 156 : 160, bl = link ? 170 : 98;
            for (Vec3d o : offs)
                line(vc, e, p0.add(o), p1.add(o), r, g, bl, dir);
        }
    }

    private static void claw(VertexConsumer vc, MatrixStack.Entry e, Vec3d c) {
        double s = 0.30;
        Vec3d x = new Vec3d(s, 0, 0), y = new Vec3d(0, s, 0), z = new Vec3d(0, 0, s);
        for (Vec3d axis : new Vec3d[]{x, y, z}) {
            line(vc, e, c.subtract(axis), c.add(axis), 226, 232, 242, axis.normalize());
        }
    }

    private static void line(VertexConsumer vc, MatrixStack.Entry e, Vec3d a, Vec3d b, int r, int g, int bl, Vec3d n) {
        vc.vertex(e, (float) a.x, (float) a.y, (float) a.z).color(r, g, bl, 255).normal(e, (float) n.x, (float) n.y, (float) n.z);
        vc.vertex(e, (float) b.x, (float) b.y, (float) b.z).color(r, g, bl, 255).normal(e, (float) n.x, (float) n.y, (float) n.z);
    }
}
