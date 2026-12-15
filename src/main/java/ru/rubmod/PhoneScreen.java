package ru.rubmod;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Телефон: главный экран, «Финансы», Flappy Bird и Змейка. */
public class PhoneScreen extends Screen {
    private enum App { HOME, FINANCE, BANK, FLAPPY, SNAKE }

    // Размеры в единицах интерфейса Minecraft
    private static final int PW = 120, PH = 200;   // корпус телефона
    private static final int SW = 104, SH = 160;   // экран телефона

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final String[] NAMES = {"Финансы", "Банк", "Flappy Bird", "Змейка"};
    private static final App[] APPS = {App.FINANCE, App.BANK, App.FLAPPY, App.SNAKE};

    private static int flappyBest = 0;
    private static int snakeBest = 0;

    private App app = App.HOME;
    private long lastNanos = System.nanoTime();
    private final Flappy flappy = new Flappy();
    private final Snake snake = new Snake();

    public PhoneScreen() {
        super(Text.literal("Телефон"));
        flappy.reset();
        snake.reset();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    // ------------------------------------------------------------------ отрисовка

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);

        long now = System.nanoTime();
        float dt = Math.min(0.05f, (now - lastNanos) / 1_000_000_000f);
        lastNanos = now;

        int left = (width - PW) / 2;
        int top = (height - PH) / 2;
        int sx = left + 8;
        int sy = top + 22;

        // корпус
        RubModClient.roundedRect(ctx, left, top, PW, PH, 6, 0xFF4A4A55);
        RubModClient.roundedRect(ctx, left + 1, top + 1, PW - 2, PH - 2, 5, 0xFF121217);
        RubModClient.roundedRect(ctx, left + PW / 2 - 12, top + 4, 24, 4, 2, 0xFF2A2A33);
        ctx.drawText(textRenderer, LocalTime.now().format(TIME), left + 11, top + 11, RubModClient.GRAY, false);

        // экран
        ctx.fill(sx, sy, sx + SW, sy + SH, 0xFF1B1B22);
        ctx.enableScissor(sx, sy, sx + SW, sy + SH);
        switch (app) {
            case HOME -> drawHome(ctx, sx, sy, mouseX, mouseY);
            case FINANCE -> drawFinance(ctx, sx, sy);
            case BANK -> drawBank(ctx, sx, sy, mouseX, mouseY);
            case FLAPPY -> {
                flappy.update(dt);
                drawFlappy(ctx, sx, sy);
            }
            case SNAKE -> {
                snake.update(dt);
                drawSnake(ctx, sx, sy);
            }
        }
        ctx.disableScissor();

        // кнопка «домой»
        boolean overHome = inHomeButton(mouseX, mouseY, left, top);
        RubModClient.roundedRect(ctx, left + PW / 2 - 14, top + PH - 11, 28, 4, 2,
                overHome ? 0xFFFFFFFF : 0xFF8A8A96);
    }

    private void drawHome(DrawContext ctx, int sx, int sy, int mx, int my) {
        ctx.drawText(textRenderer, "Приложения", sx + 4, sy + 5, RubModClient.GRAY, false);
        for (int i = 0; i < APPS.length; i++) {
            int rx = sx + 2;
            int ry = sy + 20 + i * 28;
            boolean hover = mx >= rx && mx < rx + 100 && my >= ry && my < ry + 24;
            RubModClient.roundedRect(ctx, rx, ry, 100, 24, 3, hover ? 0xFF3A3A48 : 0xFF2A2A33);
            drawIcon(ctx, APPS[i], rx + 4, ry + 4);
            ctx.drawText(textRenderer, NAMES[i], rx + 26, ry + 8, 0xFFFFFFFF, false);
        }
    }

    private void drawIcon(DrawContext ctx, App a, int x, int y) {
        switch (a) {
            case FINANCE -> {
                RubModClient.roundedRect(ctx, x, y, 16, 16, 3, 0xFF2E9E57);
                ctx.drawText(textRenderer, "₽", x + 5, y + 4, 0xFFFFFFFF, false);
            }
            case BANK -> {
                RubModClient.roundedRect(ctx, x, y, 16, 16, 3, 0xFF3A4A8C);
                ctx.fill(x + 3, y + 5, x + 13, y + 7, 0xFFE8E8F0);   // крыша
                ctx.fill(x + 4, y + 7, x + 6, y + 12, 0xFFE8E8F0);   // колонны
                ctx.fill(x + 7, y + 7, x + 9, y + 12, 0xFFE8E8F0);
                ctx.fill(x + 10, y + 7, x + 12, y + 12, 0xFFE8E8F0);
                ctx.fill(x + 3, y + 12, x + 13, y + 14, 0xFFE8E8F0); // основание
            }
            case FLAPPY -> {
                RubModClient.roundedRect(ctx, x, y, 16, 16, 3, 0xFF4FA6D8);
                ctx.fill(x + 4, y + 5, x + 11, y + 12, 0xFFFFD34D);
                ctx.fill(x + 9, y + 6, x + 10, y + 7, 0xFF000000);
                ctx.fill(x + 11, y + 8, x + 14, y + 10, 0xFFFF8C1A);
            }
            case SNAKE -> {
                RubModClient.roundedRect(ctx, x, y, 16, 16, 3, 0xFF1F5E3A);
                ctx.fill(x + 3, y + 3, x + 7, y + 7, 0xFF8CFFB4);
                ctx.fill(x + 3, y + 7, x + 7, y + 11, 0xFF3DDC84);
                ctx.fill(x + 7, y + 9, x + 13, y + 13, 0xFF3DDC84);
                ctx.fill(x + 12, y + 3, x + 14, y + 5, 0xFFFF5555);
            }
            default -> { }
        }
    }

    private void drawFinance(DrawContext ctx, int sx, int sy) {
        int x = sx + 5;
        int y = sy + 5;
        ctx.drawText(textRenderer, "Мои финансы", x, y, 0xFFFFFFFF, false);
        y += 14;
        ctx.drawText(textRenderer, "Заработок за день", x, y, RubModClient.GRAY, false);
        y += 11;
        ctx.drawText(textRenderer, "Сегодня: " + MoneyShort.fmt(RubModClient.earnedToday), x, y, RubModClient.GREEN, false);
        y += 11;
        ctx.drawText(textRenderer, "Вчера: " + MoneyShort.fmt(RubModClient.earnedYesterday), x, y, 0xFFFFFFFF, false);
        y += 13;
        ctx.fill(x, y, sx + SW - 5, y + 1, 0xFF2A2A33);
        y += 6;

        ctx.drawText(textRenderer, "Баланс", x, y, RubModClient.GRAY, false);
        y += 10;
        ctx.drawText(textRenderer, MoneyShort.fmt(RubModClient.balance), x, y, RubModClient.GREEN, false);
        y += 14;
        if (RubModClient.debt > 0) {
            ctx.drawText(textRenderer, "Долг", x, y, RubModClient.GRAY, false);
            y += 10;
            ctx.drawText(textRenderer, MoneyShort.fmt(RubModClient.debt), x, y, RubModClient.ORANGE, false);
            y += 14;
        }
        if (RubModClient.credit > 0) {
            ctx.drawText(textRenderer, "Кредит", x, y, RubModClient.GRAY, false);
            y += 10;
            ctx.drawText(textRenderer, MoneyShort.fmt(RubModClient.credit), x, y, RubModClient.RED, false);
            y += 14;
        }
        ctx.drawTextWrapped(textRenderer,
                Text.literal("Расходы, налоги, проценты и репутация появятся позже."),
                x, y, SW - 10, 0xFF6A6A76);
    }

    // ------------------------------------------------------------------ Банк

    private static final String[] BANK_BTN = {
            "Взять 1 000 ₽", "Взять 5 000 ₽", "Взять максимум",
            "Платёж 1 000 ₽", "Погасить кредит", "Погасить долг"};
    private static final int[] BANK_ACT = {0, 0, 0, 1, 1, 2};
    private static final long[] BANK_AMT = {
            1_000L, 5_000L, 1_000_000_000L, 1_000L, 1_000_000_000L, 1_000_000_000L};
    private static final int BANK_BTN_Y = 66;
    private static final int BANK_BTN_STEP = 15;

    private int bankButtonAt(double mx, double my, int sx, int sy) {
        for (int i = 0; i < BANK_BTN.length; i++) {
            int bx = sx + 2;
            int by = sy + BANK_BTN_Y + i * BANK_BTN_STEP;
            if (mx >= bx && mx < bx + 100 && my >= by && my < by + 14) return i;
        }
        return -1;
    }

    private boolean bankButtonActive(int i) {
        if (i < 3) return RubModClient.credit < RubModClient.bankLimit;
        if (i < 5) return RubModClient.credit > 0;
        return RubModClient.debt > 0;
    }

    private void drawBank(DrawContext ctx, int sx, int sy, int mx, int my) {
        int x = sx + 5;
        ctx.drawText(textRenderer, "Банк", x, sy + 4, 0xFFFFFFFF, false);
        ctx.drawText(textRenderer, "Кредит: " + MoneyShort.fmt(RubModClient.credit), x, sy + 14,
                RubModClient.credit > 0 ? RubModClient.RED : RubModClient.GRAY, false);
        if (RubModClient.credit > 0) {
            ctx.drawText(textRenderer, "Мин. платёж: " + MoneyShort.fmt(RubModClient.bankMinDue), x, sy + 24,
                    RubModClient.bankMinDue > 0 ? 0xFFFFD34D : RubModClient.GREEN, false);
            ctx.drawText(textRenderer, "Срок: " + RubModClient.bankDaysLeft + " дн.", x, sy + 34,
                    RubModClient.GRAY, false);
        }
        if (RubModClient.debt > 0) {
            ctx.drawText(textRenderer, "Долг: " + MoneyShort.fmt(RubModClient.debt), x, sy + 44,
                    RubModClient.ORANGE, false);
            ctx.drawText(textRenderer, "Просрочка: " + RubModClient.bankOverdue + " дн.", x, sy + 54,
                    RubModClient.RED, false);
        }

        int hover = bankButtonAt(mx, my, sx, sy);
        for (int i = 0; i < BANK_BTN.length; i++) {
            int bx = sx + 2;
            int by = sy + BANK_BTN_Y + i * BANK_BTN_STEP;
            boolean active = bankButtonActive(i);
            int bg = (i == hover && active) ? 0xFF3A3A48 : 0xFF2A2A33;
            RubModClient.roundedRect(ctx, bx, by, 100, 14, 3, bg);
            int color = active ? 0xFFFFFFFF : 0xFF5A5A66;
            String label = BANK_BTN[i];
            ctx.drawText(textRenderer, label, bx + (100 - textRenderer.getWidth(label)) / 2, by + 3, color, false);
        }
    }

    // ------------------------------------------------------------------ Flappy Bird

    private void drawFlappy(DrawContext ctx, int sx, int sy) {
        // небо
        ctx.fill(sx, sy, sx + SW, sy + SH, 0xFF2B6C8C);
        // трубы
        for (float[] p : flappy.pipes) {
            int px = sx + Math.round(p[0]);
            int top = sy + Math.round(p[1] - Flappy.GAP / 2f);
            int bottom = sy + Math.round(p[1] + Flappy.GAP / 2f);
            // верхняя
            ctx.fill(px, sy, px + Flappy.PIPE_W, top, 0xFF3FA34D);
            ctx.fill(px - 1, top - 4, px + Flappy.PIPE_W + 1, top, 0xFF58C466);
            // нижняя
            ctx.fill(px, bottom, px + Flappy.PIPE_W, sy + SH - Flappy.GROUND, 0xFF3FA34D);
            ctx.fill(px - 1, bottom, px + Flappy.PIPE_W + 1, bottom + 4, 0xFF58C466);
        }
        // земля
        ctx.fill(sx, sy + SH - Flappy.GROUND, sx + SW, sy + SH, 0xFF8A6A3A);
        ctx.fill(sx, sy + SH - Flappy.GROUND, sx + SW, sy + SH - Flappy.GROUND + 2, 0xFF6FBF4A);
        // птица
        int bx = sx + Flappy.BX;
        int by = sy + Math.round(flappy.y);
        ctx.fill(bx, by, bx + 8, by + 8, 0xFFFFD34D);
        ctx.fill(bx, by + 4, bx + 4, by + 7, 0xFFE0A81F);
        ctx.fill(bx + 5, by + 1, bx + 7, by + 3, 0xFFFFFFFF);
        ctx.fill(bx + 6, by + 2, bx + 7, by + 3, 0xFF000000);
        ctx.fill(bx + 8, by + 4, bx + 11, by + 6, 0xFFFF8C1A);

        // счёт
        if (flappy.started) {
            String s = String.valueOf(flappy.score);
            ctx.getMatrices().push();
            ctx.getMatrices().translate(sx + SW / 2f, sy + 8, 0);
            ctx.getMatrices().scale(2f, 2f, 1f);
            ctx.drawText(textRenderer, s, -textRenderer.getWidth(s) / 2, 0, 0xFFFFFFFF, true);
            ctx.getMatrices().pop();
        }
        if (!flappy.started && !flappy.dead) {
            centered(ctx, "Flappy Bird", sx, sy + 30, 0xFFFFFFFF);
            centered(ctx, "Пробел или клик", sx, sy + 110, 0xFFFFFFFF);
        }
        if (flappy.dead) {
            ctx.fill(sx, sy, sx + SW, sy + SH, 0x99000000);
            centered(ctx, "Конец игры", sx, sy + 50, 0xFFFF5555);
            centered(ctx, "Счёт: " + flappy.score, sx, sy + 68, 0xFFFFFFFF);
            centered(ctx, "Рекорд: " + flappyBest, sx, sy + 80, 0xFFFFD34D);
            centered(ctx, "Пробел: ещё раз", sx, sy + 104, RubModClient.GRAY);
        }
    }

    private static final class Flappy {
        static final int BX = 22;
        static final int GAP = 46;
        static final int PIPE_W = 16;
        static final int GROUND = 12;
        static final float GRAVITY = 420f;
        static final float FLAP = -135f;
        static final float SPEED = 56f;

        final List<float[]> pipes = new ArrayList<>(); // {x, центр щели, засчитана?}
        final Random rnd = new Random();
        float y, vy, bob;
        boolean started, dead;
        int score;

        void reset() {
            pipes.clear();
            y = 70;
            vy = 0;
            bob = 0;
            started = false;
            dead = false;
            score = 0;
        }

        void flap() {
            if (dead) {
                reset();
                return;
            }
            started = true;
            vy = FLAP;
        }

        void update(float dt) {
            if (dead) return;
            if (!started) {
                bob += dt * 4f;
                y = 70 + (float) Math.sin(bob) * 3f;
                return;
            }
            vy += GRAVITY * dt;
            y += vy * dt;

            for (float[] p : pipes) p[0] -= SPEED * dt;
            if (pipes.isEmpty() || pipes.get(pipes.size() - 1)[0] < SW - 62) {
                float center = 36 + rnd.nextFloat() * (SH - GROUND - 72);
                pipes.add(new float[]{SW, center, 0});
            }
            pipes.removeIf(p -> p[0] < -PIPE_W - 2);

            // столкновения (хитбокс птицы чуть меньше картинки)
            float l = BX + 1, r = BX + 7, t = y + 1, b = y + 7;
            for (float[] p : pipes) {
                if (p[2] == 0 && p[0] + PIPE_W < BX) {
                    p[2] = 1;
                    score++;
                    if (score > flappyBest) flappyBest = score;
                }
                boolean overlapX = r > p[0] && l < p[0] + PIPE_W;
                if (overlapX && (t < p[1] - GAP / 2f || b > p[1] + GAP / 2f)) {
                    dead = true;
                }
            }
            if (b >= SH - GROUND) {
                y = SH - GROUND - 8;
                dead = true;
            }
            if (y < 0) {
                y = 0;
                vy = 0;
            }
        }
    }

    // ------------------------------------------------------------------ Змейка

    private void drawSnake(DrawContext ctx, int sx, int sy) {
        for (int cx = 0; cx < Snake.COLS; cx++) {
            for (int cy = 0; cy < Snake.ROWS; cy++) {
                int c = ((cx + cy) % 2 == 0) ? 0xFF1E1E26 : 0xFF23232C;
                int px = sx + cx * Snake.CELL;
                int py = sy + cy * Snake.CELL;
                ctx.fill(px, py, px + Snake.CELL, py + Snake.CELL, c);
            }
        }
        // еда
        int fx = sx + snake.fx * Snake.CELL;
        int fy = sy + snake.fy * Snake.CELL;
        ctx.fill(fx + 1, fy + 1, fx + Snake.CELL - 1, fy + Snake.CELL - 1, 0xFFFF5555);
        // змейка
        boolean head = true;
        for (int[] s : snake.body) {
            int px = sx + s[0] * Snake.CELL;
            int py = sy + s[1] * Snake.CELL;
            ctx.fill(px + 1, py + 1, px + Snake.CELL - 1, py + Snake.CELL - 1, head ? 0xFF8CFFB4 : 0xFF3DDC84);
            head = false;
        }
        ctx.drawText(textRenderer, String.valueOf(snake.score), sx + 3, sy + 3, 0xFFFFFFFF, true);

        if (!snake.started && !snake.dead) {
            centered(ctx, "Змейка", sx, sy + 40, 0xFFFFFFFF);
            centered(ctx, "Стрелки или WASD", sx, sy + 110, 0xFFFFFFFF);
        }
        if (snake.dead) {
            ctx.fill(sx, sy, sx + SW, sy + SH, 0x99000000);
            centered(ctx, "Конец игры", sx, sy + 50, 0xFFFF5555);
            centered(ctx, "Счёт: " + snake.score, sx, sy + 68, 0xFFFFFFFF);
            centered(ctx, "Рекорд: " + snakeBest, sx, sy + 80, 0xFFFFD34D);
            centered(ctx, "Пробел: ещё раз", sx, sy + 104, RubModClient.GRAY);
        }
    }

    private static final class Snake {
        static final int COLS = 13, ROWS = 20, CELL = 8;
        static final float STEP = 0.14f;

        final ArrayDeque<int[]> body = new ArrayDeque<>(); // первый элемент = голова
        final Random rnd = new Random();
        int dx, dy, ndx, ndy, fx, fy, score;
        float timer;
        boolean started, dead;

        void reset() {
            body.clear();
            body.add(new int[]{6, 10});
            body.add(new int[]{5, 10});
            body.add(new int[]{4, 10});
            dx = 1; dy = 0; ndx = 1; ndy = 0;
            timer = 0;
            started = false;
            dead = false;
            score = 0;
            spawnFood();
        }

        void turn(int x, int y) {
            if (dead) return;
            if (x == -dx && y == -dy) return; // назад нельзя
            ndx = x;
            ndy = y;
            started = true;
        }

        void spawnFood() {
            while (true) {
                int x = rnd.nextInt(COLS);
                int y = rnd.nextInt(ROWS);
                boolean free = true;
                for (int[] s : body) {
                    if (s[0] == x && s[1] == y) {
                        free = false;
                        break;
                    }
                }
                if (free) {
                    fx = x;
                    fy = y;
                    return;
                }
            }
        }

        void update(float dt) {
            if (!started || dead) return;
            timer += dt;
            while (timer >= STEP && !dead) {
                timer -= STEP;
                step();
            }
        }

        void step() {
            dx = ndx;
            dy = ndy;
            int[] h = body.peekFirst();
            int nx = h[0] + dx;
            int ny = h[1] + dy;
            if (nx < 0 || ny < 0 || nx >= COLS || ny >= ROWS) {
                die();
                return;
            }
            boolean eat = (nx == fx && ny == fy);
            if (!eat) body.pollLast();
            for (int[] s : body) {
                if (s[0] == nx && s[1] == ny) {
                    die();
                    return;
                }
            }
            body.addFirst(new int[]{nx, ny});
            if (eat) {
                score++;
                if (score > snakeBest) snakeBest = score;
                spawnFood();
            }
        }

        void die() {
            dead = true;
        }
    }

    // ------------------------------------------------------------------ ввод

    private boolean inHomeButton(double mx, double my, int left, int top) {
        return mx >= left + PW / 2.0 - 16 && mx <= left + PW / 2.0 + 16
                && my >= top + PH - 18 && my <= top + PH - 3;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int left = (width - PW) / 2;
        int top = (height - PH) / 2;
        int sx = left + 8;
        int sy = top + 22;

        if (inHomeButton(mx, my, left, top)) {
            app = App.HOME;
            return true;
        }
        if (app == App.HOME) {
            for (int i = 0; i < APPS.length; i++) {
                int rx = sx + 2;
                int ry = sy + 20 + i * 28;
                if (mx >= rx && mx < rx + 100 && my >= ry && my < ry + 24) {
                    openApp(APPS[i]);
                    return true;
                }
            }
        } else if (app == App.BANK) {
            int i = bankButtonAt(mx, my, sx, sy);
            if (i >= 0) {
                ClientPlayNetworking.send(new BankActionPayload(BANK_ACT[i], BANK_AMT[i]));
                return true;
            }
        } else if (app == App.FLAPPY) {
            if (mx >= sx && mx < sx + SW && my >= sy && my < sy + SH) {
                flappy.flap();
                return true;
            }
        } else if (app == App.SNAKE) {
            if (snake.dead && mx >= sx && mx < sx + SW && my >= sy && my < sy + SH) {
                snake.reset();
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        // Esc: из приложения на главный экран, с главного закрывает телефон
        if (key == GLFW.GLFW_KEY_ESCAPE && app != App.HOME) {
            app = App.HOME;
            return true;
        }
        if (app == App.FLAPPY) {
            if (key == GLFW.GLFW_KEY_SPACE || key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_W) {
                flappy.flap();
                return true;
            }
        } else if (app == App.SNAKE) {
            if (snake.dead && (key == GLFW.GLFW_KEY_SPACE || key == GLFW.GLFW_KEY_ENTER)) {
                snake.reset();
                return true;
            }
            switch (key) {
                case GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_W -> { snake.turn(0, -1); return true; }
                case GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_S -> { snake.turn(0, 1); return true; }
                case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_A -> { snake.turn(-1, 0); return true; }
                case GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_D -> { snake.turn(1, 0); return true; }
                default -> { }
            }
        }
        return super.keyPressed(key, scan, mods);
    }

    private void openApp(App a) {
        app = a;
        lastNanos = System.nanoTime();
        if (a == App.FLAPPY) flappy.reset();
        if (a == App.SNAKE) snake.reset();
    }

    private void centered(DrawContext ctx, String s, int sx, int y, int color) {
        ctx.drawText(textRenderer, s, sx + (SW - textRenderer.getWidth(s)) / 2, y, color, true);
    }
}
