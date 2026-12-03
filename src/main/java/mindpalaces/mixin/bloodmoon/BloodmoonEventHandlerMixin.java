package mindpalaces.mixin.bloodmoon;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import lumien.bloodmoon.handler.BloodmoonEventHandler;
import mindpalaces.MindPalaces;
import net.minecraftforge.event.entity.player.PlayerSleepInBedEvent;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(BloodmoonEventHandler.class)
public abstract class BloodmoonEventHandlerMixin {
    @WrapMethod(method = "sleepInBed", remap = false)
    private void mindpalaces_alwaysAllowLeavingMP(PlayerSleepInBedEvent event, Operation<Void> original) {
        if (event.getEntityPlayer().dimension != MindPalaces.DIMENSION_ID)
            original.call(event);
    }
}
