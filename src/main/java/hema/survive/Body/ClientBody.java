package hema.survive.Body;

import hema.survive.BodyData;

import java.util.HashMap;
import java.util.Map;

public final class ClientBody {
    private ClientBody() {
    }

    private static final Map<Integer, BodyData> MAP = new HashMap<>();
    private static final BodyData FULL = new BodyData();

    public static BodyData get(int entityId) {
        BodyData d = MAP.get(entityId);
        return d != null ? d : FULL;
    }

    public static BodyData peek(int entityId) {
        return MAP.get(entityId);
    }

    public static void put(int entityId, BodyData data) {
        MAP.put(entityId, data);
    }

    public static void clear() {
        MAP.clear();
    }
}
