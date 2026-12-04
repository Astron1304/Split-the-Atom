package net.multyfora.sta.radiation;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;

public class DispersibleItem extends Item {

    public DispersibleItem(Properties properties) {
        super(properties);
    }

    @Override
    public void onDestroyed(ItemEntity entity, DamageSource source) {
        if (entity.level() instanceof ServerLevel level) {
            RadiationSpills.rupture(level, entity.position(), entity.getItem());
        }
    }
}
