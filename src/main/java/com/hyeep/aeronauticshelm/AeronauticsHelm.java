package com.hyeep.aeronauticshelm;

import com.hyeep.aeronauticshelm.network.ModPayloads;
import com.hyeep.aeronauticshelm.registry.ModBlockEntities;
import com.hyeep.aeronauticshelm.registry.ModBlocks;
import com.hyeep.aeronauticshelm.registry.ModCreativeTabs;
import com.hyeep.aeronauticshelm.registry.ModItems;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/**
 * 航空学：船舵 (Create Aeronautics: Eureka-like Helm).
 *
 * <p>A deliberately small addon: one block, one block entity and its network
 * payloads.  The block turns a connected structure into a Sable sub-level and
 * lets a player steer that sub-level from a screen-less driving session.</p>
 */
@Mod(AeronauticsHelm.MOD_ID)
public final class AeronauticsHelm {
    public static final String MOD_ID = "aeronautics_helm";
    public static final Logger LOGGER = LogUtils.getLogger();

    public AeronauticsHelm(IEventBus modEventBus, ModContainer modContainer) {
        ModBlocks.REGISTRY.register(modEventBus);
        ModItems.REGISTRY.register(modEventBus);
        ModBlockEntities.REGISTRY.register(modEventBus);

        modEventBus.addListener(ModPayloads::register);
        modEventBus.addListener(ModCreativeTabs::onBuildContents);
    }
}
