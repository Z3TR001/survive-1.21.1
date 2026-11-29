package hema.survive;

import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;

public final class ModDamage {
    private ModDamage() {
    }

    public static final RegistryKey<DamageType> BLEED =
            RegistryKey.of(RegistryKeys.DAMAGE_TYPE, Survive.id("bleed"));

    public static DamageSource bleed(ServerWorld world) {
        return new DamageSource(world.getRegistryManager().get(RegistryKeys.DAMAGE_TYPE).entryOf(BLEED));
    }
}
