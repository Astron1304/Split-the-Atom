package net.multyfora.sta.radiation.client;

import javax.annotation.Nullable;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

public final class HazmatArmorModel {

    public static final ModelLayerLocation OUTER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "hazmat"), "outer");
    public static final ModelLayerLocation INNER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "hazmat"), "inner");

    private static final CubeDeformation HOOD = new CubeDeformation(0.55F);
    private static final CubeDeformation SUIT = new CubeDeformation(0.42F);
    private static final CubeDeformation BOOTS = new CubeDeformation(0.48F);
    private static final CubeDeformation TROUSERS = new CubeDeformation(0.3F);
    private static final CubeDeformation SEAL = new CubeDeformation(0.6F);

    @Nullable
    private static HumanoidModel<LivingEntity> outer;
    @Nullable
    private static HumanoidModel<LivingEntity> inner;

    public static final IClientItemExtensions EXTENSIONS = new IClientItemExtensions() {
        @Override
        public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity, ItemStack stack, EquipmentSlot slot,
                HumanoidModel<?> original) {
            HumanoidModel<?> model = slot == EquipmentSlot.LEGS ? inner : outer;
            return model == null ? original : model;
        }
    };

    private HazmatArmorModel() {
    }

    public static void onRegisterLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(OUTER, HazmatArmorModel::outerLayer);
        event.registerLayerDefinition(INNER, HazmatArmorModel::innerLayer);
    }

    public static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        outer = new HumanoidModel<>(event.getEntityModels().bakeLayer(OUTER));
        inner = new HumanoidModel<>(event.getEntityModels().bakeLayer(INNER));
    }

    private static LayerDefinition outerLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0)
                .addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F, HOOD), PartPose.ZERO);
        head.addOrReplaceChild("mask", CubeListBuilder.create().texOffs(0, 32)
                .addBox(-3.0F, -4.5F, -5.3F, 6.0F, 4.0F, 1.0F), PartPose.ZERO);
        head.addOrReplaceChild("filter", CubeListBuilder.create().texOffs(14, 32)
                .addBox(-1.5F, -3.5F, -7.1F, 3.0F, 3.0F, 2.0F), PartPose.ZERO);
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);

        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(16, 16)
                .addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, SUIT), PartPose.ZERO);
        body.addOrReplaceChild("collar", CubeListBuilder.create().texOffs(24, 32)
                .addBox(-4.0F, -0.4F, -2.0F, 8.0F, 1.0F, 4.0F, SEAL), PartPose.ZERO);
        body.addOrReplaceChild("belt", CubeListBuilder.create().texOffs(24, 38)
                .addBox(-4.0F, 8.0F, -2.0F, 8.0F, 1.0F, 4.0F, SEAL), PartPose.ZERO);

        PartDefinition rightArm = root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(40, 16)
                .addBox(-3.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, SUIT), PartPose.offset(-5.0F, 2.0F, 0.0F));
        rightArm.addOrReplaceChild("cuff", CubeListBuilder.create().texOffs(48, 32)
                .addBox(-3.0F, 6.0F, -2.0F, 4.0F, 1.0F, 4.0F, SEAL), PartPose.ZERO);
        PartDefinition leftArm = root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(40, 16).mirror()
                .addBox(-1.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, SUIT), PartPose.offset(5.0F, 2.0F, 0.0F));
        leftArm.addOrReplaceChild("cuff", CubeListBuilder.create().texOffs(48, 32).mirror()
                .addBox(-1.0F, 6.0F, -2.0F, 4.0F, 1.0F, 4.0F, SEAL), PartPose.ZERO);

        boot(root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(0, 16)
                .addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, BOOTS), PartPose.offset(-1.9F, 12.0F, 0.0F)), false);
        boot(root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(0, 16).mirror()
                .addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, BOOTS), PartPose.offset(1.9F, 12.0F, 0.0F)), true);
        return LayerDefinition.create(mesh, 64, 64);
    }

    private static void boot(PartDefinition leg, boolean mirror) {
        leg.addOrReplaceChild("ring", CubeListBuilder.create().texOffs(48, 40).mirror(mirror)
                .addBox(-2.0F, 6.0F, -2.0F, 4.0F, 1.0F, 4.0F, SEAL), PartPose.ZERO);
        leg.addOrReplaceChild("toe", CubeListBuilder.create().texOffs(48, 46).mirror(mirror)
                .addBox(-2.0F, 10.0F, -3.0F, 4.0F, 2.0F, 1.0F, new CubeDeformation(0.3F)), PartPose.ZERO);
    }

    private static LayerDefinition innerLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(16, 16)
                .addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, TROUSERS), PartPose.ZERO);
        root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0F, 2.0F, 0.0F));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0F, 2.0F, 0.0F));
        PartDefinition right = root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(0, 16)
                .addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, TROUSERS), PartPose.offset(-1.9F, 12.0F, 0.0F));
        right.addOrReplaceChild("knee", CubeListBuilder.create().texOffs(0, 32)
                .addBox(-2.0F, 3.0F, -2.75F, 4.0F, 3.0F, 1.0F), PartPose.ZERO);
        PartDefinition left = root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(0, 16).mirror()
                .addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, TROUSERS), PartPose.offset(1.9F, 12.0F, 0.0F));
        left.addOrReplaceChild("knee", CubeListBuilder.create().texOffs(0, 32).mirror()
                .addBox(-2.0F, 3.0F, -2.75F, 4.0F, 3.0F, 1.0F), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64);
    }
}
