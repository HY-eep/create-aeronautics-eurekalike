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
 * Client-to-server steering command.  The screen-less driving controller sends
 * {@code active=true} heartbeats while the player is driving this helm.
 */
public record HelmControlPayload(BlockPos pos, float throttle, float turn, boolean active)
        implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<HelmControlPayload> TYPE =
            new CustomPacketPayload.Type<>(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                    AeronauticsHelm.MOD_ID, "helm_control"
            ));

    public static final StreamCodec<ByteBuf, HelmControlPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC,
            HelmControlPayload::pos,
            ByteBufCodecs.FLOAT,
            HelmControlPayload::throttle,
            ByteBufCodecs.FLOAT,
            HelmControlPayload::turn,
            ByteBufCodecs.BOOL,
            HelmControlPayload::active,
            HelmControlPayload::new
    );

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(HelmControlPayload payload, IPayloadContext context) {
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
                helm.handleControl(player, payload.throttle(), payload.turn(), payload.active());
            }
        });
    }
}
