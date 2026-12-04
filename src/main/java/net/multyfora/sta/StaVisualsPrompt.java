package net.multyfora.sta;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import net.createmod.catnip.config.ui.BaseConfigScreen;
import net.createmod.catnip.config.ui.ConfigScreen;
import net.createmod.catnip.config.ui.SubMenuConfigScreen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;

import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

public final class StaVisualsPrompt {

    private static final Path SEEN_MARKER = FMLPaths.CONFIGDIR.get().resolve("sta-visuals-prompt-seen");
    private static boolean shown;

    private StaVisualsPrompt() {
    }

    public static void register(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, (mod, parent) -> new BaseConfigScreen(parent, SplittheAtom.MODID));
        NeoForge.EVENT_BUS.addListener(StaVisualsPrompt::onScreenOpening);
    }

    public static Screen visualsScreen(Screen parent) {
        ConfigScreen.modID = SplittheAtom.MODID;
        return new SubMenuConfigScreen(new BaseConfigScreen(parent, SplittheAtom.MODID), ModConfig.Type.CLIENT, StaClientConfig.SPEC);
    }

    private static void onScreenOpening(ScreenEvent.Opening event) {
        if (shown || !(event.getNewScreen() instanceof TitleScreen title)) {
            return;
        }
        shown = true;
        if (Files.exists(SEEN_MARKER)) {
            return;
        }
        try {
            Files.createFile(SEEN_MARKER);
        } catch (IOException e) {
            SplittheAtom.LOGGER.warn("Could not save the visuals prompt marker", e);
        }
        event.setNewScreen(new ConfirmScreen(
                configure -> Minecraft.getInstance().setScreen(configure ? visualsScreen(title) : title),
                Component.translatable("sta.visuals_prompt.title"),
                Component.translatable("sta.visuals_prompt.message"),
                Component.translatable("sta.visuals_prompt.configure"),
                Component.translatable("sta.visuals_prompt.close")));
    }
}
