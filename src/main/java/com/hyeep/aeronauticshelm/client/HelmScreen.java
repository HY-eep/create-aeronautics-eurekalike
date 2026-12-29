package com.hyeep.aeronauticshelm.client;

import com.hyeep.aeronauticshelm.network.HelmActionPayload;
import com.hyeep.aeronauticshelm.network.HelmScreenStatePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Management console for the helm.
 *
 * <p>This screen is not a driving interface.  Before assembly it is opened by
 * a normal right-click; after assembly it is opened only by shift-right-click.
 * Driving itself happens screen-less and is handled by {@link HelmClientInput}.</p>
 */
public class HelmScreen extends Screen {
    private static final int PANEL_WIDTH = 280;
    private static final int PANEL_HEIGHT_UNASSEMBLED = 148;
    private static final int PANEL_HEIGHT_ASSEMBLED = 140;
    private static final int TITLE_Y = 10;
    private static final int STATUS_Y = 30;
    private static final int HINT_1_Y = 54;
    private static final int HINT_2_Y = 68;
    private static final int HINT_3_Y = 82;
    private static final int HINT_4_Y = 96;
    private static final int ASSEMBLE_BUTTON_Y = 96;
    private static final int CLOSE_BUTTON_ASSEMBLED_Y = 114;
    private static final int CLOSE_BUTTON_UNASSEMBLED_Y = 122;

    private final BlockPos pos;
    private boolean assembled;
    private boolean otherPilot;
    private int actionCooldown;
    private Button assembleButton;
    private int panelHeight = PANEL_HEIGHT_UNASSEMBLED;

    public HelmScreen(HelmScreenStatePayload initial) {
        super(Component.translatable("gui.aeronautics_helm.title"));
        this.pos = initial.pos();
        this.assembled = initial.assembled();
        this.otherPilot = initial.otherPilot();
        this.panelHeight = this.assembled ? PANEL_HEIGHT_ASSEMBLED : PANEL_HEIGHT_UNASSEMBLED;
    }

    public boolean isFor(BlockPos other) {
        return this.pos.equals(other);
    }

    public void applyState(HelmScreenStatePayload state) {
        this.assembled = state.assembled();
        this.otherPilot = state.otherPilot();
        if (this.assembleButton != null) {
            this.assembleButton.active = !this.assembled && this.actionCooldown <= 0;
        }
    }

    public void closeFromServer() {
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
                    ).bounds(left + (PANEL_WIDTH - 140) / 2, top + ASSEMBLE_BUTTON_Y, 140, 20).build()
            );
            this.assembleButton.active = this.actionCooldown <= 0;
        }

        int closeButtonY = this.assembled ? CLOSE_BUTTON_ASSEMBLED_Y : CLOSE_BUTTON_UNASSEMBLED_Y;
        this.addRenderableWidget(
                Button.builder(
                        Component.translatable("gui.aeronautics_helm.close"),
                        button -> this.onClose()
                ).bounds(left + (PANEL_WIDTH - 80) / 2, top + closeButtonY, 80, 20).build()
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
        graphics.fill(left - 2, top - 2, left + PANEL_WIDTH + 2, top + this.panelHeight + 2, 0xFF63492B);
        graphics.fill(left, top, left + PANEL_WIDTH, top + this.panelHeight, 0xEE211A12);
        graphics.fill(left + 1, top + 1, left + PANEL_WIDTH - 1, top + this.panelHeight - 1, 0xEE2C2318);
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
        } else {
            status = Component.translatable("gui.aeronautics_helm.status.ready");
            statusColor = 0xC9BDA5;
        }
        graphics.drawCenteredString(this.font, status, left + PANEL_WIDTH / 2, top + STATUS_Y, statusColor);

        if (!this.assembled) {
            drawHint(graphics, left, top, HINT_1_Y, "gui.aeronautics_helm.hint.assemble");
            drawHint(graphics, left, top, HINT_2_Y, "gui.aeronautics_helm.hint.after");
        } else {
            drawHint(graphics, left, top, HINT_1_Y, "gui.aeronautics_helm.hint.keys");
            drawHint(graphics, left, top, HINT_2_Y, "gui.aeronautics_helm.hint.drive");
            drawHint(graphics, left, top, HINT_3_Y, "gui.aeronautics_helm.hint.open");
            drawHint(graphics, left, top, HINT_4_Y, "gui.aeronautics_helm.hint.exit");
        }
    }

    private void drawHint(GuiGraphics graphics, int left, int top, int y, String translationKey) {
        graphics.drawCenteredString(
                this.font,
                Component.translatable(translationKey),
                left + PANEL_WIDTH / 2,
                top + y,
                0xBDB29B
        );
    }

    @Override
    public boolean isPauseScreen() {
        // The world (and Sable's physics) must keep running while the console is open.
        return false;
    }

    private int left() {
        return (this.width - PANEL_WIDTH) / 2;
    }

    private int top() {
        return (this.height - this.panelHeight) / 2;
    }
}
