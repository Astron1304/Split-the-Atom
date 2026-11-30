package net.multyfora.sta.radiation.client;

import java.util.HashMap;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.item.render.CustomRenderedItemModel;
import com.simibubi.create.foundation.item.render.CustomRenderedItemModelRenderer;
import com.simibubi.create.foundation.item.render.CustomRenderedItems;
import com.simibubi.create.foundation.item.render.PartialItemModelRenderer;
import com.simibubi.create.foundation.item.render.SimpleCustomRenderer;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;

import org.joml.Vector3f;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.radiation.MedicalMotion;
import net.multyfora.sta.radiation.RadiationRegistry;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

public final class MedicalProps {

    private static final float PX = 1.0F / 16.0F;
    private static final float[][] KI_SLOTS = {{5.5F, 10.5F}, {10.5F, 10.5F}, {5.5F, 7.0F}, {10.5F, 7.0F},
            {5.5F, 3.5F}, {10.5F, 3.5F}};
    private static final float[][] STRIP_SLOTS = {{5.0F, 8.0F}, {11.0F, 8.0F}};
    private static final float POCKET_DEPTH = 0.75F;
    private static final float MOUTH = 5.0F;
    private static final Map<Item, Parts> PARTS = new HashMap<>();

    private MedicalProps() {
    }

    private record Parts(String name, PartialModel icon, Map<String, PartialModel> parts) {

        PartialModel get(String part) {
            return parts.get(part);
        }
    }

    private static Parts parts(String name, String... names) {
        Map<String, PartialModel> map = new HashMap<>();
        for (String part : names) {
            map.put(part, PartialModel.of(ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID,
                    "item/medical/" + name + "_" + part)));
        }
        return new Parts(name, PartialModel.of(ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID,
                "item/" + name + "_icon")), map);
    }

    private static final Parts PRUSSIAN_BLUE = parts("prussian_blue", "body", "cap", "pill");
    private static final Parts ANTIEMETIC = parts("antiemetic", "body", "cap", "pill");
    private static final Parts IODIDE = parts("potassium_iodide", "card", "pocket", "pocket_crushed", "torn", "pill");
    private static final Parts ANTIBIOTICS = parts("antibiotics", "card", "pocket", "pocket_crushed", "torn", "pill");
    private static final Parts SYRINGE = parts("marrow_stimulant", "barrel", "liquid", "plunger", "needle", "cap",
            "guard", "bead");
    private static final Parts ANALYZER = parts("diagnostic_kit", "body", "screen", "bar", "result", "sample", "drop",
            "lancet");
    private static final Parts SOAP = parts("decontamination_soap", "bar", "foam");

    public static void init() {
    }

    public static void register(RegisterClientExtensionsEvent event) {
        bind(RadiationRegistry.PRUSSIAN_BLUE.get(), PRUSSIAN_BLUE);
        bind(RadiationRegistry.ANTIEMETIC.get(), ANTIEMETIC);
        bind(RadiationRegistry.POTASSIUM_IODIDE.get(), IODIDE);
        bind(RadiationRegistry.ANTIBIOTICS.get(), ANTIBIOTICS);
        bind(RadiationRegistry.MARROW_STIMULANT.get(), SYRINGE);
        bind(RadiationRegistry.DIAGNOSTIC_KIT.get(), ANALYZER);
        bind(RadiationRegistry.DECON_SOAP.get(), SOAP);
        Item[] items = PARTS.keySet().toArray(new Item[0]);
        for (Item item : items) {
            CustomRenderedItems.register(item);
        }
        event.registerItem(new Extensions(), items);
    }

    private static void bind(Item item, Parts parts) {
        PARTS.put(item, parts);
    }

    private static Player holder(ItemStack stack) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return null;
        }
        for (Player player : mc.level.players()) {
            if (player.getMainHandItem() == stack || player.getOffhandItem() == stack) {
                return player;
            }
        }
        return null;
    }

    private static void draw(PartialModel part, PoseStack pose, MultiBufferSource buffer, int light) {
        BakedModel model = part.get();
        pose.pushPose();
        pose.translate(-0.5F, -0.5F, -0.5F);
        VertexConsumer consumer = buffer.getBuffer(Sheets.translucentCullBlockSheet());
        Minecraft.getInstance().getItemRenderer().renderModelLists(model, ItemStack.EMPTY, light,
                OverlayTexture.NO_OVERLAY, pose, consumer);
        pose.popPose();
    }

    private static void render(Parts parts, MedicalMotion motion, MedicalClips.Clip clip, float t, ItemStack stack,
            PoseStack ms, MultiBufferSource buffer, int light) {
        switch (motion) {
            case BOTTLE -> {
                draw(parts.get("body"), ms, buffer, light);
                if (clip.value("cap_on", t) > 0.5F) {
                    ms.pushPose();
                    ms.translate(0.0F, clip.value("cap_lift", t) * PX, 0.0F);
                    ms.mulPose(Axis.YP.rotationDegrees(clip.value("cap_twist", t)));
                    draw(parts.get("cap"), ms, buffer, light);
                    ms.popPose();
                }
            }
            case BLISTER -> {
                boolean strip = parts == ANTIBIOTICS;
                float[][] slots = strip ? STRIP_SLOTS : KI_SLOTS;
                int popped = strip ? 0 : 4;
                float press = clip.value("press", t);
                float out = clip.value("pill_out", t);
                draw(parts.get("card"), ms, buffer, light);
                for (int i = 0; i < slots.length; i++) {
                    ms.pushPose();
                    ms.translate((slots[i][0] - 8.0F) * PX, (slots[i][1] - 8.0F) * PX, 0.0F);
                    if (i == popped && press >= 0.999F) {
                        draw(parts.get("pocket_crushed"), ms, buffer, light);
                        draw(parts.get("torn"), ms, buffer, light);
                    } else {
                        ms.pushPose();
                        if (i == popped && press > 0.0F) {
                            ms.translate(0.0F, 0.0F, 0.25F * PX);
                            ms.scale(1.0F, 1.0F, 1.0F - 0.65F * press);
                            ms.translate(0.0F, 0.0F, -0.25F * PX);
                        }
                        draw(parts.get("pocket"), ms, buffer, light);
                        ms.popPose();
                    }
                    boolean present = i != popped || out < 0.999F && clip.value("pill_hand", t) < 0.5F;
                    if (present) {
                        float depth = i == popped ? POCKET_DEPTH - out * 2.2F - 0.4F * press : POCKET_DEPTH;
                        ms.translate(0.0F, 0.0F, depth * PX);
                        draw(parts.get("pill"), ms, buffer, light);
                    }
                    ms.popPose();
                }
            }
            case SYRINGE -> {
                float plunger = clip.value("plunger", t);
                float travel = 6.0F * plunger;
                draw(parts.get("barrel"), ms, buffer, light);
                draw(parts.get("needle"), ms, buffer, light);
                float fill = Math.max(0.02F, (6.5F - travel) / 6.5F);
                ms.pushPose();
                ms.translate(0.0F, (4.2F - 8.0F) * PX, 0.0F);
                ms.scale(1.0F, fill, 1.0F);
                ms.translate(0.0F, -(4.2F - 8.0F) * PX, 0.0F);
                draw(parts.get("liquid"), ms, buffer, light);
                ms.popPose();
                ms.pushPose();
                ms.translate(0.0F, -travel * PX, 0.0F);
                draw(parts.get("plunger"), ms, buffer, light);
                ms.popPose();
                if (clip.value("cap_on", t) > 0.5F) {
                    ms.pushPose();
                    ms.translate(0.0F, -clip.value("cap_pull", t) * PX, 0.0F);
                    draw(parts.get("cap"), ms, buffer, light);
                    ms.popPose();
                }
                if (clip.value("bead", t) > 0.5F) {
                    draw(parts.get("bead"), ms, buffer, light);
                }
                ms.pushPose();
                ms.translate(0.0F, -5.0F * clip.value("guard", t) * PX, 0.0F);
                draw(parts.get("guard"), ms, buffer, light);
                ms.popPose();
            }
            case ANALYZER -> {
                draw(parts.get("body"), ms, buffer, light);
                float lancet = clip.value("lancet", t);
                if (lancet > 0.02F) {
                    ms.pushPose();
                    ms.translate(0.0F, (lancet - 1.0F) * 0.5F * PX, 0.0F);
                    draw(parts.get("lancet"), ms, buffer, light);
                    ms.popPose();
                }
                if (clip.value("sample", t) > 0.5F) {
                    draw(parts.get("sample"), ms, buffer, light);
                }
                if (clip.value("screen", t) > 0.5F) {
                    int lit = LightTexture.FULL_BRIGHT;
                    draw(parts.get("screen"), ms, buffer, lit);
                    if (clip.value("result", t) > 0.5F) {
                        draw(parts.get("result"), ms, buffer, lit);
                    } else {
                        int bars = Mth.floor(clip.value("bars", t));
                        for (int i = 0; i < Math.min(bars, 5); i++) {
                            ms.pushPose();
                            ms.translate(i * 0.75F * PX, 0.0F, 0.0F);
                            draw(parts.get("bar"), ms, buffer, lit);
                            ms.popPose();
                        }
                    }
                }
            }
            case SOAP -> {
                float wear = stack.isDamageableItem() && stack.getMaxDamage() > 0
                        ? (float) stack.getDamageValue() / stack.getMaxDamage() : 0.0F;
                float size = 1.0F - 0.45F * wear;
                ms.pushPose();
                ms.translate(0.0F, (6.5F - 8.0F) * PX, 0.0F);
                ms.scale(size, size, size);
                ms.translate(0.0F, -(6.5F - 8.0F) * PX, 0.0F);
                draw(parts.get("bar"), ms, buffer, light);
                float lather = clip.value("lather", t);
                if (lather > 0.05F) {
                    ms.translate(0.0F, (9.5F - 8.0F) * PX, 0.0F);
                    ms.scale(lather, lather, lather);
                    ms.translate(0.0F, -(9.5F - 8.0F) * PX, 0.0F);
                    draw(parts.get("foam"), ms, buffer, light);
                }
                ms.popPose();
            }
        }
    }

    public static void renderHelper(MedicalClips.Clip clip, float t, PoseStack pose, MultiBufferSource buffer,
            int light, HumanoidArm arm, ItemStack used) {
        Parts parts = PARTS.get(used.getItem());
        if (parts == null) {
            return;
        }
        for (Map.Entry<String, float[]> entry : clip.attach().entrySet()) {
            String name = entry.getKey();
            float amount = clip.value(name + "_hand", t);
            PartialModel part = parts.get(name);
            if (amount <= 0.5F || part == null) {
                continue;
            }
            pose.pushPose();
            MedicalHands.grip(pose, arm, entry.getValue());
            if (name.equals("foam")) {
                pose.scale(amount - 0.5F, amount - 0.5F, amount - 0.5F);
            }
            draw(part, pose, buffer, light);
            pose.popPose();
        }
    }

    public static void renderFree(MedicalMotion motion, MedicalClips.Clip clip, float t, PoseStack pose,
            MultiBufferSource buffer, int light, HumanoidArm arm, ItemStack stack) {
        float fall = clip.value("pill_fall", t);
        float[] catcher = clip.attach().get("pill");
        Parts parts = PARTS.get(stack.getItem());
        if (motion != MedicalMotion.BOTTLE || fall <= 0.0F || fall >= 1.0F || catcher == null || parts == null) {
            return;
        }
        float[] main = new float[6];
        float[] off = new float[6];
        clip.main().sample(t, main);
        clip.off().sample(t, off);
        Vector3f from = point(pose, arm, main, clip.grip(), new Vector3f(0.0F, MOUTH * PX, 0.0F));
        Vector3f to = point(pose, arm.getOpposite(), off, catcher, new Vector3f());
        float u = fall;
        Vector3f at = new Vector3f(Mth.lerp(u, from.x, to.x), Mth.lerp(u * u, from.y, to.y), Mth.lerp(u, from.z, to.z));
        pose.pushPose();
        pose.last().pose().setTranslation(at);
        float scale = clip.grip()[6];
        pose.scale(scale, scale, scale);
        pose.mulPose(Axis.ZP.rotationDegrees(u * 300.0F));
        draw(parts.get("pill"), pose, buffer, light);
        pose.popPose();
    }

    private static Vector3f point(PoseStack base, HumanoidArm arm, float[] hand, float[] grip, Vector3f local) {
        base.pushPose();
        MedicalHands.hand(base, arm, hand);
        MedicalHands.grip(base, arm, grip);
        Vector3f out = base.last().pose().transformPosition(local, new Vector3f());
        base.popPose();
        return out;
    }

    private static final class Extensions extends SimpleCustomRenderer {

        private Extensions() {
            super(new Renderer());
        }

        @Override
        public HumanoidModel.ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
            return MedicalHands.posing(entity, hand) ? UseAnimations.MEDICAL_POSE.getValue() : null;
        }
    }

    private static final class Renderer extends CustomRenderedItemModelRenderer {

        @Override
        protected void render(ItemStack stack, CustomRenderedItemModel model, PartialItemModelRenderer renderer,
                ItemDisplayContext transformType, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
            Parts parts = PARTS.get(stack.getItem());
            MedicalMotion motion = MedicalHands.motion(stack);
            if (parts == null || motion == null) {
                return;
            }
            if (transformType == ItemDisplayContext.GUI || transformType == ItemDisplayContext.FIXED) {
                renderer.render(parts.icon().get(), light);
                return;
            }
            float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
            float t = Math.max(0.0F, MedicalHands.time(holder(stack), stack, partial));
            MedicalProps.render(parts, motion, MedicalClips.get(motion), t, stack, ms, buffer, light);
        }
    }
}
