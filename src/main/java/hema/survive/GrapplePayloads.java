package hema.survive;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

public final class GrapplePayloads {
    private GrapplePayloads() {}

    public record Key() implements CustomPayload {
        public static final Id<Key> ID = new Id<>(Survive.id("grapple_key"));
        public static final PacketCodec<RegistryByteBuf, Key> CODEC = PacketCodec.unit(new Key());

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public record Sync(int entityId, boolean active, double x, double y, double z) implements CustomPayload {
        public static final Id<Sync> ID = new Id<>(Survive.id("grappling_sync"));
        public static final PacketCodec<RegistryByteBuf, Sync> CODEC = PacketCodec.tuple(
                PacketCodecs.VAR_INT, Sync::entityId,
                PacketCodecs.BOOL, Sync::active,
                PacketCodecs.DOUBLE, Sync::x,
                PacketCodecs.DOUBLE, Sync::y,
                PacketCodecs.DOUBLE, Sync::z,
                Sync::new);

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(Key.ID, Key.CODEC);
        PayloadTypeRegistry.playS2C().register(Sync.ID, Sync.CODEC);
    }

}