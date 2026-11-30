package hema.survive;

import com.mojang.blaze3d.systems.RenderSystem;
import hema.survive.Body.BodyPart;
import hema.survive.Body.ClientBody;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ArmorItem;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public final class SurviveHud {
    private SurviveHud() {
    }

    private static final Identifier DROP_FULL = Survive.id("textures/gui/thirst_full.png");
    private static final Identifier DROP_HALF = Survive.id("textures/gui/thirst_half.png");
    private static final Identifier DROP_EMPTY = Survive.id("textures/gui/thirst_empty.png");
    private static final Identifier HEAT_ICON = Survive.id("textures/gui/heat.png");

    private static final int[][] GEOMETRY = {
            {7, 0, 10, 10},
            {6, 11, 12, 16},
            {0, 11, 5, 16},
            {19, 11, 5, 16},
            {6, 28, 5, 16},
            {13, 28, 5, 16},
    };
    public static void render(DrawContext ctx, int thirst, int drain) {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity player = mc.player;
        if (player == null || mc.interactionManager == null || mc.options.hudHidden || !mc.interactionManager.hasStatusBars())
            return;

        long now = System.currentTimeMillis();
        BodyData body = ClientBody.get(player.getId());

        RenderSystem.enableBlend();
        ctx.getMatrices().push();
        ctx.getMatrices().translate(0f, 0f, 1000f);

        vignette(ctx, body, now);
        if (thirst >= 0) thirstBar(ctx, player, thirst, drain, now);
        if (SurviveClient.bodyVisible()) bodyFigure(ctx, mc, player, body, now);
        bloodMeter(ctx, mc, body, now);

        ctx.getMatrices().pop();
    }


    private static void thirstBar(DrawContext ctx, ClientPlayerEntity player, int thirst, int drain, long now) {

        int w = ctx.getScaledWindowWidth();
        int h = ctx.getScaledWindowHeight();
        int right = w / 2 + 91;
        int y = h - 49 - (player.getAir() < player.getMaxAir() ? 10 : 0);

        boolean parched = thirst <= Thirst.SPRINT_LIMIT;
        int full = thirst / 200;
        boolean half = thirst % 200 >= 100;
        for (int i = 0; i < 10; i++) {
            int x = right - i * 8 - 9;
            int dy = (parched && (int) ((now / 120 + i) % 4) == 0) ? 1 : 0;
            Identifier tex = i < full ? DROP_FULL : (i == full && half ? DROP_HALF : DROP_EMPTY);
            ctx.drawTexture(tex, x, y + dy, 0f, 0f, 9, 9, 9, 9);
        }

        if (drain >= 5 && (now / 400) % 3 != 0) {
            ctx.drawTexture(HEAT_ICON, right - 94, y, 0f, 0f, 9, 9, 9, 9);
        }
    }

    private static void bodyFigure(DrawContext ctx, MinecraftClient mc, ClientPlayerEntity p, BodyData d, long now) {
        int x = 8, y = 8;
        boolean pulse = (now / 350) % 2 == 0;

        ctx.fill(x - 3, y - 3, x + 27, y + 47, 0x66000000);

        for (BodyPart part : BodyPart.ALL) {
            int[] g = GEOMETRY[part.ordinal()];
            int px = x + g[0], py = y + g[1], pw = g[2], ph = g[3];

            if (d.gone(part)) {
                outline(ctx, px, py, pw, ph, 0x55AAAAAA);
                if (d.bleeding(part) && pulse) ctx.fill(px + pw / 2, py, px + pw / 2 + 1, py + 2, 0xFFE02020);
                continue;
            }

            float ratio = d.hp(part) / BodyData.MAX;
            int color = d.prosthetic(part) ? shade(0xFF9C6B30, 0.55f + 0.45f * ratio) : healthColor(ratio);
            ctx.fill(px, py, px + pw, py + ph, color);

            if (hasArmor(p, part)) outline(ctx, px, py, pw, ph, 0xAAD0DCE8);

            if (d.bleeding(part) && pulse) {
                ctx.fill(px + pw / 2 - 1, py + ph / 2 - 1, px + pw / 2 + 1, py + ph / 2 + 1, 0xFFE02020);
            }
        }

        int lineY = y;
        int textX = x + 32;
        for (BodyPart part : BodyPart.ALL) {
            boolean gone = d.gone(part);
            if (!gone && d.hp(part) >= d.max(part) && !d.prosthetic(part)) continue;
            Text label;
            int color;
            if (gone) {
                label = part.displayName().copy().append(Text.literal(" ")).append(Text.translatable("hud.survive.lost"));
                color = 0xFF9A9A9A;
            } else {
                int pct = Math.round(d.hp(part));
                label = part.displayName().copy().append(Text.literal(" " + pct + "%"));
                color = healthColor(d.hp(part) / BodyData.MAX);
            }
            ctx.drawText(mc.textRenderer, label, textX, lineY, color, true);
            lineY += 10;
        }
    }

    private static boolean hasArmor(ClientPlayerEntity p, BodyPart part) {
        EquipmentSlot slot;
        switch (part) {
            case HEAD -> slot = EquipmentSlot.HEAD;
            case TORSO, RIGHT_ARM, LEFT_ARM -> slot = EquipmentSlot.CHEST;
            default -> slot = EquipmentSlot.LEGS;
        }
        return p.getEquippedStack(slot).getItem() instanceof ArmorItem;
    }

    private static final int[][] DROPLET = {{3, 1}, {3, 1}, {2, 3}, {2, 3}, {1, 5}, {0, 7}, {0, 7}, {1, 5}, {2, 3}};

    private static void bloodMeter(DrawContext ctx, MinecraftClient mc, BodyData d, long now) {
        int w = ctx.getScaledWindowWidth();
        int bw = 92, bh = 22;
        int bx = w - bw - 8, by = 8;
        boolean bleeding = d.anyBleeding();
        boolean pulse = (now / 400) % 2 == 0;

        ctx.fill(bx, by, bx + bw, by + bh, 0x66000000);

        int dropColor = bleeding && pulse ? 0xFFFF5050 : 0xFFD83030;
        for (int i = 0; i < DROPLET.length; i++) {
            ctx.fill(bx + 4 + DROPLET[i][0], by + 3 + i, bx + 4 + DROPLET[i][0] + DROPLET[i][1], by + 4 + i, dropColor);
        }

        int pct = Math.round(d.blood);
        ctx.drawText(mc.textRenderer, Text.translatable("hud.survive.blood").copy().append(Text.literal(" " + pct + "%")),
                bx + 16, by + 3, 0xFFEDEDED, true);

        int barX = bx + 16, barY = by + 13, barW = 70, barH = 5;
        ctx.fill(barX - 1, barY - 1, barX + barW + 1, barY + barH + 1, 0xFF000000);
        ctx.fill(barX, barY, barX + barW, barY + barH, 0xFF2A0808);
        int fillW = Math.round(barW * Math.max(0f, Math.min(1f, d.blood / BodyData.BLOOD_MAX)));
        int barColor = d.blood < 25f ? 0xFFA01818 : d.blood < 50f ? 0xFFC02828 : 0xFFE03838;
        ctx.fill(barX, barY, barX + fillW, barY + barH, barColor);
        ctx.fill(barX, barY, barX + fillW, barY + 1, 0x55FFFFFF);

        if (bleeding && pulse) {
            ctx.drawText(mc.textRenderer, Text.translatable("hud.survive.bleeding"), bx + 16, by + bh + 3, 0xFFFF4040, true);
        }
    }

    private static void vignette(DrawContext ctx, BodyData d, long now) {
        float low = Math.max(0f, (60f - d.blood) / 60f);
        float flash = SurviveClient.hurtFlash(now);
        float head = Math.max(0f, (50f - d.hp(BodyPart.HEAD)) / 50f);

        float red = Math.min(0.75f, low * 0.6f + flash * 0.45f);
        if (red > 0.01f) edges(ctx, 0x00B01010, red);
        if (head > 0.01f) edges(ctx, 0x00000000, Math.min(0.7f, head * 0.7f));
    }

    private static void edges(DrawContext ctx, int rgb, float alpha) {
        int w = ctx.getScaledWindowWidth();
        int h = ctx.getScaledWindowHeight();
        int steps = 14, step = 4;
        for (int i = 0; i < steps; i++) {
            float f = 1f - i / (float) steps;
            int a = Math.min(255, (int) (alpha * f * f * 255f));
            if (a <= 0) continue;
            int c = (a << 24) | (rgb & 0xFFFFFF);
            ctx.fill(i * step, 0, (i + 1) * step, h, c);
            ctx.fill(w - (i + 1) * step, 0, w - i * step, h, c);
            ctx.fill(0, i * step, w, (i + 1) * step, c);
            ctx.fill(0, h - (i + 1) * step, w, h - i * step, c);
        }
    }

    private static void outline(DrawContext ctx, int x, int y, int w, int h, int color) {
        ctx.fill(x, y, x + w, y + 1, color);
        ctx.fill(x, y + h - 1, x + w, y + h, color);
        ctx.fill(x, y, x + 1, y + h, color);
        ctx.fill(x + w - 1, y, x + w, y + h, color);
    }

    private static int healthColor(float ratio) {
        ratio = Math.max(0f, Math.min(1f, ratio));
        int from, to;
        float t;
        if (ratio >= 0.5f) {
            from = 0xFFE0B030;
            to = 0xFF4CAF50;
            t = (ratio - 0.5f) / 0.5f;
        } else {
            from = 0xFFD83030;
            to = 0xFFE0B030;
            t = ratio / 0.5f;
        }
        return lerp(from, to, t);
    }

    private static int lerp(int a, int b, float t) {
        int r = (int) (((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t);
        int g = (int) (((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t);
        int bl = (int) ((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    private static int shade(int argb, float f) {
        int r = (int) (((argb >> 16) & 0xFF) * f);
        int g = (int) (((argb >> 8) & 0xFF) * f);
        int b = (int) ((argb & 0xFF) * f);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }
}
