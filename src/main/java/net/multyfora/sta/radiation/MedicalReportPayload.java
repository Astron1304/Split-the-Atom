package net.multyfora.sta.radiation;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record MedicalReportPayload(CompoundTag report) implements CustomPacketPayload {

    public static final Type<MedicalReportPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "medical_report"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MedicalReportPayload> STREAM_CODEC =
            ByteBufCodecs.COMPOUND_TAG.map(MedicalReportPayload::new, MedicalReportPayload::report).cast();

    public static MedicalReportPayload of(PlayerRadiation data, String patient) {
        Physiology body = data.body;
        double day = RadiationConfig.bioDayTicks();
        CompoundTag tag = new CompoundTag();
        tag.putString("Patient", patient);
        tag.putFloat("Neutrophils", (float) body.neutrophils);
        tag.putFloat("Platelets", (float) body.platelets);
        tag.putFloat("Lymphocytes", (float) body.lymphocytes);
        tag.putFloat("Mucosa", (float) body.mucosa);
        tag.putFloat("Epidermis", (float) body.epidermis);
        tag.putFloat("Fever", (float) body.fever());
        tag.putFloat("Failure", (float) body.failure);
        tag.putFloat("Nausea", (float) data.nauseaFelt());
        tag.putFloat("Vascular", (float) body.vascular);
        tag.putFloat("Lifetime", (float) data.lifetime);
        tag.putFloat("SkinDose", (float) data.skinDose);
        tag.putFloat("DayDose", (float) data.recentDose(PlayerRadiation.HISTORY_HOURS));
        tag.putFloat("DoseRate", (float) data.doseRate);
        tag.putFloat("External", (float) data.external);
        tag.putFloat("Internal", (float) data.internal);
        tag.putFloat("Radioiodine", (float) data.radioiodine);
        tag.putInt("Skin", body.skinLevel());
        tag.putInt("Cancer", data.cancerStage);
        tag.putInt("Phase", data.phase.ordinal());
        tag.putFloat("Stimulant", (float) (data.support / day));
        tag.putFloat("StimulantStrength", (float) data.stimulantStrength());
        tag.putFloat("Antibiotic", (float) (data.antibiotic / day));
        tag.putFloat("Antiemetic", (float) (data.antiemetic / day));
        tag.putFloat("Chelation", (float) (data.chelation / day));
        tag.putFloat("Iodine", (float) (data.iodine / day));
        tag.putByteArray("Samples", data.samples.clone());
        tag.putInt("SampleCount", data.sampleCount);
        return new MedicalReportPayload(tag);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
