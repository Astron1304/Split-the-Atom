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

    public enum Kind {
        PILLS,
        INJECT,
        TEST,
        SCRUB,
        READ
    }

    public static final EnumProxy<HumanoidModel.ArmPose> PILLS_POSE = new EnumProxy<>(HumanoidModel.ArmPose.class,
            false, (IArmPoseTransformer) (model, entity, arm) -> pose(Kind.PILLS, model, entity, arm));
    public static final EnumProxy<HumanoidModel.ArmPose> INJECT_POSE = new EnumProxy<>(HumanoidModel.ArmPose.class,
            false, (IArmPoseTransformer) (model, entity, arm) -> pose(Kind.INJECT, model, entity, arm));
    public static final EnumProxy<HumanoidModel.ArmPose> TEST_POSE = new EnumProxy<>(HumanoidModel.ArmPose.class,
            false, (IArmPoseTransformer) (model, entity, arm) -> pose(Kind.TEST, model, entity, arm));
    public static final EnumProxy<HumanoidModel.ArmPose> SCRUB_POSE = new EnumProxy<>(HumanoidModel.ArmPose.class,
            false, (IArmPoseTransformer) (model, entity, arm) -> pose(Kind.SCRUB, model, entity, arm));
    public static final EnumProxy<HumanoidModel.ArmPose> READ_POSE = new EnumProxy<>(HumanoidModel.ArmPose.class,
            false, (IArmPoseTransformer) (model, entity, arm) -> pose(Kind.READ, model, entity, arm));

    private UseAnimations() {
    }

    public static void register(RegisterClientExtensionsEvent event) {
        event.registerItem(extensions(Kind.PILLS), RadiationRegistry.POTASSIUM_IODIDE.get(),
                RadiationRegistry.PRUSSIAN_BLUE.get(), RadiationRegistry.ANTIEMETIC.get(),
                RadiationRegistry.ANTIBIOTICS.get());
        event.registerItem(extensions(Kind.INJECT), RadiationRegistry.MARROW_STIMULANT.get());
        event.registerItem(extensions(Kind.TEST), RadiationRegistry.DIAGNOSTIC_KIT.get());
        event.registerItem(extensions(Kind.SCRUB), RadiationRegistry.DECON_SOAP.get());
        event.registerItem(extensions(Kind.READ), RadiationRegistry.DOSIMETER.get());
        event.registerItem(HazmatArmorModel.EXTENSIONS, RadiationRegistry.HAZMAT_HOOD.get(),
                RadiationRegistry.HAZMAT_SUIT.get(), RadiationRegistry.HAZMAT_TROUSERS.get(),
                RadiationRegistry.HAZMAT_BOOTS.get());
    }

    private static IClientItemExtensions extensions(Kind kind) {
        return new IClientItemExtensions() {
            @Override
            public HumanoidModel.ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
                if (!entity.isUsingItem() || entity.getUsedItemHand() != hand) {
                    return null;
                }
                return switch (kind) {
                    case PILLS -> PILLS_POSE.getValue();
                    case INJECT -> INJECT_POSE.getValue();
                    case TEST -> TEST_POSE.getValue();
                    case SCRUB -> SCRUB_POSE.getValue();
                    case READ -> READ_POSE.getValue();
                };
            }

            @Override
            public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm,
                    ItemStack stack, float partial, float equip, float swing) {
                InteractionHand hand = arm == player.getMainArm() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
                if (!player.isUsingItem() || player.getUsedItemHand() != hand || player.getUseItemRemainingTicks() <= 0) {
                    return false;
                }
                firstPerson(kind, pose, player, arm, stack, partial);
                return true;
            }
        };
    }

    public static float useProgress(LivingEntity entity, ItemStack stack) {
        if (entity == null || !entity.isUsingItem() || entity.getUseItem() != stack) {
            return 0.0F;
        }
        return progress(entity, stack, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
    }

    private static float progress(LivingEntity entity, ItemStack stack, float partial) {
        int duration = stack.getUseDuration(entity);
        if (duration <= 0 || duration > 1000) {
            return 0.0F;
        }
        float remaining = entity.getUseItemRemainingTicks() - partial + 1.0F;
        return Mth.clamp(1.0F - remaining / duration, 0.0F, 1.0F);
    }

    private static float used(LivingEntity entity, float partial) {
        return Math.max(0.0F, entity.getTicksUsingItem() + partial);
    }

    private static float phase(float p, float from, float to) {
        float t = Mth.clamp((p - from) / (to - from), 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    private static void toFace(PoseStack pose, int k, float f, float drop, float tilt, float roll) {
        pose.translate(f * 0.6F * k, f * -drop, 0.0F);
        pose.mulPose(Axis.YP.rotationDegrees(k * f * 90.0F));
        pose.mulPose(Axis.XP.rotationDegrees(f * tilt));
        pose.mulPose(Axis.ZP.rotationDegrees(k * f * roll));
    }

    private static void firstPerson(Kind kind, PoseStack pose, LocalPlayer player, HumanoidArm arm, ItemStack stack,
            float partial) {
        int k = arm == HumanoidArm.RIGHT ? 1 : -1;
        float p = progress(player, stack, partial);
        float t = used(player, partial);
        switch (kind) {
            case PILLS -> {
                float raise = phase(p, 0.0F, 0.18F);
                float pour = phase(p, 0.22F, 0.34F) * (1.0F - phase(p, 0.5F, 0.6F));
                float shake = p > 0.34F && p < 0.5F ? Mth.sin(t * 3.2F) : 0.0F;
                float mouth = phase(p, 0.62F, 0.8F) * (1.0F - phase(p, 0.9F, 1.0F));
                pose.translate(k * (0.56F - 0.2F * raise - 0.3F * mouth - 0.06F * pour),
                        -0.52F + 0.1F * raise + 0.2F * mouth + 0.14F * pour, -0.72F + 0.14F * mouth);
                pose.mulPose(Axis.YP.rotationDegrees(-k * 15.0F * raise));
                pose.mulPose(Axis.ZP.rotationDegrees(k * (100.0F + 6.0F * shake) * pour));
                pose.mulPose(Axis.XP.rotationDegrees(50.0F * mouth));
            }
            case INJECT -> {
                float raise = phase(p, 0.0F, 0.35F);
                float wind = phase(p, 0.35F, 0.52F);
                float jab = phase(p, 0.52F, 0.6F);
                float tremble = p > 0.6F ? Mth.sin(t * 3.1F) * 0.004F : 0.0F;
                pose.translate(k * 0.56F - k * 0.12F * raise, -0.52F - 0.04F * raise + 0.06F * wind - 0.22F * jab
                        + tremble, -0.72F + 0.04F * wind - 0.1F * jab);
                pose.mulPose(Axis.ZP.rotationDegrees(k * (25.0F * raise + 15.0F * jab)));
                pose.mulPose(Axis.XP.rotationDegrees(-20.0F * raise + 25.0F * jab));
            }
            case TEST -> {
                float raise = phase(p, 0.0F, 0.2F);
                float read = phase(p, 0.82F, 1.0F);
                float tap = (float) Math.pow(Math.max(0.0F, Mth.sin(t * 0.78F)), 6.0D) * (1.0F - read);
                toFace(pose, k, raise, 0.42F - 0.12F * read, 22.0F - 12.0F * read, 8.0F);
                pose.translate(k * 0.56F, -0.52F - 0.03F * tap, -0.72F);
                pose.mulPose(Axis.XP.rotationDegrees(6.0F * tap));
            }
            case SCRUB -> {
                float raise = phase(p, 0.0F, 0.12F);
                float circle = t * 0.55F;
                pose.translate(k * 0.56F - k * 0.3F * raise + Mth.sin(circle) * 0.1F * raise,
                        -0.52F - 0.08F * raise + Mth.cos(circle) * 0.06F * raise, -0.72F + 0.06F * raise);
                pose.mulPose(Axis.ZP.rotationDegrees(k * Mth.sin(circle) * 12.0F * raise));
                pose.mulPose(Axis.XP.rotationDegrees(-22.0F * raise));
            }
            case READ -> {
                float raise = Mth.clamp(t / 6.0F, 0.0F, 1.0F);
                raise = raise * raise * (3.0F - 2.0F * raise);
                float press = player.isShiftKeyDown() ? Mth.sin(t * 1.7F) * 0.006F : 0.0F;
                toFace(pose, k, raise, -0.1F, -6.0F, 4.0F);
                pose.translate(k * 0.56F, -0.52F + press, -0.72F);
            }
        }
    }

    private static void pose(Kind kind, HumanoidModel<?> model, LivingEntity entity, HumanoidArm arm) {
        ModelPart part = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        float k = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
        float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        float p = progress(entity, entity.getUseItem(), partial);
        float t = used(entity, partial);
        switch (kind) {
            case PILLS -> {
                float lift = phase(p, 0.0F, 0.3F);
                float tip = phase(p, 0.72F, 0.95F);
                float shake = p > 0.3F && p < 0.74F ? 1.0F : 0.0F;
                part.xRot = Mth.lerp(lift, part.xRot, -1.8F) - 0.35F * tip;
                part.yRot = -k * 0.5F * lift;
                part.zRot = k * Mth.sin(t * 2.6F) * 0.12F * shake;
            }
            case INJECT -> {
                float raise = phase(p, 0.0F, 0.35F);
                float jab = phase(p, 0.52F, 0.6F);
                part.xRot = Mth.lerp(raise, part.xRot, -0.7F) + 0.95F * jab;
                part.yRot = -k * 0.45F * raise;
                part.zRot = k * 0.1F * raise;
            }
            case TEST -> {
                float raise = phase(p, 0.0F, 0.2F);
                float tap = (float) Math.pow(Math.max(0.0F, Mth.sin(t * 0.78F)), 6.0D);
                part.xRot = Mth.lerp(raise, part.xRot, -1.05F) + 0.08F * tap;
                part.yRot = -k * 0.35F * raise;
            }
            case SCRUB -> {
                float circle = t * 0.55F;
                part.xRot = -1.05F + Mth.sin(circle) * 0.22F;
                part.yRot = -k * (0.7F + Mth.cos(circle) * 0.22F);
                part.zRot = 0.0F;
            }
            case READ -> {
                float raise = Mth.clamp(t / 6.0F, 0.0F, 1.0F);
                part.xRot = Mth.lerp(raise, part.xRot, -1.45F);
                part.yRot = -k * 0.55F * raise;
            }
        }
    }
}
