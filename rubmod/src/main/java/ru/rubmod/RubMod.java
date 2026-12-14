package ru.rubmod;

import com.mojang.brigadier.arguments.LongArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.Map;

public class RubMod implements ModInitializer {
    public static final String MOD_ID = "rubmod";

    public static Block CASH_REGISTER;
    /** Прайс: сколько рублей платит касса за 1 предмет. */
    public static final Map<Item, Integer> PRICES = new HashMap<>();

    @Override
    public void onInitialize() {
        // Цены (потом вынесем в файл настроек)
        PRICES.put(Items.APPLE, 10);
        PRICES.put(Items.BREAD, 15);
        PRICES.put(Items.COOKED_BEEF, 40);
        PRICES.put(Items.COOKED_PORKCHOP, 40);
        PRICES.put(Items.CARROT, 5);
        PRICES.put(Items.POTATO, 5);
        PRICES.put(Items.WHEAT, 4);
        PRICES.put(Items.COAL, 20);
        PRICES.put(Items.IRON_INGOT, 60);
        PRICES.put(Items.GOLD_INGOT, 120);
        PRICES.put(Items.DIAMOND, 500);

        // Пакет синхронизации
        PayloadTypeRegistry.playS2C().register(SyncPayload.ID, SyncPayload.CODEC);

        // Блок кассы
        Identifier id = Identifier.of(MOD_ID, "cash_register");
        CASH_REGISTER = Registry.register(Registries.BLOCK, id,
                new CashRegisterBlock(AbstractBlock.Settings.create().strength(2.0f)));
        Item item = Registry.register(Registries.ITEM, id,
                new BlockItem(CASH_REGISTER, new Item.Settings()));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.FUNCTIONAL).register(e -> e.add(item));

        // Отправляем баланс при входе в мир
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> sync(handler.player));

        // Команды: /rub balance, /rub add <сумма> (для проверки, нужны права оператора)
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(CommandManager.literal("rub")
                        .then(CommandManager.literal("balance").executes(ctx -> {
                            ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                            long b = MoneyState.get(ctx.getSource().getServer()).getBalance(p.getUuid());
                            ctx.getSource().sendFeedback(() -> Text.literal("Баланс: " + b + " ₽"), false);
                            return 1;
                        }))
                        .then(CommandManager.literal("add")
                                .requires(src -> src.hasPermissionLevel(2))
                                .then(CommandManager.argument("amount", LongArgumentType.longArg())
                                        .executes(ctx -> {
                                            ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                                            long amount = LongArgumentType.getLong(ctx, "amount");
                                            MoneyState.get(ctx.getSource().getServer()).addBalance(p.getUuid(), amount);
                                            sync(p);
                                            ctx.getSource().sendFeedback(() -> Text.literal("Добавлено: " + amount + " ₽"), false);
                                            return 1;
                                        })))));
    }

    /** Отправляет игроку актуальный баланс и долг. */
    public static void sync(ServerPlayerEntity player) {
        MoneyState s = MoneyState.get(player.getServer());
        ServerPlayNetworking.send(player, new SyncPayload(
                s.getBalance(player.getUuid()), s.getDebt(player.getUuid())));
    }
}
