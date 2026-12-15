package ru.rubmod;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import ru.rubmod.property.PropertyMenuPayload;
import ru.rubmod.property.PropertyScreen;
import ru.rubmod.property.ZoneCreateScreen;
import ru.rubmod.property.ZoneMenuPayload;

public class RubModClient implements ClientModInitializer {
    public static long balance = 0L;
    public static long debt = 0L;
    public static long credit = 0L;
    public static long earnedToday = 0L;
    public static long earnedYesterday = 0L;
    // банк (приходит с сервера)
    public static long bankMinDue = 0L;
    public static int bankDaysLeft = 0;
    public static int bankOverdue = 0;
    public static long bankLimit = 0L;

    public static final int GREEN = 0xFF55FF55;
    public static final int ORANGE = 0xFFFFA81F;  // долг: жёлто-оранжевый
    public static final int RED = 0xFFFF5555;     // кредит
    public static final int GRAY = 0xFF8A8A96;

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(SyncPayload.ID, (payload, context) -> {
            balance = payload.balance();
            debt = payload.debt();
            credit = payload.credit();
            earnedToday = payload.earnedToday();
            earnedYesterday = payload.earnedYesterday();
        });

        ClientPlayNetworking.registerGlobalReceiver(BankSyncPayload.ID, (payload, context) -> {
            bankMinDue = payload.minDue();
            bankDaysLeft = payload.daysLeft();
            bankOverdue = payload.overdueDays();
            bankLimit = payload.limit();
        });

        // Меню домов и окно создания зон
        ClientPlayNetworking.registerGlobalReceiver(PropertyMenuPayload.ID, (payload, context) ->
                MinecraftClient.getInstance().setScreen(new PropertyScreen(payload)));
        ClientPlayNetworking.registerGlobalReceiver(ZoneMenuPayload.ID, (payload, context) ->
                MinecraftClient.getInstance().setScreen(new ZoneCreateScreen(payload)));

        PhoneItem.CLIENT_OPEN = () -> MinecraftClient.getInstance().setScreen(new PhoneScreen());

        HudRenderCallback.EVENT.register((drawContext, tickCounter) -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.options.hudHidden || mc.textRenderer == null) {
                return;
            }
            drawCard(drawContext, mc.textRenderer, 6, 6);
        });
    }

    /** Банковская карта: баланс всегда, долг и кредит только когда есть. */
    private static void drawCard(DrawContext ctx, TextRenderer font, int x, int y) {
        String balanceText = "Баланс: " + MoneyShort.fmt(balance);
        String debtText = "Долг: " + MoneyShort.fmt(debt);
        String creditText = "Кредит: " + MoneyShort.fmt(credit);

        int rows = 1 + (debt > 0 ? 1 : 0) + (credit > 0 ? 1 : 0);
        int textW = font.getWidth(balanceText);
        if (debt > 0) textW = Math.max(textW, font.getWidth(debtText));
        if (credit > 0) textW = Math.max(textW, font.getWidth(creditText));

        // ширина подстраивается под самую длинную строку
        int w = Math.max(132, textW + 14);
        int h = 22 + rows * 11 + 4;

        roundedRect(ctx, x, y, w, h, 4, 0xFF4A4A55);            // рамка
        roundedRect(ctx, x + 1, y + 1, w - 2, h - 2, 3, 0xFF121217); // корпус
        ctx.fill(x + 4, y + 1, x + w - 4, y + 2, 0xFF2A2A33);     // блик сверху

        ctx.drawText(font, "РУБ БАНК", x + 7, y + 6, GRAY, false);

        // чип
        int cx = x + w - 25;
        int cy = y + 5;
        ctx.fill(cx, cy, cx + 16, cy + 11, 0xFFC9A54A);
        int line = 0xFF8F7230;
        ctx.fill(cx + 5, cy, cx + 6, cy + 11, line);
        ctx.fill(cx + 10, cy, cx + 11, cy + 11, line);
        ctx.fill(cx, cy + 3, cx + 16, cy + 4, line);
        ctx.fill(cx, cy + 7, cx + 16, cy + 8, line);

        int ty = y + 21;
        ctx.drawText(font, balanceText, x + 7, ty, GREEN, true);
        if (debt > 0) {
            ty += 11;
            ctx.drawText(font, debtText, x + 7, ty, ORANGE, true);
        }
        if (credit > 0) {
            ty += 11;
            ctx.drawText(font, creditText, x + 7, ty, RED, true);
        }
    }

    /** Прямоугольник со скруглёнными углами (радиус r). */
    public static void roundedRect(DrawContext ctx, int x, int y, int w, int h, int r, int color) {
        for (int i = 0; i < h; i++) {
            int edge = Math.min(i, h - 1 - i);
            int inset = 0;
            if (edge < r) {
                double dy = r - edge - 0.5;
                double dx = Math.sqrt(r * r - dy * dy);
                inset = (int) Math.round(r - dx);
            }
            ctx.fill(x + inset, y + i, x + w - inset, y + i + 1, color);
        }
    }
}
