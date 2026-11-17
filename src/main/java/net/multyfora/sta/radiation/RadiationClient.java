package net.multyfora.sta.radiation;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.radiation.client.ClientRadiation;
import net.multyfora.sta.radiation.client.DosimeterHud;
import net.multyfora.sta.radiation.client.FalloutAmbience;
import net.multyfora.sta.radiation.client.GeigerClient;
import net.multyfora.sta.radiation.client.HazmatArmorModel;
import net.multyfora.sta.radiation.client.RadiationHud;
import net.multyfora.sta.radiation.client.RadiationTrail;
import net.multyfora.sta.radiation.client.SicknessEffects;
import net.multyfora.sta.radiation.client.UseAnimations;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;

public final class RadiationClient {

    private RadiationClient() {
    }

    public static void registerClientHooks(IEventBus modEventBus) {
        modEventBus.addListener(RadiationClient::onClientSetup);
        modEventBus.addListener(RadiationClient::onRegisterGuiLayers);
        modEventBus.addListener(UseAnimations::register);
        modEventBus.addListener(HazmatArmorModel::onRegisterLayers);
        modEventBus.addListener(HazmatArmorModel::onAddLayers);
        NeoForge.EVENT_BUS.addListener(RadiationClient::onClientTick);
        NeoForge.EVENT_BUS.addListener(SicknessEffects::onComputeCameraAngles);
        NeoForge.EVENT_BUS.addListener(SicknessEffects::onComputeFov);
        NeoForge.EVENT_BUS.addListener(RadiationClient::onLoggingOut);
        NeoForge.EVENT_BUS.addListener(RadiationTrail::onScreenRender);
    }

    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            ItemProperties.register(RadiationRegistry.GEIGER_COUNTER.get(),
                    ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "needle"), RadiationClient::needle);
            ItemProperties.register(RadiationRegistry.DOSIMETER.get(),
                    ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "dose"), RadiationClient::doseLevel);
            ItemProperties.register(SplittheAtom.NUCLEAR_WASTE_DRUM_ITEM.get(),
                    ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "filled"),
                    (stack, level, entity, seed) -> WasteDrumItem.contents(stack) > 0 ? 1.0F : 0.0F);
            for (Item treatment : new Item[] { RadiationRegistry.POTASSIUM_IODIDE.get(),
                    RadiationRegistry.PRUSSIAN_BLUE.get(), RadiationRegistry.ANTIEMETIC.get(),
                    RadiationRegistry.ANTIBIOTICS.get(), RadiationRegistry.MARROW_STIMULANT.get() }) {
                ItemProperties.register(treatment, ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "use"),
                        (stack, level, entity, seed) -> UseAnimations.useProgress(entity, stack));
            }
        });
    }

    private static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CAMERA_OVERLAYS,
                ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "radiation_sickness"),
                SicknessEffects::render);
        event.registerAbove(VanillaGuiLayers.HOTBAR,
                ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "geiger_meter"), RadiationHud::render);
        event.registerAbove(VanillaGuiLayers.HOTBAR,
                ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "dosimeter_display"), DosimeterHud::render);
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        GeigerClient.tick(mc);
        DosimeterHud.tick(mc);
        FalloutAmbience.tick(mc);
        SicknessEffects.tick(mc);
    }

    private static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientRadiation.reset();
    }

    private static float needle(ItemStack stack, ClientLevel level, LivingEntity entity, int seed) {
        if (!DeviceComponents.geigerScanning(stack)) {
            return 0.0F;
        }
        Minecraft mc = Minecraft.getInstance();
        float position = entity != null && entity == mc.player && GeigerClient.active()
                ? GeigerClient.needle(mc.getTimer().getGameTimeDeltaPartialTick(false))
                : DeviceComponents.geigerLevel(stack);
        return 0.05F + 0.95F * Mth.clamp(position, 0.0F, 1.0F);
    }

    private static float doseLevel(ItemStack stack, ClientLevel level, LivingEntity entity, int seed) {
        return DosimeterItem.tier(DeviceComponents.dosimeterDose(stack)) / 3.0F;
    }
}
