package me.thanhtnt2.fluidcompat.compat.mekanism.mixin.impl;

import me.thanhtnt2.fluidcompat.compat.mekanism.MekanismPlenisherBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "mekanism.common.tile.machine.TileEntityFluidicPlenisher", remap = false)
public class TileEntityFluidicPlenisherMixin {

    @Unique
    private int fluidcompat$heldLevels;

    @Redirect(
            method = "onUpdateServer()Z",
            at = @At(
                    value = "INVOKE",
                    target = "Lmekanism/common/util/WorldUtils;tryPlaceContainedLiquid(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/neoforged/neoforge/fluids/FluidStack;Lnet/minecraft/core/Direction;)Z",
                    remap = false),
            require = 0,
            remap = false)
    private boolean fluidcompat$placeBelowWithRefund(
            Player player, Level level, BlockPos pos, FluidStack stack, Direction side) {
        return fluidcompat$placeAndRecordHeld(player, level, pos, stack, side);
    }

    @ModifyArg(
            method = "onUpdateServer()Z",
            at = @At(
                    value = "INVOKE",
                    target = "Lmekanism/common/capabilities/fluid/BasicFluidTank;extract(ILmekanism/api/Action;Lmekanism/api/AutomationType;)Lnet/neoforged/neoforge/fluids/FluidStack;",
                    remap = false),
            index = 0,
            require = 0,
            remap = false)
    private int fluidcompat$chargeDeltaBelow(int originalAmount) {
        return fluidcompat$consumeHeldRefund(originalAmount);
    }

    @Inject(method = "onUpdateServer()Z", at = @At("RETURN"), require = 0, remap = false)
    private void fluidcompat$clearHeldAfterUpdate(CallbackInfoReturnable<Boolean> cir) {
        this.fluidcompat$heldLevels = 0;
    }

    @Redirect(
            method = "doPlenish()V",
            at = @At(
                    value = "INVOKE",
                    target = "Lmekanism/common/util/WorldUtils;tryPlaceContainedLiquid(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/neoforged/neoforge/fluids/FluidStack;Lnet/minecraft/core/Direction;)Z",
                    remap = false),
            require = 0,
            remap = false)
    private boolean fluidcompat$placeNodeWithRefund(
            Player player, Level level, BlockPos pos, FluidStack stack, Direction side) {
        return fluidcompat$placeAndRecordHeld(player, level, pos, stack, side);
    }

    @ModifyArg(
            method = "doPlenish()V",
            at = @At(
                    value = "INVOKE",
                    target = "Lmekanism/common/capabilities/fluid/BasicFluidTank;extract(ILmekanism/api/Action;Lmekanism/api/AutomationType;)Lnet/neoforged/neoforge/fluids/FluidStack;",
                    remap = false),
            index = 0,
            require = 0,
            remap = false)
    private int fluidcompat$chargeDeltaNode(int originalAmount) {
        return fluidcompat$consumeHeldRefund(originalAmount);
    }

    @Inject(method = "doPlenish()V", at = @At("RETURN"), require = 0, remap = false)
    private void fluidcompat$clearHeldAfterPlenish(CallbackInfo ci) {
        this.fluidcompat$heldLevels = 0;
    }

    @Unique
    private boolean fluidcompat$placeAndRecordHeld(
            Player player, Level level, BlockPos pos, FluidStack stack, Direction side) {
        this.fluidcompat$heldLevels = 0;
        int held = MekanismPlenisherBridge.heldLevelsBeforePlacement(level, pos, stack);
        boolean placed = MekanismPlenisherBridge.invokeTryPlace(player, level, pos, stack, side);
        if (placed) {
            this.fluidcompat$heldLevels = held;
        }
        return placed;
    }

    @Unique
    private int fluidcompat$consumeHeldRefund(int originalAmount) {
        int held = this.fluidcompat$heldLevels;
        this.fluidcompat$heldLevels = 0;
        return MekanismPlenisherBridge.chargeAmountForPlacement(originalAmount, held);
    }
}
