package me.thanhtnt2.fluidcompat.compat.mekanismdieselgenerators.mixin.impl;

import me.thanhtnt2.fluidcompat.compat.mekanismdieselgenerators.MdgPumpBridge;
import me.thanhtnt2.fluidcompat.compat.mekanismdieselgenerators.MdgPumpState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.jambonbeurre78.mdg.compat.create.AuxDriveBlockEntity", remap = false)
public class AuxDriveBlockEntityMixin {

    @Unique
    private MdgPumpState fluidcompat$state;

    @Unique
    private BlockPos fluidcompat$inletCell;

    @Redirect(
            method = "draw(I)I",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;getFluidState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/FluidState;",
                    remap = false),
            require = 0,
            remap = false)
    private FluidState fluidcompat$noteInletAndReadFluid(Level level, BlockPos inletCell) {
        BlockPos immutable = inletCell.immutable();
        this.fluidcompat$inletCell = immutable;
        return MdgPumpBridge.fluidStateForDraw((BlockEntity) (Object) this, level, immutable, fluidcompat$state());
    }

    @ModifyArg(
            method = "draw(I)I",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/neoforged/neoforge/fluids/capability/templates/FluidTank;fill(Lnet/neoforged/neoforge/fluids/FluidStack;Lnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;)I",
                    ordinal = 0,
                    remap = false),
            index = 0,
            require = 0,
            remap = false)
    private FluidStack fluidcompat$payForDrawnWater(FluidStack requested) {
        return MdgPumpBridge.payForDrawnWater(
                (BlockEntity) (Object) this, this.fluidcompat$inletCell, fluidcompat$state(), requested);
    }

    @Inject(method = "draw(I)I", at = @At("RETURN"), require = 0, remap = false)
    private void fluidcompat$clearInletCell(int requested, CallbackInfoReturnable<Integer> cir) {
        this.fluidcompat$inletCell = null;
    }

    @Unique
    private MdgPumpState fluidcompat$state() {
        if (this.fluidcompat$state == null) {
            this.fluidcompat$state = new MdgPumpState();
        }
        return this.fluidcompat$state;
    }
}
