package net.multyfora.sta.ponder;

import java.util.ArrayList;
import java.util.List;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.instrument.Instruments;
import net.multyfora.sta.radiation.RadiationRegistry;

import net.createmod.catnip.registry.RegisteredObjectsHelper;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.registration.SharedTextRegistrationHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ItemLike;

public final class StaPonderScenes {

    private StaPonderScenes() {
    }

    public static void register(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        PonderSceneRegistrationHelper<ItemLike> scenes = helper.withKeyFunction(RegisteredObjectsHelper::getKeyOrThrow);

        scenes.forComponents(SplittheAtom.BASIC_CENTRIFUGE.get(), SplittheAtom.YELLOWCAKE.get(),
                        SplittheAtom.FLUORIDE.get(), SplittheAtom.URANIUM_HEXAFLUORIDE.get())
                .addStoryBoard("centrifuge/basics", PonderShift.of("centrifuge/basics", CentrifugeScenes::basics), StaPonderTags.NUCLEAR_FUEL);
        scenes.forComponents(SplittheAtom.BASIC_CENTRIFUGE.get(), SplittheAtom.URANIUM_HEXAFLUORIDE.get(),
                        SplittheAtom.FUEL_PELLET.get(), SplittheAtom.URANIUM_OXIDE_POWDER.get())
                .addStoryBoard("centrifuge/enrichment", PonderShift.of("centrifuge/enrichment", CentrifugeScenes::enrichment), StaPonderTags.NUCLEAR_FUEL);

        scenes.forComponents(SplittheAtom.STEEL_VAT.get(), SplittheAtom.REINFORCED_TANK.get(),
                        SplittheAtom.ELECTRIC_GENERATOR.get())
                .addStoryBoard("plant/overview", PonderShift.of("plant/overview", OverviewScenes::plant), StaPonderTags.REACTOR,
                        StaPonderTags.STEAM_CYCLE);
        scenes.forComponents(SplittheAtom.STEEL_VAT.get(), SplittheAtom.REACTOR_GLASS_CASING.get())
                .addStoryBoard("steel_vat/structure", PonderShift.of("steel_vat/structure", ReactorScenes::structure), StaPonderTags.REACTOR);
        scenes.forComponents(SplittheAtom.STEEL_VAT.get(), SplittheAtom.FUEL_ROD.get())
                .addStoryBoard("fuel_rod/core", PonderShift.of("fuel_rod/core", ReactorScenes::core), StaPonderTags.REACTOR);
        scenes.forComponents(SplittheAtom.CONTROL_ROD.get(), SplittheAtom.CONTROL_ROD_GUIDE.get(),
                        SplittheAtom.STEEL_VAT.get())
                .addStoryBoard("control_rod/usage", PonderShift.of("control_rod/usage", ReactorScenes::controlRods), StaPonderTags.REACTOR);
        scenes.forComponents(SplittheAtom.REACTOR_HEAT_PIPE.get(), SplittheAtom.STEEL_VAT.get(),
                        SplittheAtom.REINFORCED_TANK.get())
                .addStoryBoard("reactor/loop", PonderShift.of("reactor/loop", ReactorScenes::loopBuild), StaPonderTags.REACTOR)
                .addStoryBoard("reactor/loop", PonderShift.of("reactor/loop", ReactorScenes::loopRun), StaPonderTags.REACTOR);
        scenes.forComponents(SplittheAtom.PRESSURISER.get(), SplittheAtom.REACTOR_HEAT_PIPE.get(),
                        SplittheAtom.STEEL_VAT.get())
                .addStoryBoard("reactor/loop", PonderShift.of("reactor/loop", ReactorScenes::pressuriser), StaPonderTags.REACTOR);

        scenes.forComponents(SplittheAtom.REINFORCED_TANK.get())
                .addStoryBoard("reinforced_tank/boiler", PonderShift.of("reinforced_tank/boiler", SteamScenes::boiler), StaPonderTags.STEAM_CYCLE);
        scenes.forComponents(SplittheAtom.REINFORCED_FLUID_PIPE.get(),
                        SplittheAtom.ENCASED_REINFORCED_FLUID_PIPE.get(), SplittheAtom.REINFORCED_TANK.get())
                .addStoryBoard("reinforced_fluid_pipe/pressure", PonderShift.of("reinforced_fluid_pipe/pressure", SteamScenes::pipes), StaPonderTags.STEAM_CYCLE);
        scenes.forComponents(SplittheAtom.TURBINE_HP_STAGE.get(), SplittheAtom.TURBINE_HP_VANES.get(),
                        SplittheAtom.TURBINE_LP_STAGE.get(), SplittheAtom.TURBINE_LP_VANES.get(),
                        SplittheAtom.STEEL_CASING.get())
                .addStoryBoard("turbine/assembly", PonderShift.of("turbine/assembly", SteamScenes::turbineAssembly), StaPonderTags.STEAM_CYCLE)
                .addStoryBoard("turbine/operation", PonderShift.of("turbine/operation", SteamScenes::turbineOperation), StaPonderTags.STEAM_CYCLE);
        scenes.forComponents(SplittheAtom.CONDENSER.get())
                .addStoryBoard("condenser/structure", PonderShift.of("condenser/structure", SteamScenes::condenserStructure), StaPonderTags.STEAM_CYCLE)
                .addStoryBoard("condenser/usage", PonderShift.of("condenser/usage", SteamScenes::condenser), StaPonderTags.STEAM_CYCLE);
        scenes.forComponents(SplittheAtom.COOLING_TOWER_SPRAY.get(), SplittheAtom.COOLING_TOWER_BASIN.get())
                .addStoryBoard("cooling_tower/usage", PonderShift.of("cooling_tower/usage", SteamScenes::coolingTower), StaPonderTags.STEAM_CYCLE)
                .addStoryBoard("cooling_tower/shell", PonderShift.of("cooling_tower/shell", SteamScenes::coolingTowerShell), StaPonderTags.STEAM_CYCLE);
        scenes.forComponents(SplittheAtom.CONDENSER.get(), SplittheAtom.COOLING_TOWER_SPRAY.get(),
                        SplittheAtom.COOLING_TOWER_BASIN.get())
                .addStoryBoard("cooling_tower/circuit", PonderShift.of("cooling_tower/circuit", SteamScenes::coolingCircuit), StaPonderTags.STEAM_CYCLE);
        scenes.forComponents(SplittheAtom.CONDENSER.get())
                .addStoryBoard("turbine/operation", PonderShift.of("turbine/operation", SteamScenes::turbineOperation), StaPonderTags.STEAM_CYCLE);
        scenes.forComponents(SplittheAtom.CONDENSER.get(), SplittheAtom.COOLING_TOWER_SPRAY.get())
                .addStoryBoard("plant/overview", PonderShift.of("plant/overview", OverviewScenes::plant), StaPonderTags.REACTOR,
                        StaPonderTags.STEAM_CYCLE);
        scenes.forComponents(SplittheAtom.INDUSTRIAL_PUMP.get())
                .addStoryBoard("industrial_pump/usage", PonderShift.of("industrial_pump/usage", SteamScenes::industrialPump), StaPonderTags.STEAM_CYCLE)
                .addStoryBoard("reactor/loop", PonderShift.of("reactor/loop", ReactorScenes::loopBuild), StaPonderTags.REACTOR);

        scenes.forComponents(SplittheAtom.ELECTRIC_GENERATOR.get())
                .addStoryBoard("electric_generator/basics", PonderShift.of("electric_generator/basics", ElectricScenes::generator), StaPonderTags.ELECTRICITY)
                .addStoryBoard("electric_generator/basics", PonderShift.of("electric_generator/basics", ElectricScenes::motor), StaPonderTags.ELECTRICITY);
        List<ItemLike> cables = new ArrayList<>(List.of(SplittheAtom.CABLE.get(), SplittheAtom.INSULATED_CABLE.get(),
                SplittheAtom.CABLE_CONNECTOR.get()));
        SplittheAtom.ENCASED_CABLES.forEach(block -> cables.add(block.get()));
        scenes.forComponents(cables)
                .addStoryBoard("cable/basics", PonderShift.of("cable/basics", ElectricScenes::cables), StaPonderTags.ELECTRICITY);
        scenes.forComponents(SplittheAtom.CABLE_CONNECTOR.get(), SplittheAtom.ACCUMULATOR.get())
                .addStoryBoard("cable/basics", PonderShift.of("cable/basics", ElectricScenes::connectorModes), StaPonderTags.ELECTRICITY);
        scenes.forComponents(SplittheAtom.CABLE_SPLITTER.get(), SplittheAtom.CABLE_MERGER.get())
                .addStoryBoard("cable_splitter/usage", PonderShift.of("cable_splitter/usage", ElectricScenes::splitter), StaPonderTags.ELECTRICITY);
        scenes.forComponents(SplittheAtom.ACCUMULATOR.get())
                .addStoryBoard("accumulator/basics", PonderShift.of("accumulator/basics", ElectricScenes::accumulator), StaPonderTags.ELECTRICITY);
        if (SplittheAtom.STEEL_CABLE != null) {
            scenes.forComponents(SplittheAtom.STEEL_CABLE.get(), SplittheAtom.INSULATED_STEEL_CABLE.get())
                    .addStoryBoard("steel_cable/usage", PonderShift.of("steel_cable/usage", OverviewScenes::steelCable), StaPonderTags.ELECTRICITY);
        }

        List<ItemLike> instruments = new ArrayList<>(List.of(Instruments.SYSTEM_LINK.get()));
        Instruments.INSTRUMENTS.forEach(block -> instruments.add(block.get()));
        scenes.forComponents(instruments)
                .addStoryBoard("instrument/basics", PonderShift.of("instrument/basics", InstrumentScenes::basics), StaPonderTags.REACTOR,
                        StaPonderTags.STEAM_CYCLE);

        scenes.forComponents(SplittheAtom.NUCLEAR_BOMB_SMALL.get(), SplittheAtom.NUCLEAR_BOMB_MEDIUM.get(),
                        SplittheAtom.NUCLEAR_BOMB_LARGE.get(), SplittheAtom.NUCLEAR_BOMB_STAND_SMALL.get(),
                        SplittheAtom.NUCLEAR_BOMB_STAND_MEDIUM.get(), SplittheAtom.NUCLEAR_BOMB_STAND_LARGE.get())
                .addStoryBoard("nuclear_bomb/usage", PonderShift.of("nuclear_bomb/usage", WeaponScenes::bomb), StaPonderTags.WEAPONS);
        scenes.forComponents(SplittheAtom.NUCLEAR_BOMB_SMALL.get(), SplittheAtom.NUCLEAR_BOMB_MEDIUM.get(),
                        SplittheAtom.NUCLEAR_BOMB_LARGE.get(), RadiationRegistry.GEIGER_COUNTER.get(),
                        RadiationRegistry.HAZMAT_HOOD.get(), RadiationRegistry.HAZMAT_SUIT.get(),
                        RadiationRegistry.HAZMAT_TROUSERS.get(), RadiationRegistry.HAZMAT_BOOTS.get())
                .addStoryBoard("nuclear_bomb/effects", PonderShift.of("nuclear_bomb/effects", WeaponScenes::effects), StaPonderTags.WEAPONS,
                        StaPonderTags.RADIATION);

        scenes.forComponents(RadiationRegistry.GEIGER_COUNTER.get(), RadiationRegistry.DOSIMETER.get(),
                        SplittheAtom.URANIUM_ORE_ITEM.get(), SplittheAtom.DEEPSLATE_URANIUM_ORE_ITEM.get(),
                        SplittheAtom.URANIUM_BEARING_PEGMATITE_ITEM.get(), SplittheAtom.RAW_URANIUM_ITEM.get())
                .addStoryBoard("radiation/meters", PonderShift.of("radiation/meters", RadiationScenes::meters), StaPonderTags.RADIATION)
                .addStoryBoard("radiation/shielding", PonderShift.of("radiation/shielding", RadiationScenes::shielding), StaPonderTags.RADIATION);
        scenes.forComponents(SplittheAtom.FUEL_ROD_ITEM.get(), SplittheAtom.STEEL_VAT.get())
                .addStoryBoard("radiation/spent_fuel", PonderShift.of("radiation/spent_fuel", RadiationScenes::spentFuel), StaPonderTags.RADIATION);
        scenes.forComponents(SplittheAtom.NUCLEAR_WASTE_DRUM_ITEM.get(), SplittheAtom.NUCLEAR_WASTE.get())
                .addStoryBoard("radiation/waste", PonderShift.of("radiation/waste", RadiationScenes::waste), StaPonderTags.RADIATION)
                .addStoryBoard("radiation/shielding", PonderShift.of("radiation/shielding", RadiationScenes::shielding), StaPonderTags.RADIATION);
        scenes.forComponents(RadiationRegistry.HAZMAT_HOOD.get(), RadiationRegistry.HAZMAT_SUIT.get(),
                        RadiationRegistry.HAZMAT_TROUSERS.get(), RadiationRegistry.HAZMAT_BOOTS.get(),
                        RadiationRegistry.DECON_SOAP.get(), RadiationRegistry.DIAGNOSTIC_KIT.get(),
                        RadiationRegistry.POTASSIUM_IODIDE.get(), RadiationRegistry.PRUSSIAN_BLUE.get(),
                        RadiationRegistry.ANTIEMETIC.get(), RadiationRegistry.MARROW_STIMULANT.get(),
                        RadiationRegistry.ANTIBIOTICS.get())
                .addStoryBoard("radiation/protection", PonderShift.of("radiation/protection", RadiationScenes::protection), StaPonderTags.RADIATION);
    }

    public static void registerSharedText(SharedTextRegistrationHelper helper) {
    }
}
