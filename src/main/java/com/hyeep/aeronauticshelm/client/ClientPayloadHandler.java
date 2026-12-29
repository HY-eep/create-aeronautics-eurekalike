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
        HelmClientInput.onState(payload.pos(), payload.controlling());

        Screen current = minecraft.screen;
        if ((payload.controlling() || payload.closeScreen())
                && current instanceof HelmScreen helmScreen
                && helmScreen.isFor(payload.pos())) {
            helmScreen.closeFromServer();
            current = minecraft.screen;
        }

        if (payload.controlling()) {
            // Driving is deliberately screen-less.
            return;
        }

        if (payload.openScreen()) {
            if (current instanceof HelmScreen helmScreen && helmScreen.isFor(payload.pos())) {
                helmScreen.applyState(payload);
            } else {
                minecraft.setScreen(new HelmScreen(payload));
            }
        } else if (current instanceof HelmScreen helmScreen && helmScreen.isFor(payload.pos())) {
            helmScreen.applyState(payload);
        }
    }
}
