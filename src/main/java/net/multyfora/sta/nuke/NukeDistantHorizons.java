package net.multyfora.sta.nuke;

import javax.annotation.Nullable;

import org.joml.Matrix4f;

import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.enums.config.EDhApiDepthDirection;
import com.seibel.distanthorizons.api.enums.config.EDhApiDepthRange;
import com.seibel.distanthorizons.api.interfaces.render.IDhApiRenderProxy;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.DhApiBeforeRenderEvent;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiCancelableEventParam;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiRenderParam;
import com.seibel.distanthorizons.api.objects.DhApiResult;

import net.multyfora.sta.SplittheAtom;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
final class NukeDistantHorizons {

    private static final Matrix4f PROJECTION = new Matrix4f();
    private static long renderedFrame = Long.MIN_VALUE;

    private NukeDistantHorizons() {
    }

    static void register() {
        DhApi.events.bind(DhApiBeforeRenderEvent.class, new DhApiBeforeRenderEvent() {
            @Override
            public void beforeRender(DhApiCancelableEventParam<DhApiRenderParam> event) {
                PROJECTION.set(event.value.dhProjectionMatrix.getValuesAsArray()).transpose();
                renderedFrame = NukeLodDepth.frame();
            }
        });
    }

    @Nullable
    static NukeLodDepth.Source depth() {
        IDhApiRenderProxy proxy = DhApi.Delayed.renderProxy;
        if (proxy == null || renderedFrame != NukeLodDepth.frame()) {
            return null;
        }
        try {
            DhApiResult<Integer> texture = proxy.getDhDepthTextureId();
            if (texture == null || !texture.success || texture.payload == null || texture.payload == 0) {
                return null;
            }
            boolean zeroToOne = proxy.getDepthRange() == EDhApiDepthRange.ZERO_TO_POS_ONE;
            EDhApiDepthDirection direction = proxy.getDepthDirection();
            return new NukeLodDepth.Source(texture.payload, new Matrix4f(PROJECTION).invert(),
                    zeroToOne ? 1.0F : 2.0F, zeroToOne ? 0.0F : -1.0F, direction.farDepth);
        } catch (RuntimeException | LinkageError e) {
            SplittheAtom.LOGGER.warn("Could not read Distant Horizons' depth, LODs will not hide detonations", e);
            NukeLodDepth.disableDistantHorizons();
            return null;
        }
    }
}
