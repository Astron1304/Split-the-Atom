package net.multyfora.sta.vat;

import java.util.ArrayList;
import java.util.List;

import com.simibubi.create.foundation.model.BakedModelWrapperWithData;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.client.model.pipeline.QuadBakingVertexConsumer;

public class SteelVatModel extends BakedModelWrapperWithData {

    public static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID,
            "block/reactor_casing");
    private static final ModelProperty<Placement> PLACEMENT = new ModelProperty<>();
    private static final float SHEET = 128.0F;

    private static final int[] PLATE = { 64, 32 };
    private static final int[] RIM_WEST = { 48, 32 };
    private static final int[] RIM_NORTH = { 80, 0 };
    private static final int[] RIM_WEST_END = { 48, 16 };
    private static final int[] RIM_NORTH_END = { 64, 0 };
    private static final int[] RIM_INNER_CORNER = { 64, 16 };

    private TextureAtlasSprite sprite;

    public SteelVatModel(BakedModel originalModel) {
        super(originalModel);
    }

    record Placement(int dx, int layer, int dz, int radius, int height) {

        static Placement of(SteelVatStructure.Shape shape, BlockPos pos) {
            BlockPos offset = pos.subtract(shape.center());
            return new Placement(offset.getX(), offset.getY(), offset.getZ(), shape.radius(), shape.height());
        }

        int outputLayer() {
            return (height - 2) / 2;
        }
    }

    private record Piece(float a0, float b0, float a1, float b1, float u0, float v0, float u1, float v1) {

        static Piece whole(int u, int v, boolean mirrorU, boolean mirrorV) {
            return new Piece(0, 0, 1, 1, mirrorU ? u + 16 : u, mirrorV ? v + 16 : v, mirrorU ? u : u + 16,
                    mirrorV ? v : v + 16);
        }
    }

    @Override
    protected ModelData.Builder gatherModelData(ModelData.Builder builder, BlockAndTintGetter world, BlockPos pos,
            BlockState state, ModelData blockEntityData) {
        if (world.getBlockEntity(pos) instanceof SteelVatBlockEntity vat && vat.getShape() != null) {
            builder.with(PLACEMENT, Placement.of(vat.getShape(), pos));
        }
        return builder;
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource rand, ModelData data,
            RenderType renderType) {
        if (side == null) {
            return List.of();
        }
        Placement placement = data.get(PLACEMENT);
        List<Piece> pieces = placement == null ? loose() : pieces(placement, side);
        List<BakedQuad> quads = new ArrayList<>(pieces.size());
        for (Piece piece : pieces) {
            quads.add(bake(side, piece));
        }
        return quads;
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource rand) {
        return getQuads(state, side, rand, ModelData.EMPTY, null);
    }

    private static List<Piece> loose() {
        return List.of(new Piece(0, 0, .5F, .5F, 0, 0, 8, 8),
                new Piece(.5F, 0, 1, .5F, 40, 0, 48, 8),
                new Piece(0, .5F, .5F, 1, 0, 56, 8, 64),
                new Piece(.5F, .5F, 1, 1, 40, 56, 48, 64));
    }

    private static List<Piece> pieces(Placement p, Direction side) {
        if (side.getAxis().isVertical()) {
            boolean wall = SteelVatStructure.isWall(p.dx, p.dz, p.radius);
            return List.of(wall ? rim(p) : Piece.whole(PLATE[0], PLATE[1], false, false));
        }

        int nx = p.dx + side.getStepX();
        int nz = p.dz + side.getStepZ();
        if (SteelVatStructure.inFootprint(nx, nz, p.radius)) {
            return List.of(Piece.whole(PLATE[0], PLATE[1], false, false));
        }

        int row = p.layer == p.height - 1 ? 0 : p.layer == 0 ? 3 : p.layer > p.outputLayer() ? 1 : 2;
        int distance = side.getAxis() == Direction.Axis.X ? Math.abs(p.dx) : Math.abs(p.dz);
        if (distance != p.radius + 1) {
            return List.of(new Piece(0, 0, .5F, 1, 0, row * 16, 8, row * 16 + 16),
                    new Piece(.5F, 0, 1, 1, 40, row * 16, 48, row * 16 + 16));
        }

        int along = switch (side) {
            case NORTH -> -p.dx;
            case SOUTH -> p.dx;
            case WEST -> p.dz;
            default -> -p.dz;
        };
        int column = along + 1;
        if (column == 1 && row != 0 && row != 3) {
            boolean port = p.layer == p.outputLayer() || p.layer == p.outputLayer() + 1;
            if (!port) {
                return List.of(Piece.whole(PLATE[0], PLATE[1], false, false));
            }
        }
        return List.of(Piece.whole(column * 16, row * 16, false, false));
    }

    private static Piece rim(Placement p) {
        int ax = Math.abs(p.dx);
        int az = Math.abs(p.dz);
        int[] tile;
        if (az == 0) {
            tile = RIM_WEST;
        } else if (ax == 0) {
            tile = RIM_NORTH;
        } else if (!SteelVatStructure.inFootprint(-ax, -az - 1, p.radius)
                && !SteelVatStructure.inFootprint(-ax - 1, -az, p.radius)) {
            tile = ax >= az ? RIM_WEST_END : RIM_NORTH_END;
        } else {
            tile = RIM_INNER_CORNER;
        }
        return Piece.whole(tile[0], tile[1], p.dx > 0, p.dz > 0);
    }

    private BakedQuad bake(Direction side, Piece piece) {
        if (sprite == null) {
            sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(TEXTURE);
        }
        QuadBakingVertexConsumer baker = new QuadBakingVertexConsumer();
        baker.setDirection(side);
        baker.setSprite(sprite);
        baker.setShade(true);
        baker.setHasAmbientOcclusion(true);
        baker.setTintIndex(-1);

        float[][] corners = { { piece.a0, piece.b0, piece.u0, piece.v0 }, { piece.a0, piece.b1, piece.u0, piece.v1 },
                { piece.a1, piece.b1, piece.u1, piece.v1 }, { piece.a1, piece.b0, piece.u1, piece.v0 } };
        for (int i = 0; i < 4; i++) {
            float[] corner = corners[side == Direction.DOWN ? 3 - i : i];
            float a = corner[0];
            float b = corner[1];
            float x, y, z;
            switch (side) {
                case UP -> { x = a; y = 1; z = b; }
                case DOWN -> { x = a; y = 0; z = b; }
                case NORTH -> { x = 1 - a; y = 1 - b; z = 0; }
                case SOUTH -> { x = a; y = 1 - b; z = 1; }
                case WEST -> { x = 0; y = 1 - b; z = a; }
                default -> { x = 1; y = 1 - b; z = 1 - a; }
            }
            baker.addVertex(x, y, z)
                    .setColor(-1)
                    .setUv(sprite.getU(corner[2] / SHEET), sprite.getV(corner[3] / SHEET))
                    .setNormal(side.getStepX(), side.getStepY(), side.getStepZ());
        }
        return baker.bakeQuad();
    }
}
