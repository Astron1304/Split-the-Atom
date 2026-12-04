package net.multyfora.sta.radiation;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class RadiationReports {

    private RadiationReports() {
    }

    public static List<Component> status(ServerPlayer player, PlayerRadiation data) {
        List<Component> lines = new ArrayList<>();
        Physiology body = data.body;
        lines.add(Component.literal(player.getGameProfile().getName() + ": lifetime " + RadiationFormat.dose(data.lifetime)
                + ", skin " + RadiationFormat.dose(data.skinDose) + ", rate " + RadiationFormat.rate(data.doseRate)
                + ", ambient " + RadiationFormat.rate(data.ambientRate)));
        lines.add(Component.literal("external " + RadiationFormat.amount(data.external) + ", internal "
                + RadiationFormat.amount(data.internal) + ", radioiodine " + RadiationFormat.amount(data.radioiodine)
                + ", phase " + data.phase + ", sensitivity " + RadiationFormat.amount(body.sensitivity)));
        lines.add(Component.literal("stem " + RadiationFormat.amount(body.stem) + ", neutrophils "
                + RadiationFormat.amount(body.neutrophils) + ", platelets " + RadiationFormat.amount(body.platelets)
                + ", lymphocytes " + RadiationFormat.amount(body.lymphocytes) + ", gut "
                + RadiationFormat.amount(body.mucosa) + ", skin " + RadiationFormat.amount(body.epidermis)));
        lines.add(Component.literal("acute " + RadiationFormat.dose(body.acute) + ", nausea "
                + RadiationFormat.amount(data.nauseaFelt()) + ", sepsis " + RadiationFormat.amount(body.sepsis)
                + ", vascular " + RadiationFormat.amount(body.vascular) + ", failure "
                + RadiationFormat.amount(body.failure) + ", cancer stage " + data.cancerStage));
        lines.add(Component.literal("stimulant " + RadiationFormat.amount(data.support / RadiationConfig.bioDayTicks())
                + " d (strength " + RadiationFormat.amount(data.stimulantStrength() * 100.0D) + "%), antibiotics "
                + RadiationFormat.amount(data.antibiotic / RadiationConfig.bioDayTicks()) + " d, antiemetic "
                + RadiationFormat.amount(data.antiemetic / RadiationConfig.bioDayTicks()) + " d, chelation "
                + RadiationFormat.amount(data.chelation / RadiationConfig.bioDayTicks()) + " d, iodine "
                + RadiationFormat.amount(data.iodine / RadiationConfig.bioDayTicks()) + " d"));
        return lines;
    }
}
