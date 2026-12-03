package mindpalaces.mixin.comforts;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import mindpalaces.MindPalaces;
import net.minecraftforge.event.entity.player.PlayerSleepInBedEvent;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(targets = "c4.comforts.common.capability.CapabilityWellRested$EventHandler")
public abstract class CapabilityWellRestedMixin {
    @WrapMethod(method = "onPlayerSleep", remap = false)
    private void mindpalaces_alwaysAllowLeavingMP(PlayerSleepInBedEvent event, Operation<Void> original) {
        if (event.getEntityPlayer().dimension != MindPalaces.DIMENSION_ID)
            original.call(event);
    }
}
