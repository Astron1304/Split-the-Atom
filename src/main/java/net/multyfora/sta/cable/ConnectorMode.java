package net.multyfora.sta.cable;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;

public enum ConnectorMode implements INamedIconOptions {
    AUTO(AllIcons.I_SEND_AND_RECEIVE, "auto"),
    PULL(AllIcons.I_PRIORITY_HIGH, "pull"),
    PUSH(AllIcons.I_PRIORITY_LOW, "push");

    private final AllIcons icon;
    private final String key;

    ConnectorMode(AllIcons icon, String name) {
        this.icon = icon;
        this.key = "sta.cable.mode." + name;
    }

    @Override
    public AllIcons getIcon() {
        return icon;
    }

    @Override
    public String getTranslationKey() {
        return key;
    }
}
