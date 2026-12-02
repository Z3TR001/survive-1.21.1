package hema.survive.Body;

import hema.survive.Tuning;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.mob.SpiderEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class HitLocator {
    private HitLocator() {
    }


    public record Hit(BodyPart part, float flat, float mult, boolean redirect) {
        static Hit aimed(BodyPart p) {
            return new Hit(p, 0f, 1f, true);
        }
    }

    public static List<Hit> locate(ServerPlayerEntity p, DamageSource src) {
        Random r = p.getRandom();
        List<Hit> out = new ArrayList<>(6);

        if (src.isOf(DamageTypes.FALL)) {
            boolean rightWorse = r.nextBoolean();
            out.add(new Hit(BodyPart.RIGHT_LEG, Tuning.FALL_FLAT, rightWorse ? 1.25f : 0.90f, false));
            out.add(new Hit(BodyPart.LEFT_LEG, Tuning.FALL_FLAT, rightWorse ? 0.90f : 1.25f, false));
            return out;
        }

        if (src.isOf(DamageTypes.FLY_INTO_WALL)) {
            out.add(new Hit(BodyPart.HEAD, 0f, 0.7f, false));
            out.add(new Hit(BodyPart.TORSO, 0f, 0.7f, false));
            return out;
        }

        if (src.isIn(DamageTypeTags.IS_EXPLOSION) || src.isOf(DamageTypes.LIGHTNING_BOLT)) {
            for (BodyPart part : BodyPart.ALL) {
                float m = 0.7f + r.nextFloat() * 0.4f;
                if (part == BodyPart.HEAD) m *= 0.7f;
                out.add(new Hit(part, 0f, m, false));
            }
            return out;
        }

        if (src.isIn(DamageTypeTags.IS_FIRE)) {
            out.add(new Hit(BodyPart.TORSO, 0f, 0.6f, false));
            out.add(new Hit(BodyPart.RIGHT_LEG, 0f, 0.6f, false));
            out.add(new Hit(BodyPart.LEFT_LEG, 0f, 0.6f, false));
            return out;
        }

        if (src.isOf(DamageTypes.DRY_OUT) || src.isOf(DamageTypes.STARVE)) {
            out.add(new Hit(BodyPart.TORSO, 0f, 0.45f, false));
            return out;
        }

        if (src.isOf(DamageTypes.FALLING_ANVIL) || src.isOf(DamageTypes.FALLING_BLOCK)
                || src.isOf(DamageTypes.FALLING_STALACTITE)) {
            out.add(Hit.aimed(r.nextInt(10) < 6 ? BodyPart.HEAD : BodyPart.TORSO));
            return out;
        }

        if (src.getSource() instanceof ProjectileEntity proj) {
            Vec3d from = proj.getPos();
            BodyPart part = fromRay(p, from, from.add(proj.getVelocity()), 0.35);
            out.add(Hit.aimed(part != null ? part : any(r)));
            return out;
        }

        Entity attacker = src.getAttacker();

        if (attacker instanceof PlayerEntity pa && src.getSource() == attacker) {
            Vec3d from = pa.getEyePos();
            BodyPart part = fromRay(p, from, from.add(pa.getRotationVec(1.0f).multiply(6.0)), 0.1);
            out.add(Hit.aimed(part != null ? part : any(r)));
            return out;
        }

        if (attacker instanceof ZombieEntity) {
            out.add(Hit.aimed(pick(r, 0, 40, 30, 30, 0, 0)));
            return out;
        }

        if (attacker instanceof SpiderEntity) {
            out.add(Hit.aimed(pick(r, 10, 20, 0, 0, 35, 35)));
            return out;
        }

        if (attacker instanceof LivingEntity) {
            out.add(Hit.aimed(any(r)));
            return out;
        }

        out.add(Hit.aimed(any(r)));
        return out;
    }

    private static BodyPart any(Random r) {
        return pick(r, 10, 40, 15, 15, 10, 10);
    }

    private static BodyPart pick(Random r, int head, int torso, int rArm, int lArm, int rLeg, int lLeg) {
        int n = r.nextInt(head + torso + rArm + lArm + rLeg + lLeg);
        if ((n -= head) < 0) return BodyPart.HEAD;
        if ((n -= torso) < 0) return BodyPart.TORSO;
        if ((n -= rArm) < 0) return BodyPart.RIGHT_ARM;
        if ((n -= lArm) < 0) return BodyPart.LEFT_ARM;
        if ((n -= rLeg) < 0) return BodyPart.RIGHT_LEG;
        return BodyPart.LEFT_LEG;
    }

    private static BodyPart fromRay(ServerPlayerEntity p, Vec3d from, Vec3d to, double grow) {
        Optional<Vec3d> hit = p.getBoundingBox().expand(grow).raycast(from, to);
        if (hit.isEmpty()) return null;
        return zone(p, hit.get());
    }

    private static BodyPart zone(ServerPlayerEntity p, Vec3d v) {
        EntityPose pose = p.getPose();
        if (pose != EntityPose.STANDING && pose != EntityPose.CROUCHING) return null;

        double rel = (v.y - p.getY()) / Math.max(0.1, p.getHeight());
        double yaw = Math.toRadians(p.getBodyYaw());
        double lateral = (v.x - p.getX()) * -Math.cos(yaw) + (v.z - p.getZ()) * -Math.sin(yaw);

        if (rel >= 0.80) return BodyPart.HEAD;
        if (rel >= 0.42) {
            if (Math.abs(lateral) > 0.22) return lateral > 0 ? BodyPart.RIGHT_ARM : BodyPart.LEFT_ARM;
            return BodyPart.TORSO;
        }
        return lateral >= 0 ? BodyPart.RIGHT_LEG : BodyPart.LEFT_LEG;
    }

    public static BodyPart aimedLimb(ServerPlayerEntity target, PlayerEntity from) {
        Vec3d eye = from.getEyePos();
        BodyPart part = fromRay(target, eye, eye.add(from.getRotationVec(1.0f).multiply(6.0)), 0.1);
        return part != null && part.isLimb() ? part : null;
    }
}