package me.thanhtnt2.fluidcompat.client.pneumaticcraft;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.lang.reflect.Field;

import me.thanhtnt2.fluidcompat.compat.common.CompatGate;
import me.thanhtnt2.fluidcompat.compat.pneumaticcraft.PneumaticHopperTargeting;
import me.thanhtnt2.fluidcompat.compat.pneumaticcraft.network.HopperPullRequest;
import me.thanhtnt2.fluidcompat.compat.pneumaticcraft.network.PneumaticClientState;
import me.thanhtnt2.fluidcompat.config.FluidCompatModulesConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

public final class PneumaticHopperScreenHook {

    private static final String LIQUID_HOPPER_SCREEN = "me.desht.pneumaticcraft.client.gui.LiquidHopperScreen";
    private static final int BUTTON_X = 88;
    private static final int BUTTON_Y = 20;

    // AbstractPneumaticCraftMenu.blockEntity is public final T blockEntity
    private static final ClassValue<VarHandle> MENU_BE_FIELD = new ClassValue<>() {
        @Override
        protected @Nullable VarHandle computeValue(Class<?> type) {
            for (Class<?> cur = type; cur != null; cur = cur.getSuperclass()) {
                try {
                    Field field = cur.getDeclaredField("blockEntity");
                    return MethodHandles.privateLookupIn(cur, MethodHandles.lookup()).unreflectVarHandle(field);
                } catch (NoSuchFieldException ignored) {
                } catch (ReflectiveOperationException | LinkageError ignored) {
                    return null;
                }
            }
            return null;
        }
    };

    private PneumaticHopperScreenHook() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(PneumaticHopperScreenHook::onScreenInit);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> PneumaticClientState.clear());
    }

    private static void onScreenInit(ScreenEvent.Init.Post event) {
        Screen screen = event.getScreen();
        if (!LIQUID_HOPPER_SCREEN.equals(screen.getClass().getName())
                || !(screen instanceof AbstractContainerScreen<?> container)
                || !CompatGate.masterEnabled()
                || !FluidCompatModulesConfig.PNC_LEFTOVER_WATER.get()
                || !FluidCompatModulesConfig.PNC_GUI_BUTTON.get()) {
            return;
        }
        BlockPos hopperPos = resolveHopperPos(container.getMenu());
        if (hopperPos == null) {
            return;
        }
        event.addListener(new HopperPullButton(container.getGuiLeft() + BUTTON_X, container.getGuiTop() + BUTTON_Y, hopperPos));
        PacketDistributor.sendToServer(new HopperPullRequest(hopperPos, false));
    }

    private static @Nullable BlockPos resolveHopperPos(AbstractContainerMenu menu) {
        VarHandle beHandle = MENU_BE_FIELD.get(menu.getClass());
        if (beHandle != null) {
            Object raw = beHandle.get(menu);
            if (raw instanceof BlockEntity be && PneumaticHopperTargeting.isLiquidHopper(be)) {
                return be.getBlockPos();
            }
        }
        return lookedAtHopper();
    }

    private static @Nullable BlockPos lookedAtHopper() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || !(minecraft.hitResult instanceof BlockHitResult hit)) {
            return null;
        }
        BlockEntity blockEntity = minecraft.level.getBlockEntity(hit.getBlockPos());
        return PneumaticHopperTargeting.isLiquidHopper(blockEntity) ? hit.getBlockPos() : null;
    }
}
