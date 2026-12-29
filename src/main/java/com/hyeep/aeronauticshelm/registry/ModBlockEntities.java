package com.hyeep.aeronauticshelm.registry;

import com.hyeep.aeronauticshelm.AeronauticsHelm;
import com.hyeep.aeronauticshelm.blockentity.ShipHelmBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> REGISTRY =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, AeronauticsHelm.MOD_ID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ShipHelmBlockEntity>> OAK_SHIP_HELM =
            REGISTRY.register(
                    "oak_ship_helm",
                    () -> BlockEntityType.Builder
                            .of(ShipHelmBlockEntity::new, ModBlocks.OAK_SHIP_HELM.get())
                            .build(null)
            );

    private ModBlockEntities() {
    }
}
