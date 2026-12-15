package ru.rubmod;

import com.mojang.brigadier.arguments.LongArgumentType;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public class RubMod implements ModInitializer {
    public static final String MOD_ID = "rubmod";

    /** Максимальная сумма кредита, пока фиксированная. */
    public static final long CREDIT_LIMIT = 20_000L;
    /** Цена телефона. */
    public static final long PHONE_PRICE = 3_000L;

    public static Block CASH_REGISTER;
    public static Item CASH_REGISTER_ITEM;
    public static Item PHONE;

    public static final Map<Item, Integer> PRICES = new HashMap<>();

    @Override
    public void onInitialize() {
        // Мебель (стул, стол, лампа, кресло)
        ru.rubmod.furniture.Furniture.init();
        // Недвижимость: дома, квартиры, суд, ограбления
        ru.rubmod.property.Realty.init();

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

        PayloadTypeRegistry.playS2C().register(SyncPayload.ID, SyncPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(BankSyncPayload.ID, BankSyncPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(BankActionPayload.ID, BankActionPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(BankActionPayload.ID, (payload, context) ->
                Bank.handle(context.player(), payload.action(), payload.amount()));

        Identifier registerId = Identifier.of(MOD_ID, "cash_register");
        CASH_REGISTER = Registry.register(Registries.BLOCK, registerId,
                new CashRegisterBlock(AbstractBlock.Settings.create()
                        .strength(2.0f)
                        .sounds(BlockSoundGroup.METAL)
                        .nonOpaque()));
        CASH_REGISTER_ITEM = Registry.register(Registries.ITEM, registerId,
                new BlockItem(CASH_REGISTER, new Item.Settings()));
        PHONE = Registry.register(Registries.ITEM, Identifier.of(MOD_ID, "phone"),
                new PhoneItem(new Item.Settings().maxCount(1)));

        Registry.register(Registries.ITEM_GROUP, Identifier.of(MOD_ID, "main"),
                FabricItemGroup.builder()
                        .displayName(Text.translatable("itemGroup.rubmod.main"))
                        .icon(() -> new ItemStack(CASH_REGISTER_ITEM))
                        .entries((context, entries) -> {
                            entries.add(CASH_REGISTER_ITEM);
                            entries.add(PHONE);
                            entries.add(ru.rubmod.property.Realty.SIGN_ITEM);
                            entries.add(ru.rubmod.property.Realty.WAND);
                        })
                        .build());

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> sync(handler.player));

        // Раз в 5 секунд обновляем данные у клиентов (смена игрового дня и т.п.)
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTicks() % 100 == 0) {
                for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                    sync(p);
                }
            }
        });

        ServerTickEvents.END_SERVER_TICK.register(Bank::onTick);

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(CommandManager.literal("rub")
                        .then(CommandManager.literal("balance").executes(ctx -> {
                            ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                            MoneyState s = MoneyState.get(ctx.getSource().getServer());
                            UUID id = p.getUuid();
                            return say(ctx.getSource(),
                                    "Баланс: " + Money.fmt(s.getBalance(id))
                                            + " | Долг: " + Money.fmt(s.getDebt(id))
                                            + " | Кредит: " + Money.fmt(s.getCredit(id)));
                        }))
                        .then(CommandManager.literal("add")
                                .requires(src -> src.hasPermissionLevel(2))
                                .then(CommandManager.argument("amount", LongArgumentType.longArg()).executes(ctx -> {
                                    ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                                    long amount = LongArgumentType.getLong(ctx, "amount");
                                    MoneyState.get(ctx.getSource().getServer()).addBalance(p.getUuid(), amount);
                                    sync(p);
                                    return say(ctx.getSource(), "Добавлено: " + Money.fmt(amount));
                                })))
                        .then(CommandManager.literal("credit")
                                .then(CommandManager.literal("take")
                                        .then(CommandManager.argument("amount", LongArgumentType.longArg(1)).executes(ctx -> {
                                            ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                                            long amount = LongArgumentType.getLong(ctx, "amount");
                                            long got = MoneyState.get(ctx.getSource().getServer())
                                                    .takeCredit(p.getUuid(), amount, CREDIT_LIMIT,
                                                            MoneyState.currentDay(ctx.getSource().getServer()));
                                            sync(p);
                                            if (got <= 0) {
                                                return say(ctx.getSource(), "Лимит кредита исчерпан: " + Money.fmt(CREDIT_LIMIT));
                                            }
                                            return say(ctx.getSource(), "Кредит выдан: " + Money.fmt(got));
                                        })))
                                .then(CommandManager.literal("repay")
                                        .then(CommandManager.argument("amount", LongArgumentType.longArg(1)).executes(ctx -> {
                                            ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                                            long amount = LongArgumentType.getLong(ctx, "amount");
                                            long paid = MoneyState.get(ctx.getSource().getServer())
                                                    .repayCredit(p.getUuid(), amount);
                                            sync(p);
                                            return say(ctx.getSource(), "Погашено по кредиту: " + Money.fmt(paid));
                                        }))))
                        .then(CommandManager.literal("debt")
                                .then(CommandManager.literal("repay")
                                        .then(CommandManager.argument("amount", LongArgumentType.longArg(1)).executes(ctx -> {
                                            ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                                            long amount = LongArgumentType.getLong(ctx, "amount");
                                            long paid = MoneyState.get(ctx.getSource().getServer())
                                                    .repayDebt(p.getUuid(), amount);
                                            sync(p);
                                            return say(ctx.getSource(), "Погашено по долгу: " + Money.fmt(paid));
                                        })))
                                .then(CommandManager.literal("add")
                                        .requires(src -> src.hasPermissionLevel(2))
                                        .then(CommandManager.argument("amount", LongArgumentType.longArg(1)).executes(ctx -> {
                                            ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                                            long amount = LongArgumentType.getLong(ctx, "amount");
                                            MoneyState.get(ctx.getSource().getServer()).addDebt(p.getUuid(), amount);
                                            sync(p);
                                            return say(ctx.getSource(), "Долг увеличен на " + Money.fmt(amount));
                                        }))))
                        .then(CommandManager.literal("buyphone").executes(ctx -> {
                            ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                            MoneyState s = MoneyState.get(ctx.getSource().getServer());
                            if (s.getBalance(p.getUuid()) < PHONE_PRICE) {
                                return say(ctx.getSource(), "Не хватает денег. Телефон стоит " + Money.fmt(PHONE_PRICE));
                            }
                            s.addBalance(p.getUuid(), -PHONE_PRICE);
                            p.getInventory().offerOrDrop(new ItemStack(PHONE));
                            sync(p);
                            return say(ctx.getSource(), "Телефон куплен за " + Money.fmt(PHONE_PRICE));
                        }))));
    }

    private static int say(ServerCommandSource src, String message) {
        src.sendFeedback(() -> Text.literal(message), false);
        return 1;
    }

    public static void sync(ServerPlayerEntity player) {
        MinecraftServer server = player.getServer();
        if (server == null) return;
        MoneyState s = MoneyState.get(server);
        UUID id = player.getUuid();
        long day = MoneyState.currentDay(server);
        ServerPlayNetworking.send(player, new SyncPayload(
                s.getBalance(id), s.getDebt(id), s.getCredit(id),
                s.getEarnedToday(id, day), s.getEarnedYesterday(id, day)));
        ServerPlayNetworking.send(player, new BankSyncPayload(
                s.getMinDue(id), s.getDaysLeft(id, day), s.getOverdueDays(id), CREDIT_LIMIT));
    }
}
