package me.thanhtnt2.fluidcompat.compat.mekanismdieselgenerators.mixin.impl;

import me.thanhtnt2.fluidcompat.compat.mekanismdieselgenerators.MdgLiftPumpBridge;
import me.thanhtnt2.fluidcompat.compat.mekanismdieselgenerators.MdgPumpState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.jambonbeurre78.mdg.process.ProcessControllerBlockEntity", remap = false)
public class ProcessControllerBlockEntityMixin {

    @Unique
    private MdgPumpState fluidcompat$liftState;

    @Unique
    private BlockPos fluidcompat$liftIntakePos;

    @Unique
    private boolean fluidcompat$isLiftTick;

    @Inject(method = "tickRefinery()V", at = @At("HEAD"), require = 0, remap = false)
    private void fluidcompat$resetLiftTick(CallbackInfo ci) {
        this.fluidcompat$isLiftTick = false;
        this.fluidcompat$liftIntakePos = null;
    }

    @Redirect(
            method = "seaBelow()Z",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;getFluidState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/FluidState;",
                    remap = false),
            require = 0,
            remap = false)
    private FluidState fluidcompat$captureLiftIntake(Level level, BlockPos intakePos) {
        BlockPos immutable = intakePos.immutable();
        this.fluidcompat$isLiftTick = true;
        this.fluidcompat$liftIntakePos = immutable;
        return MdgLiftPumpBridge.fluidStateForSeaBelow(
                (BlockEntity) (Object) this, level, immutable, fluidcompat$liftState());
    }

    @Redirect(
            method = "tickRefinery()V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/neoforged/neoforge/fluids/capability/templates/FluidTank;fill(Lnet/neoforged/neoforge/fluids/FluidStack;Lnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;)I",
                    ordinal = 2,
                    remap = false),
            require = 0,
            remap = false)
    private int fluidcompat$chargeLiftPump(FluidTank tank, FluidStack requested, IFluidHandler.FluidAction action) {
        if (!this.fluidcompat$isLiftTick || action != IFluidHandler.FluidAction.EXECUTE) {
            return tank.fill(requested, action);
        }
        int roomMb = tank.getSpace();
        FluidStack paid = MdgLiftPumpBridge.payForLiftSeawater(
                (BlockEntity) (Object) this, this.fluidcompat$liftIntakePos, fluidcompat$liftState(), requested, roomMb);
        return paid.isEmpty() ? 0 : tank.fill(paid, action);
    }

    @Inject(method = "tickRefinery()V", at = @At("RETURN"), require = 0, remap = false)
    private void fluidcompat$clearLiftTick(CallbackInfo ci) {
        this.fluidcompat$isLiftTick = false;
        this.fluidcompat$liftIntakePos = null;
    }

    @Unique
    private MdgPumpState fluidcompat$liftState() {
        if (this.fluidcompat$liftState == null) {
            this.fluidcompat$liftState = new MdgPumpState();
        }
        return this.fluidcompat$liftState;
    }
}
