package net.multyfora.sta.ponder;

import java.util.function.Supplier;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.radiation.RadiationRegistry;

import net.createmod.catnip.registry.RegisteredObjectsHelper;
import net.createmod.ponder.api.registration.MultiTagBuilder;
import net.createmod.ponder.api.registration.PonderTagRegistrationHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ItemLike;

public final class StaPonderTags {

    public static final ResourceLocation NUCLEAR_FUEL = loc("nuclear_fuel");
    public static final ResourceLocation REACTOR = loc("fission_reactor");
    public static final ResourceLocation STEAM_CYCLE = loc("steam_cycle");
    public static final ResourceLocation ELECTRICITY = loc("electricity");
    public static final ResourceLocation WEAPONS = loc("nuclear_weapons");
    public static final ResourceLocation RADIATION = loc("radiation_safety");

    private StaPonderTags() {
    }

    private static ResourceLocation loc(String path) {
        return ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, path);
    }

    public static void register(PonderTagRegistrationHelper<ResourceLocation> helper) {
        PonderTagRegistrationHelper<ItemLike> items = helper.withKeyFunction(RegisteredObjectsHelper::getKeyOrThrow);

        helper.registerTag(NUCLEAR_FUEL)
                .addToIndex()
                .item(SplittheAtom.BASIC_CENTRIFUGE.get(), true, false)
                .title("Nuclear Fuel")
                .description("Turning uranium ore into enriched fuel rods, one Create process at a time")
                .register();

        helper.registerTag(REACTOR)
                .addToIndex()
                .item(SplittheAtom.FUEL_ROD.get(), true, false)
                .title("Fission Reactor")
                .description("The pressurised water reactor: its vessel, its core and the primary loop that carries its heat away")
                .register();

        helper.registerTag(STEAM_CYCLE)
                .addToIndex()
                .item(SplittheAtom.TURBINE_HP_STAGE.get(), true, false)
                .title("Steam Cycle")
                .description("Raising steam, spinning turbines with it and turning it back into water")
                .register();

        helper.registerTag(ELECTRICITY)
                .addToIndex()
                .item(SplittheAtom.ELECTRIC_GENERATOR.get(), true, false)
                .title("Electricity")
                .description("Turning Rotational Force into FE, carrying it, storing it and turning it back")
                .register();

        helper.registerTag(WEAPONS)
                .addToIndex()
                .item(SplittheAtom.NUCLEAR_BOMB_SMALL.get(), true, false)
                .title("Nuclear Weapons")
                .description("Devices that release a great deal of energy all at once. Handle with care")
                .register();

        helper.registerTag(RADIATION)
                .addToIndex()
                .item(RadiationRegistry.GEIGER_COUNTER.get(), true, false)
                .title("Radiation Safety")
                .description("Measuring radiation, shielding it, storing spent fuel and waste, and treating its effects")
                .register();

        add(items.addToTag(NUCLEAR_FUEL),
                SplittheAtom.YELLOWCAKE,
                SplittheAtom.FLUORIDE,
                SplittheAtom.BASIC_CENTRIFUGE,
                SplittheAtom.URANIUM_HEXAFLUORIDE,
                SplittheAtom.FUEL_ROD);

        add(items.addToTag(REACTOR),
                SplittheAtom.STEEL_VAT,
                SplittheAtom.REACTOR_GLASS_CASING,
                SplittheAtom.FUEL_ROD,
                SplittheAtom.CONTROL_ROD,
                SplittheAtom.CONTROL_ROD_GUIDE,
                SplittheAtom.REACTOR_HEAT_PIPE,
                SplittheAtom.REINFORCED_TANK,
                SplittheAtom.PRESSURISER,
                SplittheAtom.INDUSTRIAL_PUMP);

        add(items.addToTag(STEAM_CYCLE),
                SplittheAtom.REINFORCED_TANK,
                SplittheAtom.REINFORCED_FLUID_PIPE,
                SplittheAtom.ENCASED_REINFORCED_FLUID_PIPE,
                SplittheAtom.TURBINE_HP_STAGE,
                SplittheAtom.TURBINE_HP_VANES,
                SplittheAtom.TURBINE_LP_STAGE,
                SplittheAtom.TURBINE_LP_VANES,
                SplittheAtom.STEEL_CASING,
                SplittheAtom.CONDENSER,
                SplittheAtom.COOLING_TOWER_SPRAY,
                SplittheAtom.COOLING_TOWER_BASIN,
                SplittheAtom.INDUSTRIAL_PUMP);

        add(items.addToTag(ELECTRICITY),
                SplittheAtom.ELECTRIC_GENERATOR,
                SplittheAtom.CABLE,
                SplittheAtom.INSULATED_CABLE,
                SplittheAtom.CABLE_CONNECTOR,
                SplittheAtom.CABLE_SPLITTER,
                SplittheAtom.CABLE_MERGER,
                SplittheAtom.ACCUMULATOR,
                SplittheAtom.HORIZONTAL_ACCUMULATOR);
        SplittheAtom.ENCASED_CABLES.forEach(block -> items.addToTag(ELECTRICITY).add(block.get()));
        if (SplittheAtom.STEEL_CABLE != null) {
            add(items.addToTag(ELECTRICITY), SplittheAtom.STEEL_CABLE, SplittheAtom.INSULATED_STEEL_CABLE);
        }

        add(items.addToTag(WEAPONS),
                SplittheAtom.NUCLEAR_BOMB_SMALL,
                SplittheAtom.NUCLEAR_BOMB_MEDIUM,
                SplittheAtom.NUCLEAR_BOMB_LARGE,
                SplittheAtom.NUCLEAR_BOMB_STAND_SMALL,
                SplittheAtom.NUCLEAR_BOMB_STAND_MEDIUM,
                SplittheAtom.NUCLEAR_BOMB_STAND_LARGE);

        add(items.addToTag(RADIATION),
                RadiationRegistry.GEIGER_COUNTER,
                RadiationRegistry.DOSIMETER,
                SplittheAtom.FUEL_ROD_ITEM,
                SplittheAtom.NUCLEAR_WASTE,
                SplittheAtom.NUCLEAR_WASTE_DRUM_ITEM,
                RadiationRegistry.HAZMAT_HOOD,
                RadiationRegistry.HAZMAT_SUIT,
                RadiationRegistry.HAZMAT_TROUSERS,
                RadiationRegistry.HAZMAT_BOOTS,
                RadiationRegistry.DECON_SOAP,
                RadiationRegistry.DIAGNOSTIC_KIT,
                RadiationRegistry.POTASSIUM_IODIDE,
                RadiationRegistry.PRUSSIAN_BLUE,
                RadiationRegistry.ANTIEMETIC,
                RadiationRegistry.MARROW_STIMULANT,
                RadiationRegistry.ANTIBIOTICS);
    }

    @SafeVarargs
    private static void add(MultiTagBuilder.Tag<ItemLike> tag, Supplier<? extends ItemLike>... entries) {
        for (Supplier<? extends ItemLike> entry : entries) {
            tag.add(entry.get());
        }
    }
}
