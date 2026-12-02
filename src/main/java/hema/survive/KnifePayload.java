package hema.survive;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

public final class KnifePayload {
    private KnifePayload() {

    }


    public record Cut(int part, int hand) implements CustomPayload {
        public static final Id<Cut> ID = new Id<>(Survive.id("knife_cut"));
        public static final PacketCodec<RegistryByteBuf, Cut> CODEC = PacketCodec.tuple(
                PacketCodecs.VAR_INT, Cut::part,
                PacketCodecs.VAR_INT, Cut::hand,
                Cut::new);

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(Cut.ID, Cut.CODEC);
    }
}
