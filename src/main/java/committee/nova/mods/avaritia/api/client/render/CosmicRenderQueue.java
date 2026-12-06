package committee.nova.mods.avaritia.api.client.render;

import java.util.ArrayList;
import java.util.List;

public class CosmicRenderQueue {

    private static final List<CosmicRenderCall> QUEUE = new ArrayList<>();

    public static void enqueue(CosmicRenderCall call) {
        QUEUE.add(call);
    }

    public static void renderAll() {
        QUEUE.clear();
    }
}