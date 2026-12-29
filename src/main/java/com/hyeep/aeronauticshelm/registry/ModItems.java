package com.hyeep.aeronauticshelm.registry;

import com.hyeep.aeronauticshelm.AeronauticsHelm;
import net.minecraft.world.item.BlockItem;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items REGISTRY = DeferredRegister.createItems(AeronauticsHelm.MOD_ID);

    public static final DeferredItem<BlockItem> OAK_SHIP_HELM = REGISTRY.registerSimpleBlockItem(
            "oak_ship_helm", ModBlocks.OAK_SHIP_HELM
    );

    private ModItems() {
    }
}
