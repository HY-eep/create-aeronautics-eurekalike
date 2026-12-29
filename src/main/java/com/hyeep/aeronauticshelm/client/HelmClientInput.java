package com.hyeep.aeronauticshelm.client;

import com.hyeep.aeronauticshelm.AeronauticsHelm;
import com.hyeep.aeronauticshelm.network.HelmControlPayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * Client-side driving session.  It is separate from the console screen: while
 * a helm is being driven, W/S/A/D are read directly and sent as heartbeats.
 * Any open screen, the sneak key, or a disconnect ends the session.
 */
@EventBusSubscriber(
        modid = AeronauticsHelm.MOD_ID,
        bus = EventBusSubscriber.Bus.GAME,
        value = Dist.CLIENT
)
public final class HelmClientInput {
    private static final int HEARTBEAT_INTERVAL = 5;

    private static BlockPos activeHelm;
    private static ResourceKey<Level> activeDimension;
    private static int heartbeatTicks;
    private static float lastThrottle = Float.NaN;
    private static float lastTurn = Float.NaN;

    private HelmClientInput() {
    }

    /**
     * Updates the local driving session from a server helm-state packet.
     */
    static void onState(BlockPos pos, boolean controlling) {
        Minecraft minecraft = Minecraft.getInstance();
        if (controlling) {
            if (minecraft.level == null) {
                return;
            }
            ResourceKey<Level> dimension = minecraft.level.dimension();
            if (activeHelm != null && (!activeHelm.equals(pos) || !dimension.equals(activeDimension))) {
                sendInactive(activeHelm);
            }
            if (!pos.equals(activeHelm) || !dimension.equals(activeDimension)) {
                activeHelm = pos;
                activeDimension = dimension;
                heartbeatTicks = 0;
                lastThrottle = Float.NaN;
                lastTurn = Float.NaN;
            }
        } else if (activeHelm != null && activeHelm.equals(pos)) {
            activeHelm = null;
            activeDimension = null;
            lastThrottle = Float.NaN;
            lastTurn = Float.NaN;
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (activeHelm == null) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) {
            activeHelm = null;
            activeDimension = null;
            return;
        }
        if (!minecraft.level.dimension().equals(activeDimension)) {
            activeHelm = null;
            activeDimension = null;
            return;
        }
        if (minecraft.screen != null) {
            endSession();
            return;
        }

        long window = minecraft.getWindow().getWindow();
        if (InputConstants.isKeyDown(window, GLFW.GLFW_KEY_LEFT_SHIFT)
                || InputConstants.isKeyDown(window, GLFW.GLFW_KEY_RIGHT_SHIFT)) {
            endSession();
            return;
        }

        float throttle = key(window, GLFW.GLFW_KEY_W) - key(window, GLFW.GLFW_KEY_S);
        float turn = key(window, GLFW.GLFW_KEY_A) - key(window, GLFW.GLFW_KEY_D);
        heartbeatTicks++;

        if (heartbeatTicks >= HEARTBEAT_INTERVAL
                || Float.compare(throttle, lastThrottle) != 0
                || Float.compare(turn, lastTurn) != 0) {
            heartbeatTicks = 0;
            PacketDistributor.sendToServer(
                    new HelmControlPayload(activeHelm, throttle, turn, true)
            );
        }

        lastThrottle = throttle;
        lastTurn = turn;
    }

    /**
     * W/S/A/D already move the player.  While those keys are steering the
     * helm, the local movement input must not also walk the player off the
     * deck.  Sneak is left untouched so the sneak key can end the session.
     */
    @SubscribeEvent
    public static void onMovementInput(MovementInputUpdateEvent event) {
        if (activeHelm == null) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || event.getEntity() != minecraft.player) {
            return;
        }

        Input input = event.getInput();
        input.forwardImpulse = 0.0F;
        input.leftImpulse = 0.0F;
        input.up = false;
        input.down = false;
        input.left = false;
        input.right = false;
        input.jumping = false;
    }

    private static void endSession() {
        BlockPos pos = activeHelm;
        activeHelm = null;
        activeDimension = null;
        lastThrottle = Float.NaN;
        lastTurn = Float.NaN;
        if (pos != null) {
            sendInactive(pos);
        }
    }

    private static void sendInactive(BlockPos pos) {
        if (Minecraft.getInstance().player == null) {
            return;
        }
        PacketDistributor.sendToServer(new HelmControlPayload(pos, 0.0F, 0.0F, false));
    }

    private static float key(long window, int key) {
        return InputConstants.isKeyDown(window, key) ? 1.0F : 0.0F;
    }
}
