package de.meinechickens.flashauction;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

/** FlashAuction - Made by Meinechickens. Reine Client-Mod: keine Server-Rechte noetig. */
public class FlashAuctionClient implements ClientModInitializer {

    private static final KeyBinding.Category CATEGORY =
            KeyBinding.Category.create(Identifier.of("flashauction", "main"));
    private static KeyBinding openKey;

    @Override
    public void onInitializeClient() {
        AuctionState.loadConfig();
        AuctionState.load();

        openKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.flashauction.open", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_K, CATEGORY));

        // Systemmeldungen des Servers (z.B. "Du hast 5k von Max erhalten") mitlesen
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> AuctionState.onChat(message.getString()));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            AuctionState.tick(client);
            while (openKey.wasPressed()) {
                client.setScreen(new AuctionScreen());
            }
        });

        ClientCommandRegistrationCallback.EVENT.register(Commands::register);
    }
}
