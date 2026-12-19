package me.thanhtnt2.fluidcompat.integration.jade;

import me.thanhtnt2.fluidcompat.api.FluidCompatApi;
import me.thanhtnt2.fluidcompat.api.compat.PumpProbeRegistry;
import me.thanhtnt2.fluidcompat.core.FluidCompatAttachments;
import me.thanhtnt2.fluidcompat.core.PumpStatistics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IServerDataProvider;

enum PumpServerDataProvider implements IServerDataProvider<BlockAccessor> {
    INSTANCE;

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        BlockEntity pump = accessor.getBlockEntity();
        if (pump == null || !FluidCompatApi.isReady()) {
            return;
        }
        PumpProbeRegistry.PumpProbe probe = PumpProbeRegistry.find(pump);
        boolean hasStats = pump.hasData(FluidCompatAttachments.PUMP_STATISTICS.get());
        if (probe == null && !hasStats) {
            return;
        }
        Fluid fluid = probe != null ? probe.displayFluid(pump) : Fluids.WATER;
        data.putBoolean(PumpJadeKeys.FINITE, FluidCompatApi.service().isFinite(fluid));
        if (!hasStats) {
            return;
        }
        PumpStatistics statistics = pump.getData(FluidCompatAttachments.PUMP_STATISTICS.get());
        data.putLong(PumpJadeKeys.TOTAL_DRAINED_LEVELS, statistics.totalDrainedLevels());
        data.putLong(PumpJadeKeys.STARVED_INTAKES, statistics.starvedIntakes());
    }

    @Override
    public boolean shouldRequestData(BlockAccessor accessor) {
        BlockEntity be = accessor.getBlockEntity();
        return be != null && (PumpProbeRegistry.isPump(be) || be.hasData(FluidCompatAttachments.PUMP_STATISTICS.get()));
    }

    @Override
    public ResourceLocation getUid() {
        return PumpJadeKeys.PROVIDER_ID;
    }
}
