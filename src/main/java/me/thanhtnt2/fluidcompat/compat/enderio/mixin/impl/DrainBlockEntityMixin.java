package me.thanhtnt2.fluidcompat.compat.enderio.mixin.impl;

import me.thanhtnt2.fluidcompat.compat.enderio.EnderIoDrainState;
import me.thanhtnt2.fluidcompat.compat.enderio.EnderIoThinLayer;
import me.thanhtnt2.fluidcompat.core.thin.ThinFluidPolicy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.enderio.enderio.content.machines.drain.DrainBlockEntity", remap = false)
public class DrainBlockEntityMixin {

    @Unique
    private int fluidcompat$paidMillibuckets = -1;

    @Unique
    private BlockState fluidcompat$scannedState;

    @Unique
    private long fluidcompat$lastDrainFluidsTick = Long.MIN_VALUE;

    @Unique
    private final EnderIoDrainState fluidcompat$drainState = new EnderIoDrainState();

    @Inject(method = "drainFluids()V", at = @At("HEAD"), remap = false)
    private void fluidcompat$markDrainActive(CallbackInfo ci) {
        BlockEntity self = (BlockEntity) (Object) this;
        Level level = self.getLevel();
        if (level != null) {
            this.fluidcompat$lastDrainFluidsTick = level.getGameTime();
        }
        this.fluidcompat$paidMillibuckets = -1;
        this.fluidcompat$scannedState = null;
    }

    @Redirect(
            method = "drainFluids()V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;", remap = false),
            remap = false)
    private BlockState fluidcompat$captureScannedBlock(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        this.fluidcompat$scannedState = state;
        return state;
    }

    @Redirect(
            method = "isActive()Z",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/material/FluidState;isSource()Z", remap = false),
            remap = false)
    private boolean fluidcompat$isSourceForActive(FluidState state) {
        BlockEntity self = (BlockEntity) (Object) this;
        Level level = self.getLevel();
        BlockState below = level != null ? level.getBlockState(self.getBlockPos().below()) : null;
        return EnderIoThinLayer.isSourceForDrain(state, below);
    }

    @Redirect(
            method = "drainFluids()V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/material/FluidState;isSource()Z", remap = false),
            remap = false)
    private boolean fluidcompat$isSourceForDrain(FluidState state) {
        return EnderIoThinLayer.isSourceForDrain(state, this.fluidcompat$scannedState);
    }

    @Redirect(
            method = {"isActive()Z", "drainFluids()V"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/material/FluidState;getType()Lnet/minecraft/world/level/material/Fluid;", remap = false),
            remap = false)
    private Fluid fluidcompat$fluidForDrain(FluidState state) {
        return EnderIoThinLayer.fluidForDrain(state);
    }

    // ordinal 0 is state.liquid() -> Blocks.AIR; ordinal 1 (WATERLOGGED=false) stays untouched
    @Redirect(
            method = "drainFluids()V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z", ordinal = 0, remap = false),
            remap = false)
    private boolean fluidcompat$removeLiquidCell(Level level, BlockPos pos, BlockState replacement, int flags) {
        BlockState current = level.getBlockState(pos);
        FluidState before = current.getFluidState();
        if (!ThinFluidPolicy.isLiquidBlockCell(current) || before.isSource() || before.isEmpty()) {
            this.fluidcompat$paidMillibuckets = -1;
            return level.setBlock(pos, replacement, flags);
        }
        BlockEntity self = (BlockEntity) (Object) this;
        this.fluidcompat$paidMillibuckets = EnderIoThinLayer.takeLayer(
                self, level, pos, fluidcompat$machineId(), this.fluidcompat$drainState);
        return true;
    }

    @ModifyArg(
            method = "drainFluids()V",
            at = @At(value = "INVOKE", target = "Lcom/enderio/enderio/foundation/io/fluid/TankAccess;fill(Lcom/enderio/enderio/foundation/attachment/FluidTankUser;Lnet/neoforged/neoforge/fluids/FluidStack;Lnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;)I", ordinal = 1, remap = false),
            index = 1,
            remap = false)
    private FluidStack fluidcompat$fillWhatWasPaid(FluidStack bucket) {
        int paid = this.fluidcompat$paidMillibuckets;
        this.fluidcompat$paidMillibuckets = -1;
        FluidStack normalized = EnderIoThinLayer.normalizeStack(bucket);
        if (paid < 0) {
            return normalized;
        }
        return paid == 0 ? FluidStack.EMPTY : normalized.copyWithAmount(Math.min(paid, normalized.getAmount()));
    }

    @Inject(method = "drainFluids()V", at = @At("RETURN"), remap = false)
    private void fluidcompat$clearDrainState(CallbackInfo ci) {
        this.fluidcompat$paidMillibuckets = -1;
        this.fluidcompat$scannedState = null;
    }

    @Inject(method = "serverTick()V", at = @At("TAIL"), remap = false)
    private void fluidcompat$sweepLeftovers(CallbackInfo ci) {
        BlockEntity self = (BlockEntity) (Object) this;
        Level level = self.getLevel();
        if (level == null || level.getGameTime() == this.fluidcompat$lastDrainFluidsTick) {
            return;
        }
        EnderIoThinLayer.trySweepTick(self, fluidcompat$machineId(), this.fluidcompat$drainState);
    }

    @Unique
    private ResourceLocation fluidcompat$machineId() {
        BlockEntity self = (BlockEntity) (Object) this;
        ResourceLocation key = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(self.getType());
        return key != null ? key : ResourceLocation.fromNamespaceAndPath("enderio", "drain");
    }
}
