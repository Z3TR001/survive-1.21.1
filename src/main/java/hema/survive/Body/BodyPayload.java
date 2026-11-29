package hema.survive.Body;

import hema.survive.BodyData;
import hema.survive.Survive;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

public record BodyPayload(int entityId, int hpA, int hpB, int bleed, int prosthetic, int bloodTenths)
        implements CustomPayload {

    public static final Id<BodyPayload> ID = new Id<>(Survive.id("body"));
    public static final PacketCodec<RegistryByteBuf, BodyPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, BodyPayload::entityId,
            PacketCodecs.VAR_INT, BodyPayload::hpA,
            PacketCodecs.VAR_INT, BodyPayload::hpB,
            PacketCodecs.VAR_INT, BodyPayload::bleed,
            PacketCodecs.VAR_INT, BodyPayload::prosthetic,
            PacketCodecs.VAR_INT, BodyPayload::bloodTenths,
            BodyPayload::new);

    public static BodyPayload of(int entityId, BodyData d) {
        return new BodyPayload(entityId, d.packHp(0), d.packHp(3), d.bleedMask, d.prostheticMask,
                Math.round(d.blood * 10f));
    }

    public BodyData toData() {
        return BodyData.unpack(hpA, hpB, bleed, prosthetic, bloodTenths);
    }

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(ID, CODEC);
    }
}