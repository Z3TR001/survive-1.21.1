package hema.survive;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import hema.survive.Body.BodyPart;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;

import java.util.ArrayList;
import java.util.List;

public final class BodyData {
    public static final float MAX = 100f;
    public static final float PROSTHETIC_MAX = 60f;
    public static final float CRIPPLED = 25f;
    public static final float INJURED = 60f;
    public static final float BLOOD_MAX = 100f;
    public static final int HOOK_BIT = 1 << 6;

    public static final Codec<BodyData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.FLOAT.listOf().fieldOf("hp").forGetter(BodyData::hpList),
            Codec.INT.optionalFieldOf("bleed", 0).forGetter(d -> d.bleedMask),
            Codec.INT.optionalFieldOf("prosthetic", 0).forGetter(d -> d.prostheticMask),
            Codec.FLOAT.optionalFieldOf("blood", BLOOD_MAX).forGetter(d -> d.blood)
    ).apply(i, BodyData::new));

    public static final AttachmentType<BodyData> ATTACHMENT = AttachmentRegistry.<BodyData>builder()
            .persistent(CODEC)
            .initializer(BodyData::new)
            .buildAndRegister(Survive.id("body"));

    public static void init() {
    }

    public static BodyData of(PlayerEntity p) {
        return p.getAttachedOrCreate(ATTACHMENT);
    }

    private final float[] hp = new float[BodyPart.ALL.length];
    public int bleedMask;
    public int prostheticMask;
    public float blood = BLOOD_MAX;

    public boolean dirty = true;
    public DamageSource lastSource;
    public int lastUsableArms = -1;
    public final int[] bleedSeconds = new int[BodyPart.ALL.length];

    public BodyData() {
        java.util.Arrays.fill(hp, MAX);
    }

    private BodyData(List<Float> saved, int bleed, int prosthetic, float blood) {
        for (int k = 0; k < hp.length; k++) {
            hp[k] = k < saved.size() ? Math.max(0f, Math.min(MAX, saved.get(k))) : MAX;
        }
        this.bleedMask = bleed;
        this.prostheticMask = prosthetic;
        this.blood = Math.max(0f, Math.min(BLOOD_MAX, blood));
    }

    public List<Float> hpList() {
        List<Float> out = new ArrayList<>(hp.length);
        for (float v : hp) out.add(v);
        return out;
    }

    public void reset() {
        java.util.Arrays.fill(hp, MAX);
        bleedMask = 0;
        prostheticMask = 0;
        blood = BLOOD_MAX;
        java.util.Arrays.fill(bleedSeconds, 0);
        dirty = true;
    }

    public BodyData copy() {
        BodyData c = new BodyData();
        System.arraycopy(hp, 0, c.hp, 0, hp.length);
        c.bleedMask = bleedMask;
        c.prostheticMask = prostheticMask;
        c.blood = blood;
        return c;
    }

    public float hp(BodyPart p) {
        return hp[p.ordinal()];
    }

    public boolean prosthetic(BodyPart p) {
        return (prostheticMask & p.bit()) != 0;
    }

    public float max(BodyPart p) {
        return prosthetic(p) ? PROSTHETIC_MAX : MAX;
    }

    public void setHp(BodyPart p, float v) {
        hp[p.ordinal()] = Math.max(0f, Math.min(max(p), v));
        dirty = true;
    }

    public boolean bleeding(BodyPart p) {
        return (bleedMask & p.bit()) != 0;
    }

    public void setBleeding(BodyPart p, boolean b) {
        if (b) bleedMask |= p.bit();
        else bleedMask &= ~p.bit();
        dirty = true;
    }

    public boolean gone(BodyPart p) {
        return p.isLimb() && hp(p) <= 0f;
    }

    public boolean crippled(BodyPart p) {
        return hp(p) < CRIPPLED;
    }

    public boolean usableArm(BodyPart arm) {
        if (arm == BodyPart.LEFT_ARM && hook())
            return false;
        return !gone(arm) && hp(arm) >= CRIPPLED;
    }

    public int usableArms() {
        return (usableArm(BodyPart.RIGHT_ARM) ? 1 : 0) + (usableArm(BodyPart.LEFT_ARM) ? 1 : 0);
    }

    public int missingLegs() {
        return (gone(BodyPart.RIGHT_LEG) ? 1 : 0) + (gone(BodyPart.LEFT_LEG) ? 1 : 0);
    }

    public boolean anyBleeding() {
        return bleedMask != 0;
    }

    public float bleedRatePerSecond() {
        float rate = 0f;
        for (BodyPart p : BodyPart.ALL) {
            if (!bleeding(p))
                continue;
            float r = gone(p) ? Tuning.BLEED_STUMP : Tuning.BLEED_CRIPPLED;
            if (p.isVital()) r *= Tuning.BLEED_VITAL_MULT;
            rate += r;
        }
        return rate;
    }

    public int packHp(int offset) {
        int v = 0;
        for (int k = 0; k < 3; k++) {
            v |= (Math.round(hp[offset + k] * 10f) & 0x3FF) << (10 * k);
        }
        return v;
    }

    public static BodyData unpack(int hpA, int hpB, int bleed, int prosthetic, int bloodTenths) {
        List<Float> list = new ArrayList<>(6);
        for (int k = 0; k < 3; k++) list.add(((hpA >> (10 * k)) & 0x3FF) / 10f);
        for (int k = 0; k < 3; k++) list.add(((hpB >> (10 * k)) & 0x3FF) / 10f);
        return new BodyData(list, bleed, prosthetic, bloodTenths / 10f);
    }

    public boolean hook() {
        return prosthetic(BodyPart.LEFT_ARM) && (prostheticMask & HOOK_BIT) != 0;
    }
}