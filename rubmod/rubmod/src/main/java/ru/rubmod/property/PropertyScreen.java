package ru.rubmod.property;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import ru.rubmod.MoneyShort;
import ru.rubmod.RubModClient;

import java.util.ArrayList;
import java.util.List;

/** Меню дома: название, цена, состояние и кнопки (купить, замок, продать). */
public class PropertyScreen extends Screen {
    private static final int W = 170;

    private final PropertyMenuPayload data;
    private final List<Btn> buttons = new ArrayList<>();

    private static final class Btn {
        final String label;
        final boolean enabled;
        final Runnable action;

        Btn(String label, boolean enabled, Runnable action) {
            this.label = label;
            this.enabled = enabled;
            this.action = action;
        }
    }

    public PropertyScreen(PropertyMenuPayload data) {
        super(Text.literal(data.name()));
        this.data = data;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    protected void init() {
        buttons.clear();
        int status = data.status();
        long refund = data.price() * PropertyRules.SELL_PERCENT / 100L;

        if (status == PropertyRules.FREE) {
            buttons.add(new Btn("Купить за " + MoneyShort.fmt(data.price()),
                    RubModClient.balance >= data.price(), () -> send(PropertyRules.BUY)));
        } else if (status == PropertyRules.MINE_OPEN) {
            buttons.add(new Btn("Закрыть на замок", true, () -> send(PropertyRules.LOCK)));
            buttons.add(new Btn("Продать за " + MoneyShort.fmt(refund), true, () -> send(PropertyRules.SELL)));
        } else if (status == PropertyRules.MINE_LOCKED) {
            buttons.add(new Btn("Открыть замок", true, () -> send(PropertyRules.UNLOCK)));
            buttons.add(new Btn("Продать за " + MoneyShort.fmt(refund), true, () -> send(PropertyRules.SELL)));
        }
        if (data.admin()) {
            buttons.add(new Btn("Удалить зону (оператор)", true, () -> {
                send(PropertyRules.DELETE);
                close();
            }));
        }
        buttons.add(new Btn("Закрыть меню", true, this::close));
    }

    private void send(int action) {
        ClientPlayNetworking.send(new PropertyActionPayload(action, data.propertyId()));
    }

    private int panelHeight() {
        return 64 + buttons.size() * 20 + 6;
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);

        int h = panelHeight();
        int left = (width - W) / 2;
        int top = (height - h) / 2;
        RubModClient.roundedRect(ctx, left, top, W, h, 5, 0xFF4A4A55);
        RubModClient.roundedRect(ctx, left + 1, top + 1, W - 2, h - 2, 4, 0xFF121217);

        String title = textRenderer.trimToWidth(data.name(), W - 20);
        ctx.drawText(textRenderer, title, left + (W - textRenderer.getWidth(title)) / 2, top + 8, 0xFFFFFFFF, true);
        ctx.fill(left + 8, top + 21, left + W - 8, top + 22, 0xFF2A2A33);

        ctx.drawText(textRenderer, "Цена: " + MoneyShort.fmt(data.price()), left + 10, top + 28, 0xFFFFD34D, false);

        int status = data.status();
        if (status == PropertyRules.FREE) {
            ctx.drawText(textRenderer, "Свободно", left + 10, top + 40, RubModClient.GREEN, false);
            boolean enough = RubModClient.balance >= data.price();
            ctx.drawText(textRenderer, "Ваш баланс: " + MoneyShort.fmt(RubModClient.balance),
                    left + 10, top + 51, enough ? RubModClient.GREEN : RubModClient.RED, false);
        } else if (status == PropertyRules.MINE_OPEN) {
            ctx.drawText(textRenderer, "Ваш дом, открыт (могут обокрасть)", left + 10, top + 40,
                    RubModClient.ORANGE, false);
        } else if (status == PropertyRules.MINE_LOCKED) {
            ctx.drawText(textRenderer, "Ваш дом, закрыт на замок", left + 10, top + 40,
                    RubModClient.GREEN, false);
        } else {
            ctx.drawText(textRenderer, "Продано", left + 10, top + 40, RubModClient.GRAY, false);
        }

        for (int i = 0; i < buttons.size(); i++) {
            Btn b = buttons.get(i);
            int bx = left + 10;
            int by = top + 64 + i * 20;
            boolean hover = mouseX >= bx && mouseX < bx + W - 20 && mouseY >= by && mouseY < by + 16;
            int bg = (hover && b.enabled) ? 0xFF3A3A48 : 0xFF2A2A33;
            RubModClient.roundedRect(ctx, bx, by, W - 20, 16, 3, bg);
            int color = b.enabled ? 0xFFFFFFFF : 0xFF5A5A66;
            ctx.drawText(textRenderer, b.label, bx + (W - 20 - textRenderer.getWidth(b.label)) / 2, by + 4, color, false);
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int h = panelHeight();
        int left = (width - W) / 2;
        int top = (height - h) / 2;
        for (int i = 0; i < buttons.size(); i++) {
            Btn b = buttons.get(i);
            int bx = left + 10;
            int by = top + 64 + i * 20;
            if (mx >= bx && mx < bx + W - 20 && my >= by && my < by + 16) {
                if (b.enabled) b.action.run();
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }
}
