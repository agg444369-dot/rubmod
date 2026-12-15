package ru.rubmod.property;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import ru.rubmod.RubModClient;

/** Окно оператора: название и цена нового дома. Работает без команд. */
public class ZoneCreateScreen extends Screen {
    private static final int W = 190;
    private static final int H = 134;

    private final ZoneMenuPayload data;
    private final StringBuilder name = new StringBuilder();
    private final StringBuilder price = new StringBuilder("50000");
    private int focus = 0; // 0 = название, 1 = цена

    public ZoneCreateScreen(ZoneMenuPayload data) {
        super(Text.literal("Новая недвижимость"));
        this.data = data;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private int left() { return (width - W) / 2; }
    private int top() { return (height - H) / 2; }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);

        int left = left();
        int top = top();
        RubModClient.roundedRect(ctx, left, top, W, H, 5, 0xFF4A4A55);
        RubModClient.roundedRect(ctx, left + 1, top + 1, W - 2, H - 2, 4, 0xFF121217);

        String title = "Новая недвижимость";
        ctx.drawText(textRenderer, title, left + (W - textRenderer.getWidth(title)) / 2, top + 8, 0xFFFFFFFF, true);
        ctx.fill(left + 8, top + 21, left + W - 8, top + 22, 0xFF2A2A33);
        ctx.drawText(textRenderer, "Размер зоны: " + data.sizeX() + " x " + data.sizeY() + " x " + data.sizeZ(),
                left + 10, top + 27, RubModClient.GRAY, false);

        drawField(ctx, "Название", name.toString(), left + 10, top + 40, focus == 0);
        drawField(ctx, "Цена, ₽", price.toString(), left + 10, top + 70, focus == 1);

        drawButton(ctx, "Создать", left + 10, top + 108, 80, mouseX, mouseY);
        drawButton(ctx, "Отмена", left + W - 90, top + 108, 80, mouseX, mouseY);
    }

    private void drawField(DrawContext ctx, String label, String value, int x, int y, boolean focused) {
        ctx.drawText(textRenderer, label, x, y, RubModClient.GRAY, false);
        int fy = y + 10;
        RubModClient.roundedRect(ctx, x, fy, W - 20, 14, 3, focused ? 0xFFFFFFFF : 0xFF4A4A55);
        RubModClient.roundedRect(ctx, x + 1, fy + 1, W - 22, 12, 2, 0xFF1B1B22);
        String shown = textRenderer.trimToWidth(value, W - 32);
        boolean caret = focused && (System.currentTimeMillis() / 500L) % 2L == 0L;
        ctx.drawText(textRenderer, shown + (caret ? "_" : ""), x + 4, fy + 3, 0xFFFFFFFF, false);
    }

    private void drawButton(DrawContext ctx, String label, int x, int y, int w, int mx, int my) {
        boolean hover = mx >= x && mx < x + w && my >= y && my < y + 16;
        RubModClient.roundedRect(ctx, x, y, w, 16, 3, hover ? 0xFF3A3A48 : 0xFF2A2A33);
        ctx.drawText(textRenderer, label, x + (w - textRenderer.getWidth(label)) / 2, y + 4, 0xFFFFFFFF, false);
    }

    private void submit() {
        long p = 0L;
        if (price.length() > 0) {
            try {
                p = Long.parseLong(price.toString());
            } catch (NumberFormatException ignored) {
                p = 0L;
            }
        }
        String n = name.toString().trim();
        ClientPlayNetworking.send(new ZoneCreatePayload(n.isEmpty() ? "Дом" : n, p));
        close();
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        if (focus == 0) {
            if (chr >= 32 && name.length() < 32) name.append(chr);
        } else {
            if (Character.isDigit(chr) && price.length() < 12) price.append(chr);
        }
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_BACKSPACE) {
            StringBuilder sb = focus == 0 ? name : price;
            if (sb.length() > 0) sb.deleteCharAt(sb.length() - 1);
            return true;
        }
        if (key == GLFW.GLFW_KEY_TAB) {
            focus = 1 - focus;
            return true;
        }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            submit();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int left = left();
        int top = top();
        if (mx >= left + 10 && mx < left + W - 10) {
            if (my >= top + 50 && my < top + 64) { focus = 0; return true; }
            if (my >= top + 80 && my < top + 94) { focus = 1; return true; }
        }
        if (my >= top + 108 && my < top + 124) {
            if (mx >= left + 10 && mx < left + 90) { submit(); return true; }
            if (mx >= left + W - 90 && mx < left + W - 10) { close(); return true; }
        }
        return super.mouseClicked(mx, my, button);
    }
}
