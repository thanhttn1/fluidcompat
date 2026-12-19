package me.thanhtnt2.fluidcompat.compat.adastra.mixin.impl;

import me.thanhtnt2.fluidcompat.compat.adastra.AdAstraPumpBridge;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "earth.terrarium.adastra.common.blockentities.machines.WaterPumpBlockEntity", remap = false)
public class WaterPumpThinWaterMixin {

    @Unique
    private static final long DRY_PROBE_INTERVAL_TICKS = 20L;

    @Unique
    private static final long ACTIVE_PROBE_INTERVAL_TICKS = 5L;

    @Unique
    private long fluidcompat$lastSweepProbeTick = Long.MIN_VALUE;

    @Unique
    private boolean fluidcompat$lastSweepFound;

    @Redirect(
            method = "canPump",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/material/FluidState;is(Lnet/minecraft/world/level/material/Fluid;)Z",
                    ordinal = 0,
                    remap = false),
            remap = false,
            require = 0)
    private boolean fluidcompat$isWaterBelow(FluidState state, Fluid expected) {
        BlockEntity pump = (BlockEntity) (Object) this;
        Level level = pump.getLevel();
        long now = level != null ? level.getGameTime() : 0L;
        long interval = this.fluidcompat$lastSweepFound ? ACTIVE_PROBE_INTERVAL_TICKS : DRY_PROBE_INTERVAL_TICKS;
        boolean probeDue = this.fluidcompat$lastSweepProbeTick == Long.MIN_VALUE
                || now < this.fluidcompat$lastSweepProbeTick
                || now - this.fluidcompat$lastSweepProbeTick >= interval;

        boolean allowed = AdAstraPumpBridge.canPumpWater(
                pump, state, expected, probeDue, this.fluidcompat$lastSweepFound);
        if (probeDue && !AdAstraPumpBridge.isCoolingDown(pump) && !AdAstraPumpBridge.isLiquidBelow(pump)) {
            this.fluidcompat$lastSweepProbeTick = now;
            this.fluidcompat$lastSweepFound = allowed;
        }
        return allowed;
    }
}
