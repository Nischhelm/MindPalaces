package mindpalaces.mixin.vanilla;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mindpalaces.util.IMPTeleportState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityPlayer.class)
public abstract class EntityPlayerMixin {

    @WrapOperation(
            method = "onUpdate",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/EntityPlayer;wakeUpPlayer(ZZZ)V", ordinal =  1)
    )
    private void mindpalaces_teleportAfterWake(EntityPlayer player, boolean immediately, boolean updateWorldFlag, boolean setSpawn, Operation<Void> original){
        original.call(player, immediately, updateWorldFlag, setSpawn); //default behavior
        if(!(player instanceof EntityPlayerMP)) return;
        IMPTeleportState duckInterface = (IMPTeleportState) (((EntityPlayerMP) player).connection);
        if(duckInterface.mp$isPreparing())
            duckInterface.mp$setReady();
    }
}
