package net.multyfora.sta.radiation;

import java.util.EnumMap;
import java.util.List;
import java.util.function.Supplier;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.StaSounds;

import net.minecraft.Util;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class RadiationRegistry {

    public static final ResourceKey<DamageType> RADIATION_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "radiation"));

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, SplittheAtom.MODID);

    public static final Supplier<AttachmentType<PlayerRadiation>> PLAYER = ATTACHMENTS.register("radiation",
            () -> AttachmentType.builder(() -> new PlayerRadiation())
                    .serialize(PlayerRadiation.CODEC, data -> !data.pristine())
                    .build());

    public static final Supplier<AttachmentType<MobRadiation>> MOB = ATTACHMENTS.register("mob_radiation",
            () -> AttachmentType.builder(() -> new MobRadiation())
                    .serialize(MobRadiation.CODEC, data -> !data.pristine())
                    .build());

    public static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS =
            DeferredRegister.create(Registries.ARMOR_MATERIAL, SplittheAtom.MODID);

    public static final Holder<ArmorMaterial> HAZMAT = ARMOR_MATERIALS.register("hazmat", () -> new ArmorMaterial(
            Util.make(new EnumMap<>(ArmorItem.Type.class), map -> {
                map.put(ArmorItem.Type.BOOTS, 1);
                map.put(ArmorItem.Type.LEGGINGS, 2);
                map.put(ArmorItem.Type.CHESTPLATE, 2);
                map.put(ArmorItem.Type.HELMET, 1);
                map.put(ArmorItem.Type.BODY, 2);
            }), 6, StaSounds.HAZMAT_EQUIP, () -> Ingredient.of(Items.DRIED_KELP),
            List.of(new ArmorMaterial.Layer(ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "hazmat"))),
            0.0F, 0.0F));

    public static final DeferredItem<ArmorItem> HAZMAT_HOOD = hazmat("hazmat_hood", ArmorItem.Type.HELMET);
    public static final DeferredItem<ArmorItem> HAZMAT_SUIT = hazmat("hazmat_suit", ArmorItem.Type.CHESTPLATE);
    public static final DeferredItem<ArmorItem> HAZMAT_TROUSERS = hazmat("hazmat_trousers", ArmorItem.Type.LEGGINGS);
    public static final DeferredItem<ArmorItem> HAZMAT_BOOTS = hazmat("hazmat_boots", ArmorItem.Type.BOOTS);

    public static final DeferredItem<GeigerCounterItem> GEIGER_COUNTER = SplittheAtom.ITEMS.registerItem(
            "geiger_counter", GeigerCounterItem::new, new Item.Properties().stacksTo(1));

    public static final DeferredItem<DosimeterItem> DOSIMETER = SplittheAtom.ITEMS.registerItem(
            "dosimeter", DosimeterItem::new, new Item.Properties().stacksTo(1));

    public static final DeferredItem<DiagnosticKitItem> DIAGNOSTIC_KIT = SplittheAtom.ITEMS.registerItem(
            "diagnostic_kit", DiagnosticKitItem::new, new Item.Properties().stacksTo(16));

    public static final DeferredItem<DeconSoapItem> DECON_SOAP = SplittheAtom.ITEMS.registerItem(
            "decontamination_soap", DeconSoapItem::new, new Item.Properties().stacksTo(1).durability(12));

    public static final DeferredItem<TreatmentItem> POTASSIUM_IODIDE = SplittheAtom.ITEMS.registerItem(
            "potassium_iodide", properties -> new TreatmentItem(TreatmentItem.Kind.IODINE, properties),
            new Item.Properties().stacksTo(16));

    public static final DeferredItem<TreatmentItem> PRUSSIAN_BLUE = SplittheAtom.ITEMS.registerItem(
            "prussian_blue", properties -> new TreatmentItem(TreatmentItem.Kind.CHELATOR, properties),
            new Item.Properties().stacksTo(16));

    public static final DeferredItem<TreatmentItem> ANTIEMETIC = SplittheAtom.ITEMS.registerItem(
            "antiemetic", properties -> new TreatmentItem(TreatmentItem.Kind.ANTIEMETIC, properties),
            new Item.Properties().stacksTo(16));

    public static final DeferredItem<TreatmentItem> MARROW_STIMULANT = SplittheAtom.ITEMS.registerItem(
            "marrow_stimulant", properties -> new TreatmentItem(TreatmentItem.Kind.STIMULANT, properties),
            new Item.Properties().stacksTo(16));

    public static final DeferredItem<TreatmentItem> ANTIBIOTICS = SplittheAtom.ITEMS.registerItem(
            "antibiotics", properties -> new TreatmentItem(TreatmentItem.Kind.ANTIBIOTIC, properties),
            new Item.Properties().stacksTo(16));

    private RadiationRegistry() {
    }

    private static DeferredItem<ArmorItem> hazmat(String name, ArmorItem.Type type) {
        return SplittheAtom.ITEMS.registerItem(name, properties -> new ArmorItem(HAZMAT, type, properties),
                new Item.Properties().durability(type.getDurability(10)));
    }

    public static void register(IEventBus modEventBus) {
        ARMOR_MATERIALS.register(modEventBus);
        Irradiation.COMPONENTS.register(modEventBus);
        ATTACHMENTS.register(modEventBus);
        Contamination.COMPONENTS.register(modEventBus);
        DeviceComponents.COMPONENTS.register(modEventBus);
    }

    public static void addToTab(CreativeModeTab.Output output) {
        output.accept(GEIGER_COUNTER.get());
        output.accept(DOSIMETER.get());
        output.accept(HAZMAT_HOOD.get());
        output.accept(HAZMAT_SUIT.get());
        output.accept(HAZMAT_TROUSERS.get());
        output.accept(HAZMAT_BOOTS.get());
        output.accept(DIAGNOSTIC_KIT.get());
        output.accept(DECON_SOAP.get());
        output.accept(POTASSIUM_IODIDE.get());
        output.accept(PRUSSIAN_BLUE.get());
        output.accept(ANTIEMETIC.get());
        output.accept(MARROW_STIMULANT.get());
        output.accept(ANTIBIOTICS.get());
    }

    public static PlayerRadiation data(Player player) {
        return player.getData(PLAYER.get());
    }

    public static MobRadiation mobData(Mob mob) {
        return mob.getData(MOB.get());
    }

    public static DamageSource damage(Level level) {
        Holder<DamageType> type = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(RADIATION_DAMAGE);
        return new DamageSource(type);
    }
}
