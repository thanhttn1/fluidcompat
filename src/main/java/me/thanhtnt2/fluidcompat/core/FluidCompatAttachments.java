package me.thanhtnt2.fluidcompat.core;

import me.thanhtnt2.fluidcompat.api.FluidCompatApi;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class FluidCompatAttachments {

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, FluidCompatApi.MOD_ID);

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<PumpStatistics>> PUMP_STATISTICS =
            ATTACHMENT_TYPES.register("pump_statistics", () -> AttachmentType
                    .builder(() -> PumpStatistics.EMPTY)
                    .serialize(PumpStatistics.CODEC)
                    .build());

    private FluidCompatAttachments() {
    }

    public static PumpStatistics recordIntake(BlockEntity pump, int drainedLevels, boolean fullyServed, long gameTime) {
        AttachmentType<PumpStatistics> type = PUMP_STATISTICS.get();
        PumpStatistics previous = pump.getData(type);
        PumpStatistics updated = previous.withIntake(drainedLevels, fullyServed, gameTime);
        pump.setData(type, updated);
        if (previous.shouldMarkChanged(drainedLevels, gameTime)) {
            pump.setChanged();
        }
        return updated;
    }
}
