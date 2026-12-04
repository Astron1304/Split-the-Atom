package net.multyfora.sta;

import net.multyfora.sta.compat.sable.SableCompat;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class StaAdvancements {

    public static final String REACTOR_LIT = "reactor/doctor_manhattan";
    public static final String EXCURSION = "reactor/houston";
    public static final String EXCURSION_SAVED = "reactor/failure_is_not_an_option";
    public static final String MELTDOWN = "reactor/not_great_not_terrible";
    public static final String TANK_BURST = "power/under_pressure";
    public static final String SHOCKED = "power/great_scott";
    public static final String BOMB_ARMED = "bomb/stop_worrying";
    public static final String BOMB_DEFUSED_LATE = "bomb/double_o_seven";
    public static final String NUKE_FLASH = "bomb/thousand_suns";
    public static final String NUKE_SURVIVED = "bomb/duck_and_cover";
    public static final String WASHED = "radiation/damned_spot";
    public static final String BLUE_PILL = "radiation/blue_pill";
    public static final String SICK = "radiation/mr_stark";
    public static final String RECOVERED = "radiation/life_finds_a_way";
    public static final String BLAZE_FED = "fuel/feed_me_seymour";
    public static final String CAKE_SHOT = "radiation/let_them_eat_cake";

    private static final String CRITERION = "trigger";

    private StaAdvancements() {
    }

    public static void award(Player player, String id) {
        if (!(player instanceof ServerPlayer serverPlayer) || serverPlayer.getServer() == null) {
            return;
        }
        AdvancementHolder holder = serverPlayer.getServer().getAdvancements()
                .get(ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, id));
        if (holder == null) {
            return;
        }
        AdvancementProgress progress = serverPlayer.getAdvancements().getOrStartProgress(holder);
        if (!progress.isDone()) {
            serverPlayer.getAdvancements().award(holder, CRITERION);
        }
    }

    public static void awardNear(ServerLevel level, Vec3 at, double radius, String id) {
        Vec3 centre = SableCompat.toWorld(level, at);
        double reach = radius * radius;
        for (ServerPlayer player : level.players()) {
            if (!player.isSpectator() && player.position().distanceToSqr(centre) <= reach) {
                award(player, id);
            }
        }
    }
}
