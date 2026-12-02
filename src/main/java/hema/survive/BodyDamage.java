package hema.survive;

import hema.survive.Body.BodyPart;
import hema.survive.Body.BodyState;
import hema.survive.Body.HitLocator;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;

public final class BodyDamage {
    private BodyDamage() {
    }

    private static boolean killing;


    public static boolean intercept(ServerPlayerEntity p, DamageSource src, float amount) {
        if (killing) return false;
        if (BodyState.exempt(p)) return false;
        if (src.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false; // /kill, void
        if (amount > 0f) hit(p, src, amount);
        return true;
    }

    private static void hit(ServerPlayerEntity p, DamageSource src, float amount) {
        BodyData d = BodyData.of(p);
        d.lastSource = src;

        float raw = amount * Tuning.PERCENT_PER_DAMAGE;
        boolean armored = !src.isIn(DamageTypeTags.BYPASSES_ARMOR) || src.isOf(DamageTypes.FALL);

        for (HitLocator.Hit h : HitLocator.locate(p, src)) {
            BodyPart part = h.part();
            if (d.gone(part)) {
                if (!h.redirect()) continue;
                part = BodyPart.TORSO;
            }
            float pct = h.flat() + raw * h.mult() * part.fragility;
            if (armored) pct = absorb(p, part, pct, src);
            if (pct <= 0f) continue;
            damagePart(p, d, part, pct);
        }

        d.dirty = true;
        if (d.hp(BodyPart.HEAD) <= 0f || d.hp(BodyPart.TORSO) <= 0f) kill(p, d, src);
    }

    private static float absorb(ServerPlayerEntity p, BodyPart part, float pct, DamageSource src) {
        EquipmentSlot slot;
        switch (part) {
            case HEAD -> slot = EquipmentSlot.HEAD;
            case TORSO, RIGHT_ARM, LEFT_ARM -> slot = EquipmentSlot.CHEST;
            default -> slot = src.isOf(DamageTypes.FALL) ? EquipmentSlot.FEET : EquipmentSlot.LEGS;
        }
        ItemStack piece = p.getEquippedStack(slot);
        if (piece.isEmpty() || !(piece.getItem() instanceof ArmorItem)) return pct;
        piece.damage(Math.max(1, (int) (pct * 0.25f)), p, slot);
        return pct * (1f - Tuning.ARMOR_ABSORB);
    }

    static void damagePart(ServerPlayerEntity p, BodyData d, BodyPart part, float pct) {
        float old = d.hp(part);
        float now = Math.max(0f, old - pct);
        d.setHp(part, now);
        bloodFx(p, part, Math.min(24, 3 + (int) (pct / 2f)));

        if (part.isLimb() && old > 0f && now <= 0f) {
            if (d.prosthetic(part)) {
                d.prostheticMask &= ~part.bit();
                if (part == BodyPart.LEFT_ARM)
                    d.prostheticMask &= ~BodyData.HOOK_BIT;
                d.setBleeding(part, false);
                tell(p, "message.survive.prosthetic_broken", part);
                ModSounds.play(p, ModSounds.BONE_CRACK, 1.0f, 0.7f);
            } else {
                d.setBleeding(part, true);
                bloodFx(p, part, 30);
                tell(p, "message.survive.limb_lost", part);
                ModSounds.play(p, ModSounds.BONE_CRACK, 1.2f, 0.6f);
            }
            return;
        }

        if (old >= BodyData.CRIPPLED && now < BodyData.CRIPPLED && now > 0f) {
            tell(p, part.isVital() ? "message.survive.vital_critical" : "message.survive.limb_crippled", part);
            ModSounds.play(p, ModSounds.BONE_CRACK, 0.9f, 1.0f);
        }

        if (now > 0f && now < BodyData.CRIPPLED && !d.prosthetic(part)) {
            d.setBleeding(part, true);
        }
    }

    static void applyDirect(ServerPlayerEntity p, BodyPart part, float pct) {
        BodyData d = BodyData.of(p);
        damagePart(p, d, part, pct);
        d.dirty = true;
        if (d.hp(BodyPart.HEAD) <= 0f || d.hp(BodyPart.TORSO) <= 0f) kill(p, d, d.lastSource);
    }

    public static void kill(ServerPlayerEntity p, BodyData d, DamageSource cause) {
        if (!p.isAlive()) return;
        DamageSource src = cause != null ? cause : p.getDamageSources().genericKill();
        killing = true;
        try {
            p.damage(src, Float.MAX_VALUE);
            if (p.isAlive() && p.getHealth() >= p.getMaxHealth()) {
                p.damage(p.getDamageSources().genericKill(), Float.MAX_VALUE);
            }
        } finally {
            killing = false;
        }
        if (p.isAlive()) {
            d.setHp(BodyPart.HEAD, Math.max(d.hp(BodyPart.HEAD), 50f));
            d.setHp(BodyPart.TORSO, Math.max(d.hp(BodyPart.TORSO), 50f));
            d.blood = Math.max(d.blood, 50f);
            d.setBleeding(BodyPart.HEAD, false);
            d.setBleeding(BodyPart.TORSO, false);
            d.dirty = true;
        }
    }

    public static void heal(ServerPlayerEntity p, float hearts) {
        BodyData d = BodyData.of(p);
        float pct = hearts * Tuning.HEAL_PCT_PER_HEART;
        for (int guard = 0; guard < 12 && pct > 0.01f; guard++) {
            BodyPart worst = null;
            float worstRatio = 1f;
            for (BodyPart part : BodyPart.ALL) {
                if (d.gone(part)) continue;
                float ratio = d.hp(part) / d.max(part);
                if (ratio < worstRatio) {
                    worstRatio = ratio;
                    worst = part;
                }
            }
            if (worst == null) break;
            float add = Math.min(pct, Math.min(10f, d.max(worst) - d.hp(worst)));
            d.setHp(worst, d.hp(worst) + add);
            pct -= add;
        }
        d.blood = Math.min(BodyData.BLOOD_MAX, d.blood + hearts);
        d.dirty = true;
    }

    public static void bloodFx(ServerPlayerEntity p, BodyPart part, int count) {
        ServerWorld w = p.getServerWorld();
        double frac;
        switch (part) {
            case HEAD -> frac = 0.90;
            case TORSO, RIGHT_ARM, LEFT_ARM -> frac = 0.65;
            default -> frac = 0.25;
        }
        w.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.getDefaultState()),
                p.getX(), p.getY() + p.getHeight() * frac, p.getZ(), count, 0.20, 0.15, 0.20, 0.05);
    }

    private static void tell(ServerPlayerEntity p, String key, BodyPart part) {
        p.sendMessage(Text.translatable(key, part.displayName()), true);
    }
}
