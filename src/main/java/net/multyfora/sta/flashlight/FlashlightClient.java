package net.multyfora.sta.flashlight;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.item.render.CustomRenderedItemModel;
import com.simibubi.create.foundation.item.render.CustomRenderedItemModelRenderer;
import com.simibubi.create.foundation.item.render.CustomRenderedItems;
import com.simibubi.create.foundation.item.render.PartialItemModelRenderer;
import com.simibubi.create.foundation.item.render.SimpleCustomRenderer;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;

import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.StaSounds;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.common.NeoForge;

public final class FlashlightClient {

    private static final PartialModel BODY = part("body");
    private static final PartialModel HANDLE = part("handle");
    private static final PartialModel LENS = part("lens");
    private static final Vector3f HINGE = new Vector3f(8.0F, 5.62388F, 7.18268F).div(16.0F).sub(0.5F, 0.5F, 0.5F);
    private static final float SQUEEZE_DEGREES = 15.0F;
    private static final float PRESS_SHARE = 0.35F;
    private static final float POSE_TICKS = 4.0F;
    private static final Vector3f POSE_OFFSET = new Vector3f(-0.25F, 0.35F, 0.0F);
    private static final float PRESS_DIP = 0.02F;
    private static final float PRESS_ROLL = 3.0F;
    private static final Quaternionf POSE_RIGHT = crankPose();
    private static final Quaternionf POSE_LEFT = new Quaternionf(POSE_RIGHT.x, -POSE_RIGHT.y, -POSE_RIGHT.z,
            POSE_RIGHT.w);
    private static final float CRANK_VOLUME = 0.6F;
    private static float pose;
    private static float previousPose;
    private static HumanoidArm poseArm = HumanoidArm.RIGHT;
    private static long lastCrankSound = -CrankFlashlightItem.CRANK_TICKS;

    private FlashlightClient() {
    }

    private static PartialModel part(String name) {
        return PartialModel.of(
                ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "item/crank_flashlight_" + name));
    }

    private static Quaternionf crankPose() {
        Vector3f front = new Vector3f(-0.25F, 0.8F, 0.55F).normalize();
        Vector3f body = new Vector3f(1.6F, 0.5F, -1.0F);
        body.sub(new Vector3f(front).mul(body.dot(front))).normalize();
        Vector3f side = new Vector3f(front).cross(body);
        return new Quaternionf().setFromNormalized(new Matrix3f(side, body, new Vector3f(front).negate()));
    }

    public static void registerClientHooks(IEventBus modEventBus) {
        modEventBus.addListener(FlashlightClient::onRegisterClientExtensions);
        NeoForge.EVENT_BUS.addListener(FlashlightClient::onClientTick);
    }

    private static void onRegisterClientExtensions(RegisterClientExtensionsEvent event) {
        CustomRenderedItems.register(FlashlightRegistry.CRANK_FLASHLIGHT.get());
        event.registerItem(new Extensions(), FlashlightRegistry.CRANK_FLASHLIGHT.get());
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        LocalPlayer player = Minecraft.getInstance().player;
        previousPose = pose;
        if (player == null) {
            pose = 0.0F;
            return;
        }
        boolean cranking = CrankFlashlightItem.cranking(player);
        if (cranking) {
            poseArm = player.getUsedItemHand() == InteractionHand.MAIN_HAND ? player.getMainArm()
                    : player.getMainArm().getOpposite();
            playCrank(player);
        }
        pose = Mth.clamp(pose + (cranking ? 1.0F : -1.0F) / POSE_TICKS, 0.0F, 1.0F);
    }

    private static void playCrank(LocalPlayer player) {
        long now = player.level().getGameTime();
        if ((player.getTicksUsingItem() - 1) % CrankFlashlightItem.CRANK_TICKS != 0
                || (now >= lastCrankSound && now - lastCrankSound < CrankFlashlightItem.CRANK_TICKS)) {
            return;
        }
        lastCrankSound = now;
        boolean full = CrankFlashlightItem.charge(player.getUseItem()) >= CrankFlashlightItem.MAX_CHARGE;
        float pitch = (full ? 0.85F : 0.95F) + player.getRandom().nextFloat() * 0.1F;
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(
                StaSounds.FLASHLIGHT_CRANK.get().getLocation(), SoundSource.PLAYERS, CRANK_VOLUME, pitch,
                SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, 0.0, 0.0, 0.0, true));
    }

    private static boolean applyHandTransform(PoseStack poseStack, LocalPlayer player, HumanoidArm arm,
            ItemStack stack, float partialTick, float equipProcess, float swingProcess) {
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        poseStack.translate(side * 0.56F, -0.52F + equipProcess * -0.6F, -0.72F);
        float blend = arm == poseArm ? ease(Mth.lerp(partialTick, previousPose, pose)) : 0.0F;
        if (blend <= 0.0F) {
            if (!CrankFlashlightItem.cranking(player)) {
                swing(poseStack, side, swingProcess);
            }
            return true;
        }
        float press = squeeze(player, stack, partialTick) * blend;
        poseStack.translate(side * POSE_OFFSET.x * blend, POSE_OFFSET.y * blend - PRESS_DIP * press,
                POSE_OFFSET.z * blend);
        poseStack.mulPose(new Quaternionf().slerp(side > 0 ? POSE_RIGHT : POSE_LEFT, blend));
        poseStack.mulPose(Axis.ZP.rotationDegrees(side * PRESS_ROLL * press));
        return true;
    }

    private static void swing(PoseStack poseStack, int side, float swingProcess) {
        float lift = Mth.sin(swingProcess * swingProcess * Mth.PI);
        poseStack.mulPose(Axis.YP.rotationDegrees(side * (45.0F + lift * -20.0F)));
        float arc = Mth.sin(Mth.sqrt(swingProcess) * Mth.PI);
        poseStack.mulPose(Axis.ZP.rotationDegrees(side * arc * -20.0F));
        poseStack.mulPose(Axis.XP.rotationDegrees(arc * -80.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(side * -45.0F));
    }

    private static float ease(float t) {
        return t * t * (3.0F - 2.0F * t);
    }

    private static float squeeze(Player player, ItemStack stack, float partialTick) {
        if (!CrankFlashlightItem.cranking(player) || (player.getMainHandItem() != stack && player.getOffhandItem() != stack)) {
            return 0.0F;
        }
        float cycle = (player.getTicksUsingItem() + partialTick) % CrankFlashlightItem.CRANK_TICKS
                / CrankFlashlightItem.CRANK_TICKS;
        return cycle < PRESS_SHARE ? ease(cycle / PRESS_SHARE) : 1.0F - ease((cycle - PRESS_SHARE) / (1.0F - PRESS_SHARE));
    }

    private static Player holder(ItemStack stack) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return null;
        }
        for (Player player : minecraft.level.players()) {
            if (player.getMainHandItem() == stack || player.getOffhandItem() == stack) {
                return player;
            }
        }
        return null;
    }

    private static float handleSqueeze(ItemStack stack) {
        Player player = holder(stack);
        return player == null ? 0.0F
                : squeeze(player, stack, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
    }

    private static final class Extensions extends SimpleCustomRenderer {

        private Extensions() {
            super(new Renderer());
        }

        @Override
        public boolean applyForgeHandTransform(PoseStack poseStack, LocalPlayer player, HumanoidArm arm,
                ItemStack itemInHand, float partialTick, float equipProcess, float swingProcess) {
            return applyHandTransform(poseStack, player, arm, itemInHand, partialTick, equipProcess, swingProcess);
        }
    }

    private static final class Renderer extends CustomRenderedItemModelRenderer {

        @Override
        protected void render(ItemStack stack, CustomRenderedItemModel model, PartialItemModelRenderer renderer,
                ItemDisplayContext transformType, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
            renderer.render(BODY.get(), light);

            ms.pushPose();
            ms.translate(HINGE.x, HINGE.y, HINGE.z);
            ms.mulPose(Axis.XP.rotationDegrees(-SQUEEZE_DEGREES * handleSqueeze(stack)));
            ms.translate(-HINGE.x, -HINGE.y, -HINGE.z);
            renderer.render(HANDLE.get(), light);
            ms.popPose();

            Player player = holder(stack);
            int brightness = CrankFlashlightItem.brightness(stack);
            if (brightness > 0 && (player == null || !CrankFlashlightItem.cranking(player))) {
                renderer.render(LENS.get(), LightTexture.pack(Math.max(LightTexture.block(light), brightness),
                        LightTexture.sky(light)));
            }
        }
    }
}
