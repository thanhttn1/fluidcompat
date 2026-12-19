package me.thanhtnt2.fluidcompat.compat.mekanismelements.mixin.impl;

import me.thanhtnt2.fluidcompat.compat.mekanismelements.SeawaterThinWater;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "fixdol.mekanismelements.common.tile.machine.TileEntitySeawaterPump", remap = false)
public class TileEntitySeawaterPumpThinWaterMixin {

    @Unique
    private static final long DRY_PROBE_INTERVAL_TICKS = 20L;

    @Unique
    private static final long ACTIVE_PROBE_INTERVAL_TICKS = 5L;

    @Unique
    private boolean fluidcompat$overrideFluidToWater;

    @Unique
    private long fluidcompat$lastSweepProbeTick = Long.MIN_VALUE;

    @Unique
    private boolean fluidcompat$lastSweepFound;

    @Redirect(
            method = "onUpdateServer",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/material/FluidState;isSource()Z",
                    ordinal = 0,
                    remap = false),
            remap = false,
            require = 0)
    private boolean fluidcompat$isSourceForPump(FluidState state) {
        this.fluidcompat$overrideFluidToWater = false;
        BlockEntity pump = (BlockEntity) (Object) this;
        Level level = pump.getLevel();
        long now = level != null ? level.getGameTime() : 0L;
        long interval = this.fluidcompat$lastSweepFound ? ACTIVE_PROBE_INTERVAL_TICKS : DRY_PROBE_INTERVAL_TICKS;
        boolean probeDue = this.fluidcompat$lastSweepProbeTick == Long.MIN_VALUE
                || now < this.fluidcompat$lastSweepProbeTick
                || now - this.fluidcompat$lastSweepProbeTick >= interval;

        boolean allowed = SeawaterThinWater.shouldTreatBelowAsWaterSource(
                pump, state, probeDue, this.fluidcompat$lastSweepFound);
        if (probeDue && !SeawaterThinWater.isLiquidBelow(pump)) {
            this.fluidcompat$lastSweepProbeTick = now;
            this.fluidcompat$lastSweepFound = allowed;
        }
        if (allowed && !(state.isSource() && state.getType() == Fluids.WATER)) {
            this.fluidcompat$overrideFluidToWater = true;
        }
        return allowed;
    }

    @Redirect(
            method = "onUpdateServer",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/material/FluidState;getType()Lnet/minecraft/world/level/material/Fluid;",
                    ordinal = 0,
                    remap = false),
            remap = false,
            require = 0)
    private Fluid fluidcompat$fluidForPump(FluidState state) {
        boolean override = this.fluidcompat$overrideFluidToWater;
        this.fluidcompat$overrideFluidToWater = false;
        return SeawaterThinWater.fluidForPump(state, override);
    }
}
