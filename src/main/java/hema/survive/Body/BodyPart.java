package hema.survive.Body;

import net.minecraft.text.Text;

public enum BodyPart {

    HEAD("head", 1.30f),
    TORSO("torso", 0.70f),
    RIGHT_ARM("right_arm", 1.00f),
    LEFT_ARM("left_arm", 1.00f),
    RIGHT_LEG("right_leg", 1.00f),
    LEFT_LEG("left_leg", 1.00f);

    public static final BodyPart[] ALL = values();

    public final String key;
    public final float fragility;

    BodyPart(String key, float fragility) {
        this.key = key;
        this.fragility = fragility;
    }

    public int bit() {
        return 1 << ordinal();
    }

    public boolean isArm() {
        return this == RIGHT_ARM || this == LEFT_ARM;
    }

    public boolean isLeg() {
        return this == RIGHT_LEG || this == LEFT_LEG;
    }

    public boolean isLimb() {
        return isArm() || isLeg();
    }

    public boolean isVital() {
        return this == HEAD || this == TORSO;
    }

    public Text displayName() {
        return Text.translatable("body.survive." + key);
    }

    public static BodyPart byKey(String s) {
        for (BodyPart p : ALL) {
            if (p.key.equalsIgnoreCase(s)) return p;
        }
        return null;
    }
}