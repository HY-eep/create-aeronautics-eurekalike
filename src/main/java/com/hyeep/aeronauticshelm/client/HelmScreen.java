package com.hyeep.aeronauticshelm.client;

import com.hyeep.aeronauticshelm.network.HelmActionPayload;
import com.hyeep.aeronauticshelm.network.HelmControlPayload;
import com.hyeep.aeronauticshelm.network.HelmScreenStatePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import com.mojang.blaze3d.platform.InputConstants;

/**
 * A compact helm console.
 *
 * <p>W/S set the horizontal throttle, A/D set the yaw request, and the current
 * pair is sent as a heartbeat while this screen is open.  The screen is not a
 * pause screen, so the world (and Sable's physics) keeps ticking.</p>
 */
public class HelmScreen extends Screen {
    private static final int PANEL_WIDTH = 280;
    private static final int PANEL_HEIGHT = 184;
    private static final int TITLE_Y = 10;
    private static final int STATUS_Y = 30;
    private static final int THROTTLE_Y = 54;
    private static final int TURN_Y = 78;
    private static final int HINT_1_Y = 102;
    private static final int HINT_2_Y = 114;
    private static final int ACTION_BUTTON_Y = 132;
    private static final int CLOSE_BUTTON_Y = 156;

    private final BlockPos pos;
    private boolean assembled;
    private boolean controlling;
    private boolean otherPilot;
    private float throttle;
    private float turn;
    private boolean remoteClosed;
    private int actionCooldown;
    private int heartbeatTick = 5;

    private Button assembleButton;

    public HelmScreen(HelmScreenStatePayload initial) {
        super(Component.translatable("gui.aeronautics_helm.title"));
        this.pos = initial.pos();
        this.assembled = initial.assembled();
        this.controlling = initial.controlling();
        this.otherPilot = initial.otherPilot();
        if (initial.controlling()) {
            this.throttle = initial.throttle();
            this.turn = initial.turn();
        }
    }

    public boolean isFor(BlockPos other) {
        return this.pos.equals(other);
    }

    public void applyState(HelmScreenStatePayload state) {
        this.assembled = state.assembled();
        this.controlling = state.controlling();
        this.otherPilot = state.otherPilot();
        if (this.otherPilot) {
            this.throttle = 0.0F;
            this.turn = 0.0F;
        }
        if (this.assembleButton != null) {
            this.assembleButton.active = !this.assembled && this.actionCooldown <= 0;
        }
    }

    public void closeFromServer() {
        this.remoteClosed = true;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft != null) {
            minecraft.setScreen(null);
        }
    }

    @Override
    public void init() {
        super.init();

        int left = this.left();
        int top = this.top();

        if (!this.assembled) {
            this.assembleButton = this.addRenderableWidget(
                    Button.builder(
                            Component.translatable("gui.aeronautics_helm.assemble"),
                            button -> this.requestAssembly()
                    ).bounds(left + (PANEL_WIDTH - 140) / 2, top + ACTION_BUTTON_Y, 140, 20).build()
            );
            this.assembleButton.active = this.actionCooldown <= 0;
        }

        this.addRenderableWidget(
                Button.builder(
                        Component.translatable("gui.aeronautics_helm.close"),
                        button -> this.onClose()
                ).bounds(left + (PANEL_WIDTH - 80) / 2, top + CLOSE_BUTTON_Y, 80, 20).build()
        );
    }

    @Override
    public void tick() {
        if (this.actionCooldown > 0) {
            this.actionCooldown--;
            if (this.assembleButton != null) {
                this.assembleButton.active = !this.assembled && this.actionCooldown <= 0;
            }
        }

        if (!this.assembled || this.otherPilot) {
            this.throttle = 0.0F;
            this.turn = 0.0F;
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.getWindow() == null) {
            return;
        }

        long window = minecraft.getWindow().getWindow();
        boolean forward = InputConstants.isKeyDown(window, GLFW.GLFW_KEY_W);
        boolean backward = InputConstants.isKeyDown(window, GLFW.GLFW_KEY_S);
        boolean left = InputConstants.isKeyDown(window, GLFW.GLFW_KEY_A);
        boolean right = InputConstants.isKeyDown(window, GLFW.GLFW_KEY_D);

        float newThrottle = (forward ? 1.0F : 0.0F) - (backward ? 1.0F : 0.0F);
        float newTurn = (left ? 1.0F : 0.0F) - (right ? 1.0F : 0.0F);
        boolean changed = newThrottle != this.throttle || newTurn != this.turn;
        this.throttle = newThrottle;
        this.turn = newTurn;

        this.heartbeatTick++;
        if (changed || this.heartbeatTick >= 5) {
            this.heartbeatTick = 0;
            PacketDistributor.sendToServer(
                    new HelmControlPayload(this.pos, this.throttle, this.turn, true)
            );
        }
    }

    private void requestAssembly() {
        if (this.actionCooldown > 0 || this.assembled || this.minecraft == null) {
            return;
        }
        this.actionCooldown = 20;
        if (this.assembleButton != null) {
            this.assembleButton.active = false;
        }
        PacketDistributor.sendToServer(new HelmActionPayload(this.pos, HelmActionPayload.ACTION_ASSEMBLE));
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 0x88000000);

        int left = this.left();
        int top = this.top();
        graphics.fill(left - 2, top - 2, left + PANEL_WIDTH + 2, top + PANEL_HEIGHT + 2, 0xFF63492B);
        graphics.fill(left, top, left + PANEL_WIDTH, top + PANEL_HEIGHT, 0xEE211A12);
        graphics.fill(left + 1, top + 1, left + PANEL_WIDTH - 1, top + PANEL_HEIGHT - 1, 0xEE2C2318);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);

        int left = this.left();
        int top = this.top();

        graphics.drawCenteredString(this.font, this.title, left + PANEL_WIDTH / 2, top + TITLE_Y, 0xF4E8CE);

        Component status;
        int statusColor;
        if (!this.assembled) {
            status = Component.translatable("gui.aeronautics_helm.status.unassembled");
            statusColor = 0xE2A84C;
        } else if (this.otherPilot) {
            status = Component.translatable("gui.aeronautics_helm.status.occupied");
            statusColor = 0xD86D4E;
        } else if (this.controlling) {
            status = Component.translatable("gui.aeronautics_helm.status.controlling");
            statusColor = 0x7FD481;
        } else {
            status = Component.translatable("gui.aeronautics_helm.status.ready");
            statusColor = 0xC9BDA5;
        }
        graphics.drawCenteredString(this.font, status, left + PANEL_WIDTH / 2, top + STATUS_Y, statusColor);

        Component throttleLabel = Component.translatable("gui.aeronautics_helm.throttle");
        Component steeringLabel = Component.translatable("gui.aeronautics_helm.steering");
        graphics.drawString(this.font, throttleLabel, left + 22, top + THROTTLE_Y, 0xD8CDB6, false);
        graphics.drawString(this.font, steeringLabel, left + 22, top + TURN_Y, 0xD8CDB6, false);

        this.drawBidirectionalBar(
                graphics,
                left + 104,
                top + THROTTLE_Y - 1,
                152,
                this.throttle,
                0xFF70C972,
                0xFFD76A4C
        );
        this.drawBidirectionalBar(
                graphics,
                left + 104,
                top + TURN_Y - 1,
                152,
                this.turn,
                0xFF6EA8DA,
                0xFFD7A64B
        );

        graphics.drawCenteredString(
                this.font,
                Component.translatable("gui.aeronautics_helm.hint.keys"),
                left + PANEL_WIDTH / 2,
                top + HINT_1_Y,
                0xBDB29B
        );
        graphics.drawCenteredString(
                this.font,
                Component.translatable("gui.aeronautics_helm.hint.exit"),
                left + PANEL_WIDTH / 2,
                top + HINT_2_Y,
                0x9C917C
        );
    }

    private void drawBidirectionalBar(GuiGraphics graphics, int x, int y, int width, float value,
                                      int positiveColor, int negativeColor) {
        int half = width / 2;
        int center = x + half;
        graphics.fill(x - 1, y - 1, x + width + 1, y + 9, 0xFF0B0907);
        graphics.fill(x, y, x + width, y + 8, 0xFF3B3328);

        float clamped = Mth.clamp(value, -1.0F, 1.0F);
        int fill = Math.round(Math.abs(clamped) * half);
        if (fill > 0) {
            if (clamped >= 0.0F) {
                graphics.fill(center, y, center + fill, y + 8, positiveColor);
            } else {
                graphics.fill(center - fill, y, center, y + 8, negativeColor);
            }
        }
        graphics.fill(center - 1, y - 2, center + 1, y + 10, 0xFFC9BDA5);
    }

    @Override
    public void removed() {
        if (!this.remoteClosed && this.assembled) {
            PacketDistributor.sendToServer(new HelmControlPayload(this.pos, 0.0F, 0.0F, false));
        }
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        // Sable's physics has to keep running while the helm is open.
        return false;
    }

    private int left() {
        return (this.width - PANEL_WIDTH) / 2;
    }

    private int top() {
        return (this.height - PANEL_HEIGHT) / 2;
    }
}
