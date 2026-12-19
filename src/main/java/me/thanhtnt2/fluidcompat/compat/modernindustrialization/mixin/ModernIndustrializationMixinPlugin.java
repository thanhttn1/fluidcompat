package me.thanhtnt2.fluidcompat.compat.modernindustrialization.mixin;

import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import me.thanhtnt2.fluidcompat.compat.GuardedCompatMixinPlugin;
import me.thanhtnt2.fluidcompat.compat.modernindustrialization.ModernIndustrializationCompatModule;
import me.thanhtnt2.fluidcompat.compat.modernindustrialization.guard.MiPumpShapes;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.service.MixinService;

public final class ModernIndustrializationMixinPlugin extends GuardedCompatMixinPlugin {

    private static final String THIN_WATER_MIXIN = "AbstractWaterPumpThinWaterMixin";

    public ModernIndustrializationMixinPlugin() {
        super(ModernIndustrializationCompatModule.ID,
                ModernIndustrializationCompatModule.PUMP_CLASS,
                MiPumpShapes::isChargeHookable);
    }

    @Override
    public boolean shouldApplyMixin(String targetClass, String mixinClassName) {
        boolean chargeApplies = super.shouldApplyMixin(targetClass, mixinClassName);
        if (!mixinClassName.endsWith(THIN_WATER_MIXIN)) {
            return chargeApplies;
        }
        if (!chargeApplies) {
            CompatMixinState.record(ModernIndustrializationCompatModule.THIN_WATER_ID, false);
            return false;
        }
        boolean fits = checkThinWater();
        CompatMixinState.record(ModernIndustrializationCompatModule.THIN_WATER_ID, fits);
        return fits;
    }

    private static boolean checkThinWater() {
        try {
            ClassNode target = MixinService.getService().getBytecodeProvider()
                    .getClassNode(ModernIndustrializationCompatModule.PUMP_CLASS);
            return MiPumpShapes.isThinWaterHookable(target);
        } catch (Exception exception) {
            return false;
        }
    }
}
