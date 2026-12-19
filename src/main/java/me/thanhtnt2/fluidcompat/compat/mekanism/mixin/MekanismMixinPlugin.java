package me.thanhtnt2.fluidcompat.compat.mekanism.mixin;

import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import me.thanhtnt2.fluidcompat.compat.GuardedCompatMixinPlugin;
import me.thanhtnt2.fluidcompat.compat.mekanism.MekanismCompatModule;
import me.thanhtnt2.fluidcompat.compat.mekanism.guard.MekanismShapes;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.service.MixinService;

public final class MekanismMixinPlugin extends GuardedCompatMixinPlugin {

    private static final String THIN_MIXIN = "TileEntityElectricPumpThinMixin";
    private static final String PLENISHER_MIXIN = "TileEntityFluidicPlenisherMixin";

    public MekanismMixinPlugin() {
        super(MekanismCompatModule.ID,
                MekanismCompatModule.ELECTRIC_PUMP_CLASS,
                MekanismShapes::isElectricPumpHookable);
    }

    @Override
    public boolean shouldApplyMixin(String targetClass, String mixinClassName) {
        if (mixinClassName.endsWith(PLENISHER_MIXIN)) {
            boolean fits = checkTarget(MekanismCompatModule.PLENISHER_CLASS, MekanismShapes::isPlenisherHookable);
            CompatMixinState.record(MekanismCompatModule.PLENISHER_ID, fits);
            return fits;
        }
        boolean pumpBase = super.shouldApplyMixin(targetClass, mixinClassName);
        if (!mixinClassName.endsWith(THIN_MIXIN)) {
            return pumpBase;
        }
        if (!pumpBase) {
            CompatMixinState.record(MekanismCompatModule.THIN_WATER_ID, false);
            return false;
        }
        boolean fits = checkTarget(MekanismCompatModule.ELECTRIC_PUMP_CLASS, MekanismShapes::isElectricPumpThinHookable);
        CompatMixinState.record(MekanismCompatModule.THIN_WATER_ID, fits);
        return fits;
    }

    private static boolean checkTarget(String className, java.util.function.Predicate<ClassNode> predicate) {
        try {
            ClassNode node = MixinService.getService().getBytecodeProvider().getClassNode(className);
            return predicate.test(node);
        } catch (Exception exception) {
            return false;
        }
    }
}
