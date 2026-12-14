package ru.rubmod;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;

public class RubModClient implements ClientModInitializer {
    public static long balance = 0;
    public static long debt = 0;

    private static final int GREEN = 0xFF55FF55;
    private static final int RED = 0xFFFF5555;

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(SyncPayload.ID, (payload, context) -> {
            balance = payload.balance();
            debt = payload.debt();
        });

        HudRenderCallback.EVENT.register((drawContext, tickCounter) -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.options.hudHidden || mc.textRenderer == null) return;

            // Деньги зелёным слева сверху
            drawContext.drawTextWithShadow(mc.textRenderer, balance + " ₽", 6, 6, GREEN);
            // Долг красным, только если он есть
            if (debt > 0) {
                drawContext.drawTextWithShadow(mc.textRenderer, "Долг: " + debt + " ₽", 6, 18, RED);
            }
        });
    }
}
