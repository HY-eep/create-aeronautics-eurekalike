package com.hyeep.aeronauticshelm.network;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModPayloads {
    private ModPayloads() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("2");
        registrar.playToClient(
                HelmScreenStatePayload.TYPE,
                HelmScreenStatePayload.STREAM_CODEC,
                HelmScreenStatePayload::handle
        );
        registrar.playToServer(
                HelmControlPayload.TYPE,
                HelmControlPayload.STREAM_CODEC,
                HelmControlPayload::handle
        );
        registrar.playToServer(
                HelmActionPayload.TYPE,
                HelmActionPayload.STREAM_CODEC,
                HelmActionPayload::handle
        );
    }
}
