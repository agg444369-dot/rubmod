package ru.rubmod;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;

public class PhoneScreen extends Screen {
    private static final int W = 124;
    private static final int H = 190;

    public PhoneScreen() {
        super(Text.literal("Телефон"));
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);

        TextRenderer font = this.textRenderer;
        int x = (this.width - W) / 2;
        int y = (this.height - H) / 2;

        // корпус
        RubModClient.roundedRect(ctx, x, y, W, H, 8, 0xFF50505C);
        RubModClient.roundedRect(ctx, x + 1, y + 1, W - 2, H - 2, 7, 0xFF0B0B0E);
        // экран
        RubModClient.roundedRect(ctx, x + 6, y + 14, W - 12, H - 24, 4, 0xFF14171E);
        // динамик
        RubModClient.roundedRect(ctx, x + W / 2 - 10, y + 6, 20, 3, 1, 0xFF2A2A33);

        int left = x + 12;
        int ty = y + 20;

        ctx.drawText(font, "Мои финансы", left, ty, 0xFFFFFFFF, true);
        ty += 14;

        ctx.drawText(font, "Заработок за день", left, ty, RubModClient.GRAY, false);
        ty += 11;
        ctx.drawText(font, "Сегодня: " + Money.fmt(RubModClient.earnedToday), left, ty, RubModClient.GREEN, true);
        ty += 11;
        ctx.drawText(font, "Вчера: " + Money.fmt(RubModClient.earnedYesterday), left, ty, 0xFFCCCCCC, true);
        ty += 15;

        ctx.fill(left, ty - 4, x + W - 12, ty - 3, 0xFF2A2D36);

        ctx.drawText(font, "Баланс: " + Money.fmt(RubModClient.balance), left, ty, RubModClient.GREEN, true);
        ty += 11;
        ctx.drawText(font, "Долг: " + Money.fmt(RubModClient.debt), left, ty,
                RubModClient.debt > 0 ? RubModClient.ORANGE : RubModClient.GRAY, true);
        ty += 11;
        ctx.drawText(font, "Кредит: " + Money.fmt(RubModClient.credit), left, ty,
                RubModClient.credit > 0 ? RubModClient.RED : RubModClient.GRAY, true);
        ty += 16;

        for (OrderedText line : font.wrapLines(
                Text.literal("Расходы, налоги, проценты и репутация появятся позже."), W - 26)) {
            ctx.drawText(font, line, left, ty, 0xFF6C6F7A, false);
            ty += 10;
        }
    }
}
