package net.multyfora.sta.radiation.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.multyfora.sta.radiation.RadiationRegistry;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

public final class UseAnimations {

    public static final EnumProxy<HumanoidModel.ArmPose> MEDICAL_POSE = new EnumProxy<>(HumanoidModel.ArmPose.class,
            true, (IArmPoseTransformer) MedicalHands::pose);
    public static final EnumProxy<HumanoidModel.ArmPose> READ_POSE = new EnumProxy<>(HumanoidModel.ArmPose.class,
            false, (IArmPoseTransformer) UseAnimations::readPose);

    private UseAnimations() {
    }

    public static void register(RegisterClientExtensionsEvent event) {
        MedicalProps.register(event);
        event.registerItem(new IClientItemExtensions() {
            @Override
            public HumanoidModel.ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
                if (!entity.isUsingItem() || entity.getUsedItemHand() != hand) {
                    return null;
                }
                return READ_POSE.getValue();
            }

            @Override
            public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm,
                    ItemStack stack, float partial, float equip, float swing) {
                InteractionHand hand = arm == player.getMainArm() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
                if (!player.isUsingItem() || player.getUsedItemHand() != hand || player.getUseItemRemainingTicks() <= 0) {
                    return false;
                }
                readFirstPerson(pose, player, arm, partial);
                return true;
            }
        }, RadiationRegistry.DOSIMETER.get());
        event.registerItem(HazmatArmorModel.EXTENSIONS, RadiationRegistry.HAZMAT_HOOD.get(),
                RadiationRegistry.HAZMAT_SUIT.get(), RadiationRegistry.HAZMAT_TROUSERS.get(),
                RadiationRegistry.HAZMAT_BOOTS.get());
    }

    private static float used(LivingEntity entity, float partial) {
        return Math.max(0.0F, entity.getTicksUsingItem() + partial);
    }

    private static void readFirstPerson(PoseStack pose, LocalPlayer player, HumanoidArm arm, float partial) {
        int k = arm == HumanoidArm.RIGHT ? 1 : -1;
        float t = used(player, partial);
        float raise = Mth.clamp(t / 6.0F, 0.0F, 1.0F);
        raise = raise * raise * (3.0F - 2.0F * raise);
        float press = player.isShiftKeyDown() ? Mth.sin(t * 1.7F) * 0.006F : 0.0F;
        pose.translate(raise * 0.6F * k, raise * 0.1F, 0.0F);
        pose.mulPose(Axis.YP.rotationDegrees(k * raise * 90.0F));
        pose.mulPose(Axis.XP.rotationDegrees(raise * -6.0F));
        pose.mulPose(Axis.ZP.rotationDegrees(k * raise * 4.0F));
        pose.translate(k * 0.56F, -0.52F + press, -0.72F);
    }

    private static void readPose(HumanoidModel<?> model, LivingEntity entity, HumanoidArm arm) {
        ModelPart part = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        float k = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
        float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        float raise = Mth.clamp(used(entity, partial) / 6.0F, 0.0F, 1.0F);
        part.xRot = Mth.lerp(raise, part.xRot, -1.45F);
        part.yRot = -k * 0.55F * raise;
    }
}
