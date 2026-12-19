package me.thanhtnt2.fluidcompat.compat.immersiveengineering.mixin.impl;

import java.util.List;

import me.thanhtnt2.fluidcompat.compat.immersiveengineering.FinitePumpRules;
import me.thanhtnt2.fluidcompat.compat.immersiveengineering.IePumpState;
import me.thanhtnt2.fluidcompat.compat.immersiveengineering.ThinFluidDrain;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "blusunrize.immersiveengineering.common.blocks.metal.FluidPumpBlockEntity", remap = false)
public abstract class FluidPumpCobbleMixin {

    @Shadow(remap = false)
    @Final
    private List<BlockPos> closedList;

    @Shadow(remap = false)
    private Fluid searchFluid;

    @Unique
    private BlockPos fluidcompat$finiteDrainTarget;

    @Unique
    private final IePumpState fluidcompat$pumpState = new IePumpState();

    @Inject(method = "tickServer()V", at = @At("HEAD"), remap = false)
    private void fluidcompat$enterTickServer(CallbackInfo callback) {
        this.fluidcompat$finiteDrainTarget = null;
        ThinFluidDrain.enterPumpContext((BlockEntity) (Object) this, this.fluidcompat$pumpState);
    }

    @Inject(
            method = "tickServer()V",
            at = @At(value = "INVOKE",
                    target = "Lblusunrize/immersiveengineering/common/util/Utils;drainFluidBlock(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;)Lnet/neoforged/neoforge/fluids/FluidStack;",
                    ordinal = 1,
                    remap = false),
            remap = false)
    private void fluidcompat$rememberFiniteDrain(CallbackInfo callback) {
        Level level = ((BlockEntity) (Object) this).getLevel();
        this.fluidcompat$finiteDrainTarget = FinitePumpRules.finiteDrainTarget(level, this.closedList);
    }

    @Redirect(
            method = "tickServer()V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;setBlockAndUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z",
                    remap = false),
            remap = false)
    private boolean fluidcompat$skipCobbleForFiniteFluid(Level level, BlockPos pos, BlockState state) {
        BlockPos finiteTarget = this.fluidcompat$finiteDrainTarget;
        this.fluidcompat$finiteDrainTarget = null;
        if (FinitePumpRules.shouldSkipCobble(finiteTarget, pos, this.searchFluid)) {
            return false;
        }
        return level.setBlockAndUpdate(pos, state);
    }

    @Inject(method = "tickServer()V", at = @At("RETURN"), remap = false)
    private void fluidcompat$exitTickServer(CallbackInfo callback) {
        this.fluidcompat$finiteDrainTarget = null;
        ThinFluidDrain.exitPumpContext();
    }
}
