package hema.survive;

import hema.survive.Body.BodyState;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.UseAction;

public class SurviveItems {
    private SurviveItems() {}

    public static final Item BOILED_WATER = register("boiled_water", new BoiledWaterItem(new Item.Settings().maxCount(16)));

    public static final Item ANTIPARASITIC = register("antiparasitic", new MedicalItem(new Item.Settings()
            .maxCount(8), 32, UseAction.DRINK,

            p -> p.hasStatusEffect(ModEffects.PARASITES),
            p -> p.removeStatusEffect(ModEffects.PARASITES)));

    public static final Item BANDAGE = register("bandage", new BodyItem(new Item.Settings().maxCount(16), BodyTreat.Kind.BANDAGE, 32));

    public static final Item SPLINT = register("splint", new BodyItem(new Item.Settings().maxCount(8), BodyTreat.Kind.SPLINT, 48));

    public static final Item PROSTHETIC_ARM = register("prosthetic_arm", new BodyItem(new Item.Settings().maxCount(1), BodyTreat.Kind.PROSTHETIC_ARM, 100));

    public static final Item PROSTHETIC_LEG = register("prosthetic_leg", new BodyItem(new Item.Settings().maxCount(1), BodyTreat.Kind.PROSTHETIC_LEG, 100));

    public static final Item BLOOD_PACKET = register("blood_packet", new MedicalItem(new Item.Settings()
            .maxCount(8), 32, UseAction.DRINK, SoundEvents.ITEM_HONEY_BOTTLE_DRINK,
            p -> BodyState.view(p).blood < BodyData.BLOOD_MAX - 0.5f,
            p -> {
                BodyData d = BodyData.of(p);
                d.blood = Math.min(BodyData.BLOOD_MAX, d.blood + Tuning.BLOOD_PACKET);
                d.dirty = true;
            }));

    public static final Item AMPUTATING_KNIFE = register("amputating_knife", new AmputatingKnife(new Item.Settings().maxCount(1)));

    public static final Item GRAPPLING_HOOK = register("grappling_hook", new BodyItem(new Item.Settings().maxCount(1), BodyTreat.Kind.GRAPPLING_HOOK, 100));


    public static final RegistryKey<ItemGroup> TAB_KEY = RegistryKey.of(RegistryKeys.ITEM_GROUP, Survive.id("survive"));

    private static Item register(String name, Item item){
        return Registry.register(Registries.ITEM, Survive.id(name), item);
    }

    public static void init() {
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.FOOD_AND_DRINK).register(e -> {
            e.add(BOILED_WATER);
            e.add(ANTIPARASITIC);
        });
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(e -> {
            e.add(BANDAGE);
            e.add(SPLINT);
            e.add(PROSTHETIC_ARM);
            e.add(PROSTHETIC_LEG);
            e.add(AMPUTATING_KNIFE);
            e.add(GRAPPLING_HOOK);
        });
        Registry.register(Registries.ITEM_GROUP, TAB_KEY, FabricItemGroup.builder()
                .icon(() -> new ItemStack(BANDAGE))
                .displayName(Text.translatable("itemGroup.survive"))
                .entries((ctx, e) -> {
                    e.add(BOILED_WATER);
                    e.add(ANTIPARASITIC);
                    e.add(BLOOD_PACKET);
                    e.add(BANDAGE);
                    e.add(SPLINT);
                    e.add(PROSTHETIC_ARM);
                    e.add(PROSTHETIC_LEG);
                    e.add(AMPUTATING_KNIFE);
                    e.add(GRAPPLING_HOOK);
                })
                .build());
    }

}
