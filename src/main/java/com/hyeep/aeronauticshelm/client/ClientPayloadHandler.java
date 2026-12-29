package com.hyeep.aeronauticshelm.client;

import com.hyeep.aeronauticshelm.network.HelmScreenStatePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/**
 * Client-only packet handling.  Kept out of the common payload classes so a
 * dedicated server never has to load screen classes.
 */
public final class ClientPayloadHandler {
    private ClientPayloadHandler() {
    }

    public static void handleScreenState(HelmScreenStatePayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        Screen currentScreen = minecraft.screen;

        if (payload.closeScreen()) {
            if (currentScreen instanceof HelmScreen helmScreen && helmScreen.isFor(payload.pos())) {
                helmScreen.closeFromServer();
            }
            return;
        }

        if (currentScreen instanceof HelmScreen helmScreen && helmScreen.isFor(payload.pos())) {
            helmScreen.applyState(payload);
        } else if (payload.openScreen()) {
            minecraft.setScreen(new HelmScreen(payload));
        }
    }
}
