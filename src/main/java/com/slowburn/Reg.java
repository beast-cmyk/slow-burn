package com.slowburn;

import com.slowburn.person.Person;
import com.slowburn.world.LetterItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Everything the mod adds to the game. */
public final class Reg {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, SlowBurn.ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, SlowBurn.ID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, SlowBurn.ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, SlowBurn.ID);

    public static final RegistryObject<SoundEvent> HEART = sound("heart"), CHIME = sound("chime"), SWELL = sound("swell"), WALTZ = sound("waltz"), NIGHT = sound("night"), TENDER = sound("tender"), WEDDING = sound("wedding"), PAGE = sound("page"), BREATH_IN = sound("breath_in"), BREATH_OUT = sound("breath_out"), NEAR_LEFT = sound("near_l"), NEAR_RIGHT = sound("near_r"), NEAR_IN = sound("near_in"),
            KISS = sound("kiss"), TOUCH = sound("touch"), CROSS = sound("cross"), HAIR = sound("hair"), FINGERS = sound("fingers"), CLOSER = sound("closer"), ROUND = sound("round"), RUB = sound("rub"),
            // and the same from a man
            HIS_IN = sound("breath_in_m"), HIS_OUT = sound("breath_out_m"), HIS_LEFT = sound("near_l_m"), HIS_RIGHT = sound("near_r_m"), HIS_NEAR_IN = sound("near_in_m"), HIS_CROSS = sound("cross_m"),
            // a hand that goes over hair, or over a cheek, for as long as it does
            COMB = sound("comb"), SKIN = sound("skin");

    public static final RegistryObject<EntityType<Person>> PERSON = ENTITIES.register("person", () -> EntityType.Builder.<Person>of(Person::new, MobCategory.MISC).sized(0.6f, 1.8f).clientTrackingRange(10).updateInterval(2).build("person"));

    /** Neither of these is kept with the world: there are always more. */
    public static final RegistryObject<EntityType<com.slowburn.world.Passer>> PASSER = ENTITIES.register("passer", () -> EntityType.Builder.<com.slowburn.world.Passer>of(com.slowburn.world.Passer::new, MobCategory.MISC).sized(0.6f, 1.8f).clientTrackingRange(5).updateInterval(2).noSave().build("passer"));
    public static final RegistryObject<EntityType<com.slowburn.world.Car>> CAR = ENTITIES.register("car", () -> EntityType.Builder.<com.slowburn.world.Car>of(com.slowburn.world.Car::new, MobCategory.MISC).sized(2.0f, 1.6f).clientTrackingRange(9).updateInterval(2).noSave().build("car"));

    public static final RegistryObject<Item> LETTER = ITEMS.register("letter", () -> new LetterItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> RING = ITEMS.register("ring", () -> new Item(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final RegistryObject<Item> BOUQUET = ITEMS.register("bouquet", () -> new Item(new Item.Properties().stacksTo(16)));
    public static final RegistryObject<Item> CHOCOLATES = ITEMS.register("chocolates", () -> new Item(new Item.Properties().stacksTo(16)));

    private static final RegistryObject<CreativeModeTab> TAB = TABS.register("slowburn", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.slowburn")).icon(() -> new ItemStack(BOUQUET.get())).displayItems((p, out) -> {
        out.accept(LETTER.get());
        out.accept(BOUQUET.get());
        out.accept(CHOCOLATES.get());
        out.accept(RING.get());
    }).build());

    private static RegistryObject<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(SlowBurn.ID, name)));
    }

    static void init(IEventBus bus) {
        ENTITIES.register(bus);
        ITEMS.register(bus);
        SOUNDS.register(bus);
        TABS.register(bus);
        bus.addListener(Reg::attributes);
    }

    private static void attributes(EntityAttributeCreationEvent e) {
        e.put(PERSON.get(), Person.attributes().build());
        e.put(PASSER.get(), com.slowburn.world.Passer.attributes().build());
    }

    private Reg() {
    }
}
