package hema.survive;

import hema.survive.Body.BodyPart;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;

public final class BodyTreat {
    private BodyTreat() {
    }

    public enum Kind {
        BANDAGE("message.survive.bandaged", SoundEvents.BLOCK_WOOL_PLACE),
        SPLINT("message.survive.splinted", SoundEvents.BLOCK_WOOD_PLACE),
        PROSTHETIC_ARM("message.survive.prosthetic_fitted", SoundEvents.BLOCK_ANVIL_PLACE),
        PROSTHETIC_LEG("message.survive.prosthetic_fitted", SoundEvents.BLOCK_ANVIL_PLACE),
        GRAPPLING_HOOK("message.survive.hook_fitted", SoundEvents.BLOCK_ANVIL_PLACE);

        public final String doneKey;
        public final SoundEvent sound;

        Kind(String doneKey, SoundEvent sound) {
            this.doneKey = doneKey;
            this.sound = sound;
        }
    }

    public static BodyPart target(Kind kind, BodyData d) {
        switch (kind) {
            case BANDAGE: {
                BodyPart worst = null;
                for (BodyPart part : BodyPart.ALL) {
                    if (!d.bleeding(part))
                        continue;
                    if (worst == null || d.hp(part) < d.hp(worst))
                        worst = part;
                }
                return worst;
            }
            case SPLINT: {
                BodyPart worst = null;
                for (BodyPart part : BodyPart.ALL) {
                    if (!part.isLimb() || d.gone(part) || d.hp(part) >= BodyData.INJURED)
                        continue;
                    if (worst == null || d.hp(part) < d.hp(worst))
                        worst = part;
                }
                return worst;
            }
            case PROSTHETIC_ARM:
                return firstStump(d, BodyPart.RIGHT_ARM, BodyPart.LEFT_ARM);
            case PROSTHETIC_LEG:
                return firstStump(d, BodyPart.RIGHT_LEG, BodyPart.LEFT_LEG);
            case GRAPPLING_HOOK:
                return (d.gone(BodyPart.LEFT_ARM) && !d.bleeding(BodyPart.LEFT_ARM)) ? BodyPart.LEFT_ARM : null;
        }
        return null;
    }

    private static BodyPart firstStump(BodyData d, BodyPart a, BodyPart b) {
        for (BodyPart part : new BodyPart[]{a, b}) {
            if (d.gone(part) && !d.bleeding(part))
                return part;
        }
        return null;
    }

    public static String whyNot(Kind kind, BodyData d) {
        if (kind == Kind.GRAPPLING_HOOK && d.gone(BodyPart.LEFT_ARM) && d.bleeding(BodyPart.LEFT_ARM)) {
            return "message.survive.stump_bleeding";
        }
        if (kind == Kind.PROSTHETIC_ARM || kind == Kind.PROSTHETIC_LEG) {
            BodyPart a = kind == Kind.PROSTHETIC_ARM ? BodyPart.RIGHT_ARM : BodyPart.RIGHT_LEG;
            BodyPart b = kind == Kind.PROSTHETIC_ARM ? BodyPart.LEFT_ARM : BodyPart.LEFT_LEG;
            if ((d.gone(a) && d.bleeding(a)) || (d.gone(b) && d.bleeding(b))) {
                return "message.survive.stump_bleeding";
            }
        }
        return "message.survive.nothing_to_treat";
    }

    public static BodyPart treat(Kind kind, ServerPlayerEntity target) {
        BodyData d = BodyData.of(target);
        BodyPart part = target(kind, d);
        if (part == null)
            return null;

        switch (kind) {
            case BANDAGE -> {
                d.setBleeding(part, false);
                if (!d.gone(part))
                    d.setHp(part, d.hp(part) + Tuning.BANDAGE_HEAL);
            }
            case SPLINT -> {
                d.setHp(part, d.hp(part) + Tuning.SPLINT_HEAL);
                d.setBleeding(part, false);
            }
            case PROSTHETIC_ARM, PROSTHETIC_LEG -> {
                d.prostheticMask |= part.bit();
                if (part == BodyPart.LEFT_ARM)
                    d.prostheticMask &= ~BodyData.HOOK_BIT;
                d.setBleeding(part, false);
                d.setHp(part, BodyData.PROSTHETIC_MAX);
            }

            case GRAPPLING_HOOK -> {
                d.prostheticMask |= part.bit() | BodyData.HOOK_BIT;
                d.setBleeding(part, false);
                d.setHp(part, BodyData.PROSTHETIC_MAX);
            }
        }
        d.dirty = true;
        ModSounds.play(target, kind.sound, 1.0f, 1.0f);
        return part;
    }
}