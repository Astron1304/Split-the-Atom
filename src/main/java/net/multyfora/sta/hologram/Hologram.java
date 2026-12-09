package net.multyfora.sta.hologram;

import java.util.List;

import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public record Hologram(String id, BlockPos pos, AABB box, HologramFrame frame, int color, @Nullable Component title,
        @Nullable Component detail, @Nullable BlockState ghost, List<Part> parts, Direction flow, boolean arrows,
        Vec3 label, float spin, boolean alert, boolean done) {

    public record Part(PartialModel model, Quaternionf rotation) {

        public static Part plain(PartialModel model) {
            return new Part(model, new Quaternionf());
        }
    }

    public Vec3 centre() {
        return box.getCenter();
    }

    public boolean beside() {
        return label.equals(Vec3.ZERO);
    }

    public boolean labelled() {
        return title != null;
    }
}
