package me.thanhtnt2.fluidcompat.api.event;

import me.thanhtnt2.fluidcompat.api.FluidIntakeRequest;
import me.thanhtnt2.fluidcompat.api.FluidIntakeResult;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

// posted on NeoForge.EVENT_BUS (server side) around managed fluid intakes
public abstract class FluidIntakeEvent extends Event {

    private final FluidIntakeRequest request;

    protected FluidIntakeEvent(FluidIntakeRequest request) {
        this.request = request;
    }

    public FluidIntakeRequest getRequest() {
        return request;
    }

    // cancel to bypass Fluid Compat; setRequestedLevels(0) asks for 0 world drain
    public static class Pre extends FluidIntakeEvent implements ICancellableEvent {

        private int requestedLevels;

        public Pre(FluidIntakeRequest request) {
            super(request);
            this.requestedLevels = request.requestedLevels();
        }

        public int getRequestedLevels() {
            return requestedLevels;
        }

        public void setRequestedLevels(int requestedLevels) {
            this.requestedLevels = Math.max(0, requestedLevels);
        }
    }

    public static class Post extends FluidIntakeEvent {

        private final FluidIntakeResult result;

        public Post(FluidIntakeRequest request, FluidIntakeResult result) {
            super(request);
            this.result = result;
        }

        public FluidIntakeResult getResult() {
            return result;
        }
    }
}
