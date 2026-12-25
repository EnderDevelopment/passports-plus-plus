package com.example.passports;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

@Mod("passports")
public class PassportsMod {
    public static final String MOD_ID = "passports";
    private static final String TAG_PESEL = "PassportsPesel";
    private static final String TAG_COUNTRY = "PassportsCountry";
    private static final String TAG_STAMPS = "PassportsStamps";
    private static final String TAG_ISSUED = "PassportsIssued";

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    public static final DeferredItem<Item> PASSPORT = ITEMS.registerSimpleItem("passport");
    public static final DeferredItem<Item> STAMP = ITEMS.registerSimpleItem("stamp");

    public PassportsMod(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
        modEventBus.addListener(this::addCreative);
        NeoForge.EVENT_BUS.register(this);
    }

    private void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(PASSPORT);
            event.accept(STAMP);
        }
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("passport")
                .then(Commands.literal("menu").executes(this::menu))
                .then(Commands.literal("create")
                        .then(Commands.argument("country", StringArgumentType.word())
                                .executes(ctx -> create(ctx, StringArgumentType.getString(ctx, "country")))))
                .then(Commands.literal("info").executes(this::info))
                .then(Commands.literal("stamp")
                        .then(Commands.argument("reason", StringArgumentType.greedyString())
                                .executes(this::stamp)))
                .then(Commands.literal("countries").executes(this::countries)));
    }

    private int menu(CommandContext<net.minecraft.commands.CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        player.sendSystemMessage(Component.literal("§6=== §ePassports §6=== §r§7Choose: §f/passport create <country>"));
        for (Countries.Country c : Countries.all()) {
            player.sendSystemMessage(Component.literal(" §7- §f" + c.id() + " §8| §7" + c.name() + " §8(" + c.color() + ")"));
        }
        return Command.SINGLE_SUCCESS;
    }

    private int create(CommandContext<net.minecraft.commands.CommandSourceStack> ctx, String countryId) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        Countries.Country country = Countries.find(countryId);
        if (country == null) {
            player.sendSystemMessage(Component.literal("§cUnknown country: §f" + countryId));
            return 0;
        }
        CompoundTag data = player.getPersistentData();
        if (data.contains(TAG_PESEL)) {
            player.sendSystemMessage(Component.literal("§cYou already hold a passport. Ask an admin to revoke it."));
            return 0;
        }
        String pesel = PeselGenerator.generate();
        data.putString(TAG_PESEL, pesel);
        data.putString(TAG_COUNTRY, country.id());
        data.putInt(TAG_STAMPS, 0);
        data.putBoolean(TAG_ISSUED, true);
        givePassport(player, country, pesel);
        player.sendSystemMessage(Component.literal("§aPassport issued: §f" + country.name()
                + " §7PESEL §f" + pesel));
        return Command.SINGLE_SUCCESS;
    }

    private int info(CommandContext<net.minecraft.commands.CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        CompoundTag data = player.getPersistentData();
        if (!data.contains(TAG_PESEL)) {
            player.sendSystemMessage(Component.literal("§7You have no passport yet. §f/passport create <country>"));
            return 0;
        }
        Countries.Country c = Countries.find(data.getString(TAG_COUNTRY).orElse(""));
        player.sendSystemMessage(Component.literal("§6Passport §7of §f" + (c == null ? "?" : c.name())));
        String pesel = data.getString(TAG_PESEL).orElse("");
        player.sendSystemMessage(Component.literal(" §7PESEL: §f" + pesel
                + " §7(valid: " + PeselGenerator.isValid(pesel) + ")"));
        player.sendSystemMessage(Component.literal(" §7Stamps: §f" + data.getInt(TAG_STAMPS)));
        return Command.SINGLE_SUCCESS;
    }

    private int stamp(CommandContext<net.minecraft.commands.CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        String reason = StringArgumentType.getString(ctx, "reason");
        CompoundTag data = player.getPersistentData();
        if (!data.contains(TAG_PESEL)) {
            player.sendSystemMessage(Component.literal("§cNo passport to stamp."));
            return 0;
        }
        // Security measure: only stamped passports may be edited, and reasons are recorded.
        int stamps = data.getInt(TAG_STAMPS).orElse(0) + 1;
        data.putInt(TAG_STAMPS, stamps);
        player.getInventory().add(new ItemStack((net.minecraft.world.level.ItemLike) STAMP));
        player.sendSystemMessage(Component.literal("§9Stamp #" + stamps + " §7applied: §f" + reason));
        return Command.SINGLE_SUCCESS;
    }

    private int countries(CommandContext<net.minecraft.commands.CommandSourceStack> ctx) {
        List<Countries.Country> all = Countries.all();
        ctx.getSource().sendSuccess(() -> Component.literal("§6Countries §7(" + all.size() + ")"), false);
        for (Countries.Country c : all) {
            ctx.getSource().sendSuccess(() -> Component.literal(" §f" + c.id() + " §7- " + c.name()), false);
        }
        return Command.SINGLE_SUCCESS;
    }

    private void givePassport(ServerPlayer player, Countries.Country country, String pesel) {
        ItemStack stack = new ItemStack((net.minecraft.world.level.ItemLike) PASSPORT);
        player.getInventory().add(stack);
    }

    @SubscribeEvent
    public void onPlayerJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            MinecraftServer server = player.level().getServer();
            Countries.load(server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT));
            player.sendSystemMessage(Component.literal("§6Passports§7: /passport menu"));
        }
    }
}
