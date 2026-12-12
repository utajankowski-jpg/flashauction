package de.meinechickens.flashauction;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.tree.LiteralCommandNode;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.MinecraftClient;
import net.minecraft.command.CommandRegistryAccess;
import net.minecraft.util.Formatting;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

/** Client-Befehle: /fa ... (laufen nur bei dir, brauchen keine Server-Rechte). */
public final class Commands {
    private Commands() {}

    public static void register(CommandDispatcher<FabricClientCommandSource> d, CommandRegistryAccess reg) {
        LiteralCommandNode<FabricClientCommandSource> node = d.register(literal("fa")
                .executes(c -> open(c.getSource()))
                .then(literal("open").executes(c -> open(c.getSource())))
                .then(literal("start")
                        .then(argument("minuten", IntegerArgumentType.integer(1, 1440))
                                .executes(c -> start(c.getSource(), IntegerArgumentType.getInteger(c, "minuten"), ""))
                                .then(argument("titel", StringArgumentType.greedyString())
                                        .executes(c -> start(c.getSource(),
                                                IntegerArgumentType.getInteger(c, "minuten"),
                                                StringArgumentType.getString(c, "titel"))))))
                .then(literal("end").executes(c -> end(c.getSource(), false)))
                .then(literal("cancel").executes(c -> end(c.getSource(), true)))
                .then(literal("announce").executes(c -> announce(c.getSource()))));
        d.register(literal("flashauction").redirect(node));
    }

    private static int open(FabricClientCommandSource src) {
        MinecraftClient mc = src.getClient();
        // erst im naechsten Tick oeffnen, sonst schliesst der Chat das Menue gleich wieder
        mc.send(() -> mc.setScreen(new AuctionScreen()));
        return 1;
    }

    private static int start(FabricClientCommandSource src, int minutes, String title) {
        MinecraftClient mc = src.getClient();
        if (AuctionState.active) {
            AuctionState.say(mc, "Es laeuft schon eine Auktion. Erst /fa end oder /fa cancel.", Formatting.RED);
            return 0;
        }
        AuctionState.start(mc, minutes, title);
        String itemName = AuctionState.item.isEmpty() ? "" : " | Preis: " + AuctionState.item.getName().getString();
        AuctionState.say(mc, "Gestartet: " + AuctionState.title + " (" + minutes + " Min)" + itemName
                + " - Menue: K oder /fa", Formatting.YELLOW);
        if (mc.player != null) {
            mc.player.networkHandler.sendChatMessage("Auktion gestartet: " + AuctionState.title + " ("
                    + minutes + " Min). Wer mir bis zum Ende am meisten per /pay schickt, gewinnt!");
        }
        return 1;
    }

    private static int end(FabricClientCommandSource src, boolean cancel) {
        if (!AuctionState.active) {
            AuctionState.say(src.getClient(), "Es laeuft keine Auktion.", Formatting.RED);
            return 0;
        }
        AuctionState.finish(src.getClient(), cancel);
        return 1;
    }

    private static int announce(FabricClientCommandSource src) {
        if (AuctionState.winnerName == null) {
            AuctionState.say(src.getClient(), "Es gibt noch keinen Gewinner.", Formatting.RED);
            return 0;
        }
        AuctionState.announceWinner(src.getClient());
        return 1;
    }
}
