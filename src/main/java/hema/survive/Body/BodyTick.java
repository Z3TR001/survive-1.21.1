package hema.survive.Body;

import hema.survive.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public final class BodyTick {
    private BodyTick() {

    }

    private static final Identifier MOD_SPEED = Survive.id("body_speed");
    private static final Identifier MOD_JUMP = Survive.id("body_jump");
    private static final Identifier MOD_MINE = Survive.id("body_mine");
    private static final Identifier MOD_ATTACK = Survive.id("body_attack");

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(BodyTick::tick);

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayerEntity p = handler.getPlayer();
            sendTo(p, p, BodyData.of(p));
        });

        ServerPlayerEvents.AFTER_RESPAWN.register((oldP, newP, alive) -> {
            BodyData d = BodyData.of(newP);
            d.dirty = true;
            sendTo(newP, newP, d);
        });

        EntityTrackingEvents.START_TRACKING.register((tracked, viewer) -> {
            if (tracked instanceof ServerPlayerEntity target)
                sendTo(viewer, target, BodyData.of(target));
        });
    }

    private static void sendTo(ServerPlayerEntity viewer, ServerPlayerEntity subject, BodyData d) {
        if (ServerPlayNetworking.canSend(viewer, BodyPayload.ID)) {
            ServerPlayNetworking.send(viewer, BodyPayload.of(subject.getId(), d));
        }
    }

    private static void broadcast(ServerPlayerEntity p, BodyData d) {
        sendTo(p, p, d);
        for (ServerPlayerEntity viewer : PlayerLookup.tracking(p))
            sendTo(viewer, p, d);
        d.dirty = false;
    }

    private static void tick(MinecraftServer server) {
        int now = server.getTicks();
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            if (!p.isAlive())
                continue;

            BodyData d = BodyData.of(p);

            if (BodyState.exempt(p)) {
                clearModifiers(p);
                if (d.dirty)
                    broadcast(p, d);
                continue;
            }

            if ((now + p.getId()) % 20 == 0)
                second(p, d);

            if (!p.isAlive())
                continue;

            dropWhatYouCannotHold(p, d);

            if (d.dirty) {
                applyModifiers(p, d);
                broadcast(p, d);
            }
        }
    }

    private static void dropWhatYouCannotHold(ServerPlayerEntity p, BodyData d) {
        int usable = d.usableArms();
        if (d.lastUsableArms >= 0 && usable < d.lastUsableArms) {
            PlayerInventory inv = p.getInventory();
            if (usable == 0)
                SlotLock.throwOut(p, inv, inv.selectedSlot);
            if (usable <= 1)
                SlotLock.throwOut(p, inv, SlotLock.OFF_HAND_INDEX);
        }
        d.lastUsableArms = usable;
    }

    private static void second(ServerPlayerEntity p, BodyData d) {
        for (BodyPart part : BodyPart.ALL) {
            int i = part.ordinal();
            if (!d.bleeding(part)) {
                d.bleedSeconds[i] = 0;
                continue;
            }
            if (d.gone(part))
                continue;
            int limit = part.isVital() ? Tuning.CLOT_VITAL_SECONDS : Tuning.CLOT_SECONDS;
            if (++d.bleedSeconds[i] >= limit) {
                d.setBleeding(part, false);
                d.bleedSeconds[i] = 0;
                p.sendMessage(Text.translatable("message.survive.clotted", part.displayName()), true);
            }
        }

        boolean fed = p.getHungerManager().getFoodLevel() >= 14 && Thirst.get(p) >= Thirst.SPRINT_LIMIT;
        float before = d.blood;

        float rate = d.bleedRatePerSecond();
        if (rate > 0f) {
            d.blood = Math.max(0f, d.blood - rate);
            d.dirty = true;
            for (BodyPart part : BodyPart.ALL) {
                if (d.bleeding(part))
                    BodyDamage.bloodFx(p, part, d.gone(part) ? 3 : 1);
            }
            if (d.blood <= 0f) {
                BodyDamage.kill(p, d, ModDamage.bleed(p.getServerWorld()));
                return;
            }
            if (before >= 50f && d.blood < 50f) {
                p.sendMessage(Text.translatable("message.survive.blood_low"), true);
            } else if (before >= 25f && d.blood < 25f) {
                p.sendMessage(Text.translatable("message.survive.blood_critical"), true);
            }
        } else if (fed && d.blood < BodyData.BLOOD_MAX) {
            d.blood = Math.min(BodyData.BLOOD_MAX, d.blood + Tuning.BLOOD_REGEN);
            d.dirty = true;
        }

        if (fed) {
            boolean healed = false;
            for (BodyPart part : BodyPart.ALL) {
                if (d.gone(part) || d.bleeding(part))
                    continue;
                if (d.hp(part) >= d.max(part))
                    continue;
                float gain = Tuning.REGEN_PCT_PER_SEC * ((part.isVital()) ? 1.5f : 1f);
                d.setHp(part, d.hp(part) + gain);
                healed = true;
            }
            if (healed)
                p.addExhaustion(Tuning.REGEN_EXHAUSTION);
        }

        if (d.blood < 30f && p.getRandom().nextInt(8) == 0)
            dizzy(p);
        else if (d.hp(BodyPart.HEAD) < 35f && p.getRandom().nextInt(12) == 0)
            dizzy(p);
    }

    private static void dizzy(ServerPlayerEntity p) {
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.NAUSEA, 100, 0, false, false, false));
    }

    private static void applyModifiers(ServerPlayerEntity p, BodyData d) {
        double speed = 0, jump = 0;

        int missing = d.missingLegs();
        if (missing == 2) {
            jump = -1.0;
        } else if (missing == 1) {
            BodyPart other = d.gone(BodyPart.RIGHT_LEG) ? BodyPart.LEFT_LEG : BodyPart.RIGHT_LEG;
            speed -= 0.20 + legSpeedPenalty(d, other) * 0.5;
            jump -= legJumpPenalty(d, other) * 0.5;
        } else {
            speed -= (legSpeedPenalty(d, BodyPart.RIGHT_LEG) + legSpeedPenalty(d, BodyPart.LEFT_LEG)) / 2.0;
            jump -= (legJumpPenalty(d, BodyPart.RIGHT_LEG) + legJumpPenalty(d, BodyPart.LEFT_LEG)) / 2.0;
        }

        float torso = d.hp(BodyPart.TORSO);
        if (torso < 30f)
            speed -= 0.20;
        else if (torso < 60f)
            speed -= 0.07;

        if (d.blood < 30f)
            speed -= 0.20;
        else if (d.blood < 50f)
            speed -= 0.08;

        double armPenalty = armPenalty(d, BodyPart.RIGHT_ARM) + armPenalty(d, BodyPart.LEFT_ARM);
        double mine = -Math.min(0.9, armPenalty * 0.7);
        double attack = -Math.min(0.9, armPenalty * 0.6);

        speed = Math.max(-0.85, speed);

        setMod(p, EntityAttributes.GENERIC_MOVEMENT_SPEED, MOD_SPEED, speed);
        setMod(p, EntityAttributes.GENERIC_JUMP_STRENGTH, MOD_JUMP, jump);
        setMod(p, EntityAttributes.PLAYER_BLOCK_BREAK_SPEED, MOD_MINE, mine);
        setMod(p, EntityAttributes.GENERIC_ATTACK_DAMAGE, MOD_ATTACK, attack);
    }

    private static double legSpeedPenalty(BodyData d, BodyPart leg) {
        double pen = d.prosthetic(leg) ? 0.15 : 0.0;
        float hp = d.hp(leg);
        if (hp < BodyData.CRIPPLED)
            pen += 0.40;
        else if (hp < BodyData.INJURED)
            pen += 0.15;
        return pen;
    }

    private static double legJumpPenalty(BodyData d, BodyPart leg) {
        float hp = d.hp(leg);
        if (hp < BodyData.CRIPPLED)
            return 0.30;
        if (hp < BodyData.INJURED)
            return 0.10;
        return 0.0;
    }

    private static double armPenalty(BodyData d, BodyPart arm) {
        float hp = d.hp(arm);
        double pen = d.prosthetic(arm) ? 0.10 : 0.0;
        if (d.gone(arm) || hp < BodyData.CRIPPLED)
            pen += 0.50;
        else if (hp < BodyData.INJURED)
            pen += 0.15;
        return pen;
    }

    private static void clearModifiers(ServerPlayerEntity p) {
        setMod(p, EntityAttributes.GENERIC_MOVEMENT_SPEED, MOD_SPEED, 0);
        setMod(p, EntityAttributes.GENERIC_JUMP_STRENGTH, MOD_JUMP, 0);
        setMod(p, EntityAttributes.PLAYER_BLOCK_BREAK_SPEED, MOD_MINE, 0);
        setMod(p, EntityAttributes.GENERIC_ATTACK_DAMAGE, MOD_ATTACK, 0);
    }

    private static void setMod(ServerPlayerEntity p, RegistryEntry<EntityAttribute> attr, Identifier id, double value) {
        EntityAttributeInstance inst = p.getAttributeInstance(attr);
        if (inst == null)
            return;

        EntityAttributeModifier cur = inst.getModifier(id);
        if (value == 0.0) {
            if (cur != null)
                inst.removeModifier(id);
            return;
        }

        if (cur != null && cur.value() == value)
            return;

        inst.removeModifier(id);
        inst.addTemporaryModifier(new EntityAttributeModifier(id, value, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }
}