package me.thanhtnt2.fluidcompat.api.compat;

import net.neoforged.bus.api.IEventBus;

public interface CompatModule {

    String id();

    String modId();

    String displayName();

    default void registerModBus(IEventBus modBus) {
    }

    default void registerClient(IEventBus modBus) {
    }

    // phase 1: runs before initialize() so pipe-consuming modules see all contributed classes regardless of order
    default void contributePipes() {
    }

    void initialize();
}
