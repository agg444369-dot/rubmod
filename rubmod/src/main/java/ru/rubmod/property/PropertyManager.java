package ru.rubmod.property;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.FenceGateBlock;
import net.minecraft.block.TrapdoorBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import ru.rubmod.Money;
import ru.rubmod.MoneyState;
import ru.rubmod.RubMod;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/** Правила недвижимости: защита чужого, суд за проникновение, ограбления, команды. Числа можно менять здесь. */
public final class PropertyManager {
    /** Штраф за незаконное проникновение. */
    public static final long TRESPASS_FINE = 2_000L;
    /** Сколько секунд даётся, чтобы уйти из чужого дома, прежде чем вас отправят в суд. */
    public static final int TRESPASS_GRACE_SECONDS = 10;
    /** Через сколько секунд штраф повторяется, если вы так и не ушли. */
    public static final int TRESPASS_REPEAT_SECONDS = 60;
    /** Шанс в сутки, что в открытый чужой дом залезут воры. */
    public static final double BURGLARY_CHANCE = 0.35;

    public static final Map<UUID, BlockPos> POS1 = new HashMap<>();
    public static final Map<UUID, BlockPos> POS2 = new HashMap<>();

    private static final Map<UUID, Long> TRESPASS_START = new HashMap<>();
    private static final Map<UUID, String> TRESPASS_PROPERTY = new HashMap<>();
    private static final Random RND = new Random();

    private record SlotRef(Inventory inv, int slot) {}

    private PropertyManager() {}

    public static void init() {
        // Меню дома и окно создания зоны
        PayloadTypeRegistry.playS2C().register(PropertyMenuPayload.ID, PropertyMenuPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ZoneMenuPayload.ID, ZoneMenuPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(PropertyActionPayload.ID, PropertyActionPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(ZoneCreatePayload.ID, ZoneCreatePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(PropertyActionPayload.ID, (payload, context) ->
                handleAction(context.player(), payload.action(), payload.propertyId()));
        ServerPlayNetworking.registerGlobalReceiver(ZoneCreatePayload.ID, (payload, context) ->
                handleZoneCreate(context.player(), payload.name(), payload.price()));

        // Ломать чужое нельзя
        PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, blockEntity) -> {
            if (world.isClient || player.isCreative() || !(player instanceof ServerPlayerEntity sp)) return true;
            MinecraftServer server = world.getServer();
            if (server == null) return true;
            Property prop = PropertyState.get(server).findAt(pos);
            if (prop == null || prop.isOwnedBy(sp.getUuid())) return true;
            sp.sendMessage(Text.literal("Это чужая собственность: ломать нельзя.").formatted(Formatting.RED), true);
            return false;
        });

        // Двери, контейнеры и строительство в чужом
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (world.isClient || player.isCreative() || player.isSpectator()) return ActionResult.PASS;
            MinecraftServer server = world.getServer();
            if (server == null || !(player instanceof ServerPlayerEntity sp)) return ActionResult.PASS;

            BlockPos pos = hit.getBlockPos();
            BlockState state = world.getBlockState(pos);
            Block block = state.getBlock();
            if (block instanceof RealtySignBlock) return ActionResult.PASS;

            PropertyState st = PropertyState.get(server);
            UUID id = sp.getUuid();

            Property target = st.findAt(pos);
            if (target != null && !target.isOwnedBy(id)) {
                boolean closed = target.owner == null || target.locked;
                boolean isDoor = block instanceof DoorBlock || block instanceof TrapdoorBlock
                        || block instanceof FenceGateBlock;
                boolean isContainer = world.getBlockEntity(pos) instanceof Inventory;
                if (closed && (isDoor || isContainer)) {
                    sp.sendMessage(Text.literal(target.owner == null
                            ? "Здесь закрыто: это ещё не продано."
                            : "Закрыто на замок.").formatted(Formatting.RED), true);
                    return ActionResult.FAIL;
                }
            }

            // Ставить блоки в чужой дом нельзя
            if (sp.getStackInHand(hand).getItem() instanceof BlockItem) {
                Property placeAt = st.findAt(pos.offset(hit.getSide()));
                if (placeAt != null && !placeAt.isOwnedBy(id)) {
                    sp.sendMessage(Text.literal("Это чужая собственность: строить нельзя.")
                            .formatted(Formatting.RED), true);
                    return ActionResult.FAIL;
                }
            }
            return ActionResult.PASS;
        });

        ServerTickEvents.END_SERVER_TICK.register(PropertyManager::onTick);

        // Сообщения, накопленные пока игрока не было
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayerEntity p = handler.player;
            for (String s : PropertyState.get(server).takeNotices(p.getUuid())) {
                p.sendMessage(Text.literal(s).formatted(Formatting.RED), false);
            }
        });
    }

    // ------------------------------------------------------------------ тик

    private static void onTick(MinecraftServer server) {
        if (server.getTicks() % 20 != 0) return;
        tickTrespass(server);
        dailyBurglary(server);
    }

    private static void tickTrespass(MinecraftServer server) {
        PropertyState st = PropertyState.get(server);
        long now = server.getTicks();
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            UUID id = p.getUuid();
            Property prop = null;
            if (!p.isCreative() && !p.isSpectator() && p.getWorld().getRegistryKey().equals(World.OVERWORLD)) {
                prop = st.findAt(p.getBlockPos());
            }
            if (prop == null || prop.isOwnedBy(id)) {
                TRESPASS_START.remove(id);
                TRESPASS_PROPERTY.remove(id);
                continue;
            }
            Long start = TRESPASS_START.get(id);
            if (start == null || !prop.id.equals(TRESPASS_PROPERTY.get(id))) {
                TRESPASS_START.put(id, now);
                TRESPASS_PROPERTY.put(id, prop.id);
                p.sendMessage(Text.literal("Частная собственность «" + prop.name + "»! Уходите: у вас "
                        + TRESPASS_GRACE_SECONDS + " секунд, иначе суд.").formatted(Formatting.RED), false);
            } else if (now - start >= TRESPASS_GRACE_SECONDS * 20L) {
                Court.fine(p, TRESPASS_FINE, "незаконное проникновение в «" + prop.name + "»");
                // следующий штраф, если останетесь, через TRESPASS_REPEAT_SECONDS
                TRESPASS_START.put(id, now + (TRESPASS_REPEAT_SECONDS - TRESPASS_GRACE_SECONDS) * 20L);
            }
        }
    }

    // ------------------------------------------------------------------ ограбления

    private static void dailyBurglary(MinecraftServer server) {
        PropertyState st = PropertyState.get(server);
        long day = MoneyState.currentDay(server);
        long last = st.getLastBurglaryDay();
        if (last < 0 || day < last) {
            st.setLastBurglaryDay(day);
            return;
        }
        if (day == last) return;
        st.setLastBurglaryDay(day);

        ServerWorld world = server.getOverworld();
        for (Property prop : st.all()) {
            if (prop.owner == null || prop.locked) continue;
            if (RND.nextDouble() > BURGLARY_CHANCE) continue;

            int stolen = stealFrom(world, prop);
            String msg = stolen > 0
                    ? "Вас обокрали! Из «" + prop.name + "» пропало вещей: " + stolen + ". Закрывайте дом на замок."
                    : "В «" + prop.name + "» залезали воры, но брать было нечего. Закрывайте дом на замок.";
            ServerPlayerEntity owner = server.getPlayerManager().getPlayer(prop.owner);
            if (owner != null) {
                owner.sendMessage(Text.literal(msg).formatted(Formatting.RED), false);
            } else {
                st.addNotice(prop.owner, msg);
            }
        }
    }

    /** Воры выносят несколько стопок из контейнеров дома. Возвращает, сколько стопок пропало. */
    private static int stealFrom(ServerWorld world, Property prop) {
        long volume = (long) (prop.x2 - prop.x1 + 1) * (prop.y2 - prop.y1 + 1) * (prop.z2 - prop.z1 + 1);
        if (volume > 200_000L) return 0;

        List<Inventory> inventories = new ArrayList<>();
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int x = prop.x1; x <= prop.x2; x++) {
            for (int z = prop.z1; z <= prop.z2; z++) {
                if (!world.getChunkManager().isChunkLoaded(x >> 4, z >> 4)) continue;
                for (int y = prop.y1; y <= prop.y2; y++) {
                    m.set(x, y, z);
                    BlockEntity be = world.getBlockEntity(m);
                    if (be instanceof Inventory inv) inventories.add(inv);
                }
            }
        }

        List<SlotRef> slots = new ArrayList<>();
        for (Inventory inv : inventories) {
            for (int i = 0; i < inv.size(); i++) {
                if (!inv.getStack(i).isEmpty()) slots.add(new SlotRef(inv, i));
            }
        }
        if (slots.isEmpty()) return 0;

        Collections.shuffle(slots, RND);
        int take = Math.max(1, Math.min(4, slots.size() / 3 + 1));
        for (int i = 0; i < take; i++) {
            SlotRef r = slots.get(i);
            r.inv().setStack(r.slot(), ItemStack.EMPTY);
            r.inv().markDirty();
        }
        return take;
    }

    // ------------------------------------------------------------------ меню

    /** Открывает игроку меню дома: цена, состояние, кнопки. */
    public static void openMenu(ServerPlayerEntity sp, Property prop) {
        int status;
        if (prop.owner == null) {
            status = PropertyRules.FREE;
        } else if (prop.isOwnedBy(sp.getUuid())) {
            status = prop.locked ? PropertyRules.MINE_LOCKED : PropertyRules.MINE_OPEN;
        } else {
            status = PropertyRules.TAKEN;
        }
        ServerPlayNetworking.send(sp, new PropertyMenuPayload(
                prop.id, prop.name, prop.price, status, sp.hasPermissionLevel(2)));
    }

    /** Нажата кнопка в меню дома. */
    private static void handleAction(ServerPlayerEntity sp, int action, String propertyId) {
        MinecraftServer server = sp.getServer();
        if (server == null) return;
        PropertyState st = PropertyState.get(server);
        Property prop = st.findById(propertyId);
        if (prop == null) return;
        if (!prop.containsExpanded(sp.getBlockPos(), 12)) {
            sp.sendMessage(Text.literal("Вы слишком далеко от дома.").formatted(Formatting.GRAY), true);
            return;
        }
        UUID id = sp.getUuid();

        switch (action) {
            case PropertyRules.BUY -> {
                if (prop.owner != null) {
                    sp.sendMessage(Text.literal("Этот дом уже продан.").formatted(Formatting.GRAY), true);
                } else {
                    MoneyState money = MoneyState.get(server);
                    long balance = money.getBalance(id);
                    if (balance < prop.price) {
                        sp.sendMessage(Text.literal("Не хватает " + Money.fmt(prop.price - balance))
                                .formatted(Formatting.RED), true);
                    } else {
                        money.addBalance(id, -prop.price);
                        st.setOwner(prop, id);
                        st.setLocked(prop, false);
                        RubMod.sync(sp);
                        sp.sendMessage(Text.literal("«" + prop.name + "» теперь ваш! Закройте его на замок, "
                                + "иначе вас могут обокрасть.").formatted(Formatting.GREEN), false);
                    }
                }
            }
            case PropertyRules.LOCK, PropertyRules.UNLOCK -> {
                if (prop.isOwnedBy(id)) {
                    boolean lock = action == PropertyRules.LOCK;
                    st.setLocked(prop, lock);
                    sp.sendMessage(Text.literal("«" + prop.name + "»: " + (lock ? "закрыто на замок" : "открыто"))
                            .formatted(lock ? Formatting.GREEN : Formatting.GOLD), true);
                }
            }
            case PropertyRules.SELL -> {
                if (prop.isOwnedBy(id)) {
                    long refund = prop.price * PropertyRules.SELL_PERCENT / 100L;
                    MoneyState.get(server).addBalance(id, refund);
                    st.setOwner(prop, null);
                    st.setLocked(prop, false);
                    RubMod.sync(sp);
                    sp.sendMessage(Text.literal("«" + prop.name + "» продан за " + Money.fmt(refund))
                            .formatted(Formatting.YELLOW), false);
                }
            }
            case PropertyRules.DELETE -> {
                if (sp.hasPermissionLevel(2)) {
                    st.remove(prop);
                    sp.sendMessage(Text.literal("Зона «" + prop.name + "» удалена.").formatted(Formatting.GRAY), false);
                }
                return;
            }
            default -> {
                return;
            }
        }
        openMenu(sp, prop);
    }

    /** Оператор подтвердил окно создания дома. */
    private static void handleZoneCreate(ServerPlayerEntity sp, String rawName, long rawPrice) {
        MinecraftServer server = sp.getServer();
        if (server == null) return;
        if (!sp.hasPermissionLevel(2)) {
            sp.sendMessage(Text.literal("Нужны права оператора.").formatted(Formatting.RED), true);
            return;
        }
        BlockPos a = POS1.get(sp.getUuid());
        BlockPos b = POS2.get(sp.getUuid());
        if (a == null || b == null) {
            sp.sendMessage(Text.literal("Сначала выберите две точки жезлом.").formatted(Formatting.YELLOW), true);
            return;
        }
        String name = rawName == null ? "" : rawName.trim();
        if (name.isEmpty()) name = "Дом";
        if (name.length() > 48) name = name.substring(0, 48);
        long price = Math.max(0L, Math.min(rawPrice, 1_000_000_000_000L));

        Property pr = Property.of(name, price, a, b);
        PropertyState.get(server).add(pr);
        int sx = pr.x2 - pr.x1 + 1;
        int sy = pr.y2 - pr.y1 + 1;
        int sz = pr.z2 - pr.z1 + 1;
        sp.sendMessage(Text.literal("Создано «" + name + "»: " + Money.fmt(price) + ", размер "
                + sx + "x" + sy + "x" + sz + ". Поставьте рядом со входом табличку недвижимости.")
                .formatted(Formatting.GREEN), false);
    }
}
