package me.thanhtnt2.fluidcompat.compat.mekanism;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import org.junit.jupiter.api.Test;

class MekanismPumpAccessTest {

    public enum FakeUpgrade {
        SPEED,
        FILTER
    }

    public static final class FakeUpgradeComp {
        boolean filterInstalled;

        public boolean isUpgradeInstalled(FakeUpgrade upgrade) {
            return upgrade == FakeUpgrade.FILTER && filterInstalled;
        }
    }

    public static final class FakeTank {
        int needed = 10_000;
        boolean empty = true;

        public boolean isEmpty() {
            return empty;
        }

        public FluidStack getFluid() {
            return null;
        }

        public int getNeeded() {
            return needed;
        }

        public boolean isFluidEqual(FluidStack stack) {
            return empty;
        }
    }

    static class FakeMekBase {
        protected final FakeUpgradeComp upgradeComponent = new FakeUpgradeComp();
    }

    static final class FakeElectricPump extends FakeMekBase {
        public final FakeTank fluidTank = new FakeTank();
        private FluidStack activeType;
        BlockPos lastPos;
        boolean lastAdd;
        int suckCalls;

        private FluidStack getOutput(Fluid fluid, boolean filter) {
            return null;
        }

        private void suck(FluidStack stack, BlockPos pos, boolean add) {
            this.lastPos = pos;
            this.lastAdd = add;
            this.suckCalls++;
        }
    }

    @Test
    void bindsAllElectricPumpFieldsAndPrivateMethodsViaHandles() throws Throwable {
        MekanismPumpAccess access = new MekanismPumpAccess(FakeElectricPump.class, FakeUpgrade.class);
        FakeElectricPump pump = new FakeElectricPump();

        assertFalse(access.hasFilterUpgrade(pump));
        pump.upgradeComponent.filterInstalled = true;
        assertTrue(access.hasFilterUpgrade(pump));

        assertTrue(access.tankIsEmpty(pump));
        assertEquals(10_000, access.tankNeeded(pump));
        assertTrue(access.tankAcceptsFluid(pump, null));
        assertNull(access.getOutput(pump, null, true));

        BlockPos target = new BlockPos(3, 64, -5);
        access.suckOutput(pump, null, target, true);
        assertEquals(1, pump.suckCalls);
        assertEquals(target, pump.lastPos);
        assertTrue(pump.lastAdd);
    }
}
