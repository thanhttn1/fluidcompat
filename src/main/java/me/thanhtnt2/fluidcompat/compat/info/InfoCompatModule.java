package me.thanhtnt2.fluidcompat.compat.info;

import me.thanhtnt2.fluidcompat.api.compat.CompatModule;

public final class InfoCompatModule implements CompatModule {

    private final String id;
    private final String modId;
    private final String displayName;

    public InfoCompatModule(String id, String modId, String displayName) {
        this.id = id;
        this.modId = modId;
        this.displayName = displayName;
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public String modId() {
        return modId;
    }

    @Override
    public String displayName() {
        return displayName;
    }

    @Override
    public void initialize() {
    }
}
