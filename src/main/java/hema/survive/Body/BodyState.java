package hema.survive.Body;

import hema.survive.BodyData;
import net.minecraft.entity.player.PlayerEntity;

public final class BodyState {
    private BodyState() {
    }

    public static BodyData view(PlayerEntity p) {
        return p.getWorld().isClient ? ClientBody.get(p.getId()) : BodyData.of(p);
    }

    public static boolean exempt(PlayerEntity p) {
        return p.isCreative() || p.isSpectator();
    }

    public static int usableArms(PlayerEntity p) {
        return view(p).usableArms();
    }

    public static boolean mainHandLocked(PlayerEntity p) {
        return !exempt(p) && view(p).usableArms() == 0;
    }

    public static boolean offHandLocked(PlayerEntity p) {
        return !exempt(p) && view(p).usableArms() <= 1;
    }

    public static boolean oneLegged(PlayerEntity p) {
        return !exempt(p) && view(p).missingLegs() == 1;
    }

    public static boolean legless(PlayerEntity p) {
        return !exempt(p) && view(p).missingLegs() == 2;
    }

    public static boolean cannotSprint(PlayerEntity p) {
        if (exempt(p)) return false;
        BodyData d = view(p);
        return d.missingLegs() > 0 || d.crippled(BodyPart.RIGHT_LEG) || d.crippled(BodyPart.LEFT_LEG)
                || d.hp(BodyPart.TORSO) < 30f;
    }
}
