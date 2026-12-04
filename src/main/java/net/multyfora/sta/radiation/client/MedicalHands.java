package net.multyfora.sta.radiation.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.multyfora.sta.radiation.DeconSoapItem;
import net.multyfora.sta.radiation.DiagnosticKitItem;
import net.multyfora.sta.radiation.MedicalMotion;
import net.multyfora.sta.radiation.TreatmentItem;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

public final class MedicalHands {

    private static final float DEG = Mth.DEG_TO_RAD;
    private static final float HELPER_DIP = 4.0F;
    private static final Quaternionf RIGHT_FRAME = frame(1);
    private static final Quaternionf LEFT_FRAME = frame(-1);

    private MedicalHands() {
    }

    private static Quaternionf frame(int side) {
        Matrix3f m = new Matrix3f(new Vector3f(0.0F, -side, 0.0F), new Vector3f(0.0F, 0.0F, -1.0F),
                new Vector3f(side, 0.0F, 0.0F));
        return new Quaternionf().setFromNormalized(m);
    }

    public static MedicalMotion motion(ItemStack stack) {
        if (stack.getItem() instanceof TreatmentItem treatment) {
            return MedicalMotion.of(treatment.kind());
        }
        if (stack.getItem() instanceof DiagnosticKitItem) {
            return MedicalMotion.ANALYZER;
        }
        if (stack.getItem() instanceof DeconSoapItem) {
            return MedicalMotion.SOAP;
        }
        return null;
    }

    public static float time(LivingEntity entity, ItemStack stack, float partial) {
        if (entity == null) {
            return -1.0F;
        }
        if (!entity.isUsingItem() || entity.getUseItem() != stack) {
            return -1.0F;
        }
        return Math.max(0.0F, entity.getTicksUsingItem() + partial);
    }

    private static InteractionHand activeHand(LivingEntity player) {
        if (player.isUsingItem() && motion(player.getUseItem()) != null) {
            return player.getUsedItemHand();
        }
        return null;
    }

    public static void onRenderHand(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || player.isScoping() || player.isInvisible()) {
            return;
        }
        InteractionHand hand = event.getHand();
        ItemStack stack = event.getItemStack();
        InteractionHand active = activeHand(player);
        float partial = event.getPartialTick();
        HumanoidArm arm = hand == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource buffer = event.getMultiBufferSource();
        int light = event.getPackedLight();

        if (active != null && hand != active) {
            ItemStack used = player.getItemInHand(active);
            MedicalMotion motion = motion(used);
            MedicalClips.Clip clip = MedicalClips.get(motion);
            if (clip.off().empty()) {
                return;
            }
            event.setCanceled(true);
            float t = time(player, used, partial);
            if (!stack.isEmpty()) {
                float dip = Mth.clamp(t / HELPER_DIP, 0.0F, 1.0F);
                if (dip < 1.0F) {
                    pose.pushPose();
                    int side = arm == HumanoidArm.RIGHT ? 1 : -1;
                    pose.translate(side * 0.56F, -0.52F - dip * dip * 0.7F, -0.72F);
                    mc.getEntityRenderDispatcher().getItemInHandRenderer().renderItem(player, stack,
                            side > 0 ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
                            side < 0, pose, buffer, light);
                    pose.popPose();
                }
            }
            float[] off = new float[6];
            clip.off().sample(t, off);
            pose.pushPose();
            hand(pose, arm, off);
            drawArm(pose, buffer, light, player, arm);
            MedicalProps.renderHelper(clip, t, pose, buffer, light, arm, used);
            pose.popPose();
            return;
        }

        MedicalMotion motion = motion(stack);
        if (motion == null) {
            return;
        }
        MedicalClips.Clip clip = MedicalClips.get(motion);
        if (clip.main().empty()) {
            return;
        }
        event.setCanceled(true);
        float t = hand == active ? time(player, stack, partial) : -1.0F;
        float[] main = new float[6];
        clip.main().sample(Math.max(t, 0.0F), main);
        pose.pushPose();
        if (t < 0.0F) {
            idle(pose, arm, event.getEquipProgress(), event.getSwingProgress());
        }
        hand(pose, arm, main);
        drawArm(pose, buffer, light, player, arm);
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        grip(pose, arm, clip.grip());
        pose.mulPose(Axis.ZP.rotationDegrees(side * clip.value("item_roll", Math.max(t, 0.0F))));
        mc.getEntityRenderDispatcher().getItemInHandRenderer().renderItem(player, stack,
                side > 0 ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
                side < 0, pose, buffer, light);
        pose.popPose();
        if (t >= 0.0F) {
            MedicalProps.renderFree(motion, clip, t, pose, buffer, light, arm, stack);
        }
    }

    public static void grip(PoseStack pose, HumanoidArm arm, float[] grip) {
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        pose.translate(side * grip[0], grip[1], grip[2]);
        pose.mulPose(Axis.YP.rotationDegrees(side * grip[4]));
        pose.mulPose(Axis.XP.rotationDegrees(grip[3]));
        pose.mulPose(Axis.ZP.rotationDegrees(side * grip[5]));
        pose.scale(grip[6], grip[6], grip[6]);
    }

    private static void idle(PoseStack pose, HumanoidArm arm, float equip, float swing) {
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        float root = Mth.sqrt(swing);
        pose.translate(side * -0.3F * Mth.sin(root * Mth.PI), 0.3F * Mth.sin(root * Mth.TWO_PI) - 0.6F * equip,
                -0.35F * Mth.sin(swing * Mth.PI));
        pose.mulPose(Axis.XP.rotationDegrees(-60.0F * Mth.sin(root * Mth.PI)));
    }

    public static void hand(PoseStack pose, HumanoidArm arm, float[] p) {
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        pose.translate(side * p[0], p[1], p[2]);
        pose.mulPose(Axis.YP.rotationDegrees(side * p[4]));
        pose.mulPose(Axis.XP.rotationDegrees(p[3]));
        pose.mulPose(Axis.ZP.rotationDegrees(side * p[5]));
    }

    private static void drawArm(PoseStack pose, MultiBufferSource buffer, int light, AbstractClientPlayer player,
            HumanoidArm arm) {
        PlayerRenderer renderer = (PlayerRenderer) Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player);
        boolean slim = player.getSkin().model() == PlayerSkin.Model.SLIM;
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        pose.pushPose();
        pose.mulPose(side > 0 ? RIGHT_FRAME : LEFT_FRAME);
        pose.translate(side * (slim ? 5.5F : 6.0F) / 16.0F, -10.0F / 16.0F, 0.0F);
        PlayerModel<AbstractClientPlayer> model = renderer.getModel();
        ModelPart limb = side > 0 ? model.rightArm : model.leftArm;
        ModelPart sleeve = side > 0 ? model.rightSleeve : model.leftSleeve;
        ResourceLocation skin = player.getSkin().texture();
        limb.resetPose();
        limb.visible = true;
        limb.render(pose, buffer.getBuffer(RenderType.entitySolid(skin)), light, OverlayTexture.NO_OVERLAY);
        sleeve.resetPose();
        sleeve.visible = player.isModelPartShown(side > 0 ? PlayerModelPart.RIGHT_SLEEVE : PlayerModelPart.LEFT_SLEEVE);
        sleeve.render(pose, buffer.getBuffer(RenderType.entityTranslucent(skin)), light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || !mc.options.getCameraType().isFirstPerson()) {
            return;
        }
        InteractionHand active = activeHand(player);
        if (active == null) {
            return;
        }
        ItemStack stack = player.getItemInHand(active);
        MedicalClips.Clip clip = MedicalClips.get(motion(stack));
        if (!clip.has("camera_pitch")) {
            return;
        }
        float t = time(player, stack, (float) event.getPartialTick());
        if (t >= 0.0F) {
            event.setPitch(event.getPitch() + clip.value("camera_pitch", t));
        }
    }

    public static void pose(HumanoidModel<?> model, LivingEntity entity, HumanoidArm arm) {
        ItemStack stack = entity.getItemInHand(entity.getUsedItemHand());
        MedicalMotion motion = motion(stack);
        if (motion == null) {
            return;
        }
        MedicalClips.Clip clip = MedicalClips.get(motion);
        float t = Math.max(0.0F, time(entity, stack, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false)));
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        ModelPart main = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        ModelPart off = arm == HumanoidArm.RIGHT ? model.leftArm : model.rightArm;
        limb(clip.thirdMain(), t, main, side);
        limb(clip.thirdOff(), t, off, -side);
        if (!clip.head().empty()) {
            model.head.xRot += clip.head().sample(t, 0) * DEG;
        }
    }

    private static void limb(MedicalClips.Track track, float t, ModelPart part, int side) {
        if (track.empty()) {
            return;
        }
        part.xRot = track.sample(t, 0) * DEG;
        part.yRot = side * track.sample(t, 1) * DEG;
        part.zRot = side * track.sample(t, 2) * DEG;
    }

    public static boolean posing(LivingEntity entity, InteractionHand hand) {
        return entity.isUsingItem() && entity.getUsedItemHand() == hand;
    }
}
