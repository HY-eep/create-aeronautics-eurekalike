package com.hyeep.aeronauticshelm.network;

import com.hyeep.aeronauticshelm.AeronauticsHelm;
import com.hyeep.aeronauticshelm.blockentity.ShipHelmBlockEntity;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client-to-server console action.  Only one action currently exists, but the
 * integer discriminator keeps the door open for a disassemble action without
 * an incompatible network change.
 */
public record HelmActionPayload(BlockPos pos, int action) implements CustomPacketPayload {

    public static final int ACTION_ASSEMBLE = 0;

    public static final CustomPacketPayload.Type<HelmActionPayload> TYPE =
            new CustomPacketPayload.Type<>(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                    AeronauticsHelm.MOD_ID, "helm_action"
            ));

    public static final StreamCodec<ByteBuf, HelmActionPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC,
            HelmActionPayload::pos,
            ByteBufCodecs.VAR_INT,
            HelmActionPayload::action,
            HelmActionPayload::new
    );

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(HelmActionPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }

        ServerLevel level = player.serverLevel();
        context.enqueueWork(() -> {
            if (player.isRemoved() || player.level() != level) {
                return;
            }
            BlockEntity blockEntity = level.getBlockEntity(payload.pos());
            if (blockEntity instanceof ShipHelmBlockEntity helm) {
                helm.handleAction(player, payload.action());
            }
        });
    }
}
