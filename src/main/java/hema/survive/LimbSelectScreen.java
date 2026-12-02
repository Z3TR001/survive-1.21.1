package hema.survive;

import hema.survive.Body.BodyPart;
import hema.survive.Body.BodyState;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;

@Environment(EnvType.CLIENT)
public class LimbSelectScreen extends Screen {
    private record Box(int x, int y, int w, int h) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private final Hand hand;
    private final Box[] boxes = new Box[BodyPart.ALL.length];

    public LimbSelectScreen(Hand hand) {
        super(Text.translatable("screen.survive.cut_which"));
        this.hand = hand;
    }

    @Override
    protected void init() {
        int cx = width / 2;
        int top = height / 2 - 66;
        boxes[BodyPart.HEAD.ordinal()] = new Box(cx - 11, top, 22, 22);
        boxes[BodyPart.TORSO.ordinal()] = new Box(cx - 15, top + 24, 30, 46);
        boxes[BodyPart.RIGHT_ARM.ordinal()] = new Box(cx - 29, top + 24, 12, 46);
        boxes[BodyPart.LEFT_ARM.ordinal()] = new Box(cx + 17, top + 24, 12, 46);
        boxes[BodyPart.RIGHT_LEG.ordinal()] = new Box(cx - 15, top + 72, 14, 50);
        boxes[BodyPart.LEFT_LEG.ordinal()] = new Box(cx + 1, top + 72, 14, 50);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        if (client == null || client.player == null)
            return;

        BodyData d = BodyState.view(client.player);
        BodyPart blocked = AmputatingKnife.holdingArm(client.player, hand);
        BodyPart hovered = null;

        ctx.drawCenteredTextWithShadow(textRenderer, Text.translatable("screen.survive.cut_which"),
                width / 2, height / 2 - 92, 0xFFFFFFFF);

        for (BodyPart part : BodyPart.ALL) {
            Box b = boxes[part.ordinal()];
            boolean over = b.contains(mouseX, mouseY);
            if (over) hovered = part;

            int color;
            if (d.gone(part))
                color = 0xFF3A3A3A;
            else if (part == blocked)
                color = 0xFF7A2A2A;
            else if (part.isVital())
                color = 0xFF565C68;
            else if (d.hp(part) >= BodyData.INJURED)
                color = 0xFF4FA05A;
            else if (d.hp(part) >= BodyData.CRIPPLED)
                color = 0xFFD08A30;
            else color = 0xFFC04040;

            ctx.fill(b.x, b.y, b.x + b.w, b.y + b.h, color);
            ctx.drawBorder(b.x, b.y, b.w, b.h, over && !d.gone(part) ? 0xFFFFFFFF : 0xFF111111);
            if (part == blocked)
                ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("K"), b.x + b.w / 2, b.y + b.h / 2 - 4, 0xFFFFD0D0);
        }

        if (hovered != null) {
            Text name = hovered.displayName();
            if (hovered == blocked)
                name = Text.translatable("screen.survive.holding_knife", name);
            ctx.drawCenteredTextWithShadow(textRenderer, name, width / 2, height / 2 + 66, 0xFFFFFFFF);
        }
        ctx.drawCenteredTextWithShadow(textRenderer, Text.translatable("screen.survive.cut_hint"),
                width / 2, height / 2 + 80, 0xFFAAAAAA);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && client != null && client.player != null) {
            BodyData d = BodyState.view(client.player);
            for (BodyPart part : BodyPart.ALL) {
                if (boxes[part.ordinal()].contains(mouseX, mouseY)) {
                    if (d.gone(part))
                        return true;
                    ClientPlayNetworking.send(new KnifePayload.Cut(part.ordinal(), hand == Hand.MAIN_HAND ? 0 : 1));
                    close();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
