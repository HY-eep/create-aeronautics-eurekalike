package com.hyeep.aeronauticshelm.registry;

import com.hyeep.aeronauticshelm.AeronauticsHelm;
import com.hyeep.aeronauticshelm.block.ShipHelmBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks REGISTRY = DeferredRegister.createBlocks(AeronauticsHelm.MOD_ID);

    public static final DeferredBlock<ShipHelmBlock> OAK_SHIP_HELM = REGISTRY.register(
            "oak_ship_helm",
            () -> new ShipHelmBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(2.5F)
                    .sound(net.minecraft.world.level.block.SoundType.WOOD)
                    .noOcclusion())
    );

    private ModBlocks() {
    }
}
