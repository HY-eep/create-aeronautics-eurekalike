package com.hyeep.aeronauticshelm.network;

import com.hyeep.aeronauticshelm.AeronauticsHelm;
import com.hyeep.aeronauticshelm.client.ClientPayloadHandler;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server-to-client helm state.  Five booleans are packed into {@link #flags}
 * so the codec stays below Minecraft's six-field composite limit.
 */
public record HelmScreenStatePayload(BlockPos pos, int flags, float throttle, float turn)
        implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<HelmScreenStatePayload> TYPE =
            new CustomPacketPayload.Type<>(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                    AeronauticsHelm.MOD_ID, "helm_state"
            ));

    public static final int FLAG_ASSEMBLED = 1;
    public static final int FLAG_CONTROLLING = 1 << 1;
    public static final int FLAG_OTHER_PILOT = 1 << 2;
    public static final int FLAG_OPEN_SCREEN = 1 << 3;
    public static final int FLAG_CLOSE_SCREEN = 1 << 4;

    public static final StreamCodec<ByteBuf, HelmScreenStatePayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC,
            HelmScreenStatePayload::pos,
            ByteBufCodecs.VAR_INT,
            HelmScreenStatePayload::flags,
            ByteBufCodecs.FLOAT,
            HelmScreenStatePayload::throttle,
            ByteBufCodecs.FLOAT,
            HelmScreenStatePayload::turn,
            HelmScreenStatePayload::new
    );

    public boolean assembled() {
        return (this.flags & FLAG_ASSEMBLED) != 0;
    }

    public boolean controlling() {
        return (this.flags & FLAG_CONTROLLING) != 0;
    }

    public boolean otherPilot() {
        return (this.flags & FLAG_OTHER_PILOT) != 0;
    }

    public boolean openScreen() {
        return (this.flags & FLAG_OPEN_SCREEN) != 0;
    }

    public boolean closeScreen() {
        return (this.flags & FLAG_CLOSE_SCREEN) != 0;
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(HelmScreenStatePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.flow() == PacketFlow.CLIENTBOUND) {
                ClientPayloadHandler.handleScreenState(payload);
            }
        });
    }
}
