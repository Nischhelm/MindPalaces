package mindpalaces.mixin.vanilla;

import mindpalaces.MindPalaces;
import mindpalaces.handler.MPTeleporter;
import mindpalaces.util.IMPTeleportState;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(NetHandlerPlayServer.class)
public abstract class NetHandlerPlayServerMixin implements IMPTeleportState {
    @Unique private TPState mp$playerTpState = TPState.IDLE;
    @Unique private int mp$targetDimension = 0;

    @Shadow public EntityPlayerMP player;
    @Shadow private double firstGoodX;
    @Shadow private double firstGoodY;
    @Shadow private double firstGoodZ;

    @Override
    public void mp$setDimensionToTPTo(int targetDimension){
        if(this.mp$playerTpState != TPState.IDLE)
            MindPalaces.LOGGER.warn("Mind palace tp state of {} switched unexpectedly from {} to PREPARE in dim{}", this.player.getName(), this.mp$playerTpState, this.player.dimension);
        this.mp$playerTpState = TPState.PREPARE;
        this.mp$targetDimension = targetDimension;
    }

    @Override
    public boolean mp$isPreparing(){
        return mp$playerTpState == TPState.PREPARE;
    }

    @Override
    public void mp$setReady(){
        if(this.mp$playerTpState != TPState.PREPARE)
            MindPalaces.LOGGER.warn("Mind palace tp state of {} switched unexpectedly from {} to READY in dim{}", this.player.getName(), this.mp$playerTpState, this.player.dimension);
        mp$playerTpState = TPState.READY;
    }

    @Override
    public void mp$setGoodPosition(double posX, double posY, double posZ) {
        this.firstGoodX = posX;
        this.firstGoodY = posY;
        this.firstGoodZ = posZ;
    }

    @Inject(
            method = "update",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/EntityPlayerMP;setPositionAndRotation(DDDFF)V", shift = At.Shift.AFTER)
    )
    private void mindpalaces_skipSetPositionDuringMPTeleport(CallbackInfo ci) {
        if(this.mp$playerTpState == TPState.READY) {
            this.mp$playerTpState = TPState.IDLE;
            MPTeleporter.TeleportHandler.teleportToDimension(this.player, this.mp$targetDimension);
        }
    }
}