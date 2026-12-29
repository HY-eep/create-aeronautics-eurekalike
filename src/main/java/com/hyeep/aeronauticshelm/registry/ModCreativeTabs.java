package com.hyeep.aeronauticshelm.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

public final class ModCreativeTabs {
    /**
     * Vanilla's functional-blocks tab.  The field on CreativeModeTabs is
     * private in the vanilla class file and only exposed by a NeoForge access
     * transformer, so the key is created directly to keep this build able to
     * run against a plain Mojang-mapped jar as well.
     */
    private static final ResourceKey<CreativeModeTab> FUNCTIONAL_BLOCKS_TAB = ResourceKey.create(
            Registries.CREATIVE_MODE_TAB,
            ResourceLocation.fromNamespaceAndPath("minecraft", "functional_blocks")
    );

    /**
     * Create's main tab.  It is only used when Create happens to be present;
     * Create is an optional dependency, so this must never be a hard link.
     */
    private static final ResourceKey<CreativeModeTab> CREATE_BASE_TAB = ResourceKey.create(
            Registries.CREATIVE_MODE_TAB,
            ResourceLocation.fromNamespaceAndPath("create", "base")
    );

    public static void onBuildContents(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(FUNCTIONAL_BLOCKS_TAB)
                || event.getTabKey().equals(CREATE_BASE_TAB)) {
            event.accept(ModItems.OAK_SHIP_HELM.get());
        }
    }

    private ModCreativeTabs() {
    }
}
