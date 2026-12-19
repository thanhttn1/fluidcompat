package me.thanhtnt2.fluidcompat.compat.immersiveengineering.mixin;

import java.util.List;
import java.util.Set;

import me.thanhtnt2.fluidcompat.compat.CompatMixinState;
import me.thanhtnt2.fluidcompat.compat.immersiveengineering.guard.PumpContract;
import me.thanhtnt2.fluidcompat.compat.immersiveengineering.guard.PumpGuardStatus;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

public final class ImmersiveEngineeringMixinPlugin implements IMixinConfigPlugin {

    private static final Logger LOGGER = LoggerFactory.getLogger("FluidCompat/Mixin");
    private static final String MODULE_ID = "immersiveengineering";
    private static final String PUMP_CLASS = "blusunrize.immersiveengineering.common.blocks.metal.FluidPumpBlockEntity";
    private static final String UTILS_CLASS = "blusunrize.immersiveengineering.common.util.Utils";

    private static volatile PumpContract.Verdict verdict;

    @Override
    public boolean shouldApplyMixin(String targetClass, String mixinClassName) {
        return currentVerdict().ok();
    }

    private static synchronized PumpContract.Verdict currentVerdict() {
        if (verdict == null) {
            verdict = checkImmersiveEngineering();
            CompatMixinState.record(MODULE_ID, verdict.ok());
        }
        return verdict;
    }

    private static PumpContract.Verdict checkImmersiveEngineering() {
        ClassNode pump;
        ClassNode utils;
        try {
            pump = MixinService.getService().getBytecodeProvider().getClassNode(PUMP_CLASS);
            utils = MixinService.getService().getBytecodeProvider().getClassNode(UTILS_CLASS);
        } catch (Exception exception) {
            LOGGER.info("[{}] Immersive Engineering not found, hooks disabled", MODULE_ID);
            return PumpContract.Verdict.notInstalled();
        }
        PumpContract.Verdict result = PumpContract.verify(pump, utils);
        if (!result.ok()) {
            PumpGuardStatus.disable(result.describe());
            LOGGER.warn("[{}] Fluid Pump contract failed, hooks disabled: {}", MODULE_ID, result.describe());
        }
        return result;
    }

    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClass, ClassNode targetClassNode, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClass, ClassNode targetClassNode, String mixinClassName, IMixinInfo mixinInfo) {
    }
}
