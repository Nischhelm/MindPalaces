package mindpalaces.mindpalace;

import mindpalaces.MindPalaces;
import mindpalaces.content.PotionSleepParalysis;
import mindpalaces.handler.ConfigHandler;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.storage.WorldSavedData;

import javax.annotation.Nonnull;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class MindPalaceData extends WorldSavedData {
    private static final String KEY = "mindpalaces";
    private static MindPalaceData clientCache = null;

    private final Map<UUID, MindPalace> mindPalaces = new HashMap<>();
    public static boolean isLoading = false;

    public MindPalaceData(String dataName) {
        super(dataName);
    }

    public static MindPalaceData get(){
        World world = MindPalaces.getOverworld();

        if(world.isRemote){ //should never happen but protection against other mods
            if(clientCache == null) clientCache = new MindPalaceData(KEY);
            return clientCache;
        }

        MindPalaceData instance = (MindPalaceData) world.loadData(MindPalaceData.class, KEY);

        if (instance == null) {
            instance = new MindPalaceData(KEY);
            world.setData(KEY, instance);
        }

        return instance;
    }

    public void setMindPalace(EntityPlayer player, MindPalace mindPalace){
        mindPalaces.put(player.getUniqueID(), mindPalace);
        this.markDirty();
    }

    public MindPalace createMindPalace(){
        int xPos = (ConfigHandler.sizeX + 1) * (ConfigHandler.sizeX + 1);
        int zPos = (ConfigHandler.sizeZ + 6) * (ConfigHandler.mpIsShared ? 1 : mindPalaces.size());
        return new MindPalace(new BlockPos(xPos, 1, zPos), ConfigHandler.sizeX, ConfigHandler.sizeY, ConfigHandler.sizeZ);
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        isLoading = true;
        if(!nbt.hasKey(DataKeys.LIST)) return;
        try {
            nbt.getTagList(DataKeys.LIST, 10).forEach(tags ->
                    mindPalaces.put(
                            UUID.fromString(((NBTTagCompound) tags).getString(DataKeys.UUID)),
                            MindPalace.createFromNBT(((NBTTagCompound) tags).getCompoundTag(DataKeys.MP))
                    )
            );
        } catch (Exception e){
            MindPalaces.LOGGER.info("Crashed while trying to read Mind Palace data - some might be corrupted");
            e.printStackTrace(System.out);
        }
        isLoading = false;
    }

    @Override
    @Nonnull
    public NBTTagCompound writeToNBT(NBTTagCompound compound) {
        NBTTagList list = new NBTTagList();
        mindPalaces.forEach((uuid, mp) -> {
            NBTTagCompound tags = new NBTTagCompound();
            tags.setString(DataKeys.UUID, uuid.toString());
            tags.setTag(DataKeys.MP, mp.writeToNBT());
            list.appendTag(tags);
        });
        compound.setTag(DataKeys.LIST, list);
        return compound;
    }

    @Nonnull
    public MindPalace getForPlayer(EntityPlayer player){
        MindPalace mp = mindPalaces.get(player.getUniqueID());
        if(mp == null) {
            mp = this.createMindPalace();
            MindPalaces.LOGGER.info("Creating Mind Palace #{} for {} with uuid {}", mindPalaces.size(), player.getName(), player.getUniqueID().toString());
            this.setMindPalace(player, mp);
        }
        return mp;
    }

    public void clear() {
        mindPalaces.clear();
    }

    public Collection<MindPalace> getAll(){
        return mindPalaces.values();
    }

    public MindPalace prepareToTravel(EntityPlayer player, int originalDimension){
        if(player.world.isRemote) return null;

        MindPalace mp = getForPlayer(player);
        mp.generateMindPalace();
        mp.setOriginalPosition(originalDimension, player.getPosition());
        mp.resetTick(player.world.getWorldTime());
        player.addPotionEffect(new PotionEffect(PotionSleepParalysis.INSTANCE, ConfigHandler.maxStayTicks));

        return mp;
    }
}
