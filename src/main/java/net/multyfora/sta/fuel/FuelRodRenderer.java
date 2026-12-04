package net.multyfora.sta.fuel;

import com.mojang.blaze3d.vertex.PoseStack;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.ModelEvent;

public class FuelRodRenderer implements BlockEntityRenderer<FuelRodBlockEntity> {

    public static final PartialModel SUPPORT = PartialModel
            .of(ResourceLocation.fromNamespaceAndPath("sta", "block/fuel_rod_support"));

    public FuelRodRenderer(BlockEntityRendererProvider.Context context) {
    }

    public static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        event.register(ModelResourceLocation.standalone(SUPPORT.modelLocation()));
    }

    @Override
    public void render(FuelRodBlockEntity blockEntity, float partialTick, PoseStack poseStack,
            MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        BlockState state = blockEntity.getBlockState();
        Level level = blockEntity.getLevel();
        BlockPos pos = blockEntity.getBlockPos();
        if (level == null || level.getBlockState(pos.below()).getBlock() instanceof FuelRodBlock) {
            return;
        }
        double lift = (columnHeight(level, pos) - 1) / 2.0D;
        int light = LevelRenderer.getLightColor(level, pos.above((int) Math.floor(lift + 0.5D)));
        CachedBuffers.partial(SUPPORT, state)
                .translate(0.0D, lift, 0.0D)
                .light(light)
                .renderInto(poseStack, bufferSource.getBuffer(RenderType.cutoutMipped()));
    }

    @Override
    public AABB getRenderBoundingBox(FuelRodBlockEntity blockEntity) {
        BlockPos pos = blockEntity.getBlockPos();
        Level level = blockEntity.getLevel();
        int height = level == null ? 1 : columnHeight(level, pos);
        return new AABB(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1, pos.getY() + height, pos.getZ() + 1);
    }

    private static int columnHeight(Level level, BlockPos base) {
        int height = 1;
        while (level.getBlockState(base.above(height)).getBlock() instanceof FuelRodBlock) {
            height++;
        }
        return height;
    }
}
