package net.multyfora.sta.cherenkov;

import java.util.OptionalInt;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(SplittheAtom.MODID)
public class CherenkovTest {

    @GameTest(template = "empty3x3x4", timeoutTicks = 100)
    public static void glowExpiresAfterItsDuration(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        Vec3 pos = helper.absoluteVec(new Vec3(1.5D, 2.0D, 1.5D));
        OptionalInt id = CherenkovEffects.start(helper.getLevel(), pos, 100.0F, 0);
        helper.assertTrue(id.isPresent(), "a glow should start");
        CherenkovEffects.Effect effect = find(id.getAsInt());
        helper.assertTrue(effect != null, "the glow should be active");
        helper.assertTrue(effect.scale() == CherenkovEffects.MAX_SCALE, "scale should be clamped, was " + effect.scale());
        helper.assertTrue(effect.durationTicks() == CherenkovEffects.MIN_DURATION_SECONDS * 20,
                "duration should be clamped, was " + effect.durationTicks());
        helper.assertTrue(effect.dimension() == helper.getLevel().dimension(), "glow should keep its dimension");
        helper.runAfterDelay(effect.durationTicks() + 2, () -> {
            helper.assertTrue(find(id.getAsInt()) == null, "the glow should have expired");
            CherenkovEffects.stop(server, id.getAsInt());
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4")
    public static void commandsStartAndStopGlows(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        CommandSourceStack source = server.createCommandSourceStack().withLevel(helper.getLevel())
                .withPosition(helper.absoluteVec(new Vec3(1.5D, 1.0D, 1.5D))).withSuppressedOutput();
        int before = CherenkovEffects.active().size();

        server.getCommands().performPrefixedCommand(source, "sta cherenkov start ~ ~2 ~ 2 10");
        helper.assertTrue(CherenkovEffects.active().size() == before + 1, "start should add a glow");
        CherenkovEffects.Effect started = null;
        for (CherenkovEffects.Effect effect : CherenkovEffects.active()) {
            started = effect;
        }
        helper.assertTrue(started.pos().distanceTo(helper.absoluteVec(new Vec3(1.5D, 3.0D, 1.5D))) < 1e-6,
                "relative coordinates should resolve against the source, got " + started.pos());
        helper.assertTrue(started.scale() == 2.0F && started.durationTicks() == 200,
                "scale and duration should come from the command");

        server.getCommands().performPrefixedCommand(source, "sta cherenkov stop " + started.id());
        helper.assertTrue(find(started.id()) == null, "stop <id> should remove the glow");

        server.getCommands().performPrefixedCommand(source, "sta cherenkov start 0 100 0");
        server.getCommands().performPrefixedCommand(source, "sta cherenkov start 0 100 0");
        server.getCommands().performPrefixedCommand(source, "sta cherenkov stop all");
        helper.assertTrue(CherenkovEffects.active().isEmpty(), "stop all should clear every glow");
        helper.succeed();
    }

    private static CherenkovEffects.Effect find(int id) {
        for (CherenkovEffects.Effect effect : CherenkovEffects.active()) {
            if (effect.id() == id) {
                return effect;
            }
        }
        return null;
    }
}
