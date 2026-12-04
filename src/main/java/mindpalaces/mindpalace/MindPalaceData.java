package mindpalaces.mindpalace;

import mindpalaces.MindPalaces;
import mindpalaces.Tags;
import mindpalaces.content.PotionSleepParalysis;
import mindpalaces.handler.ConfigHandler;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.fml.common.FMLCommonHandler;

import javax.annotation.Nonnull;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class MindPalaceData extends WorldSavedData {
    private static final String KEY = "mindpalaces";
    private static MindPalaceData clientCache = null;

    private final Map<UUID, MindPalace> mindPalaces = new HashMap<>();
    private final Map<UUID, UUID> dreamingAt = new HashMap<>(); // guest UUID -> host UUID
    private final Map<UUID, UUID> pendingInvitations = new HashMap<>(); // guest UUID -> host UUID
    public static boolean isLoading = false;

    public MindPalaceData(String dataName) {
        super(dataName);
    }

    public static MindPalaceData get(){
        World world = FMLCommonHandler.instance().getMinecraftServerInstance() == null ? null : MindPalaces.getOverworld();

        if(world == null || world.isRemote){ //should never happen but protection against other mods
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
        return createMindPalace(ConfigHandler.sizeX, ConfigHandler.sizeY, ConfigHandler.sizeZ);
    }

    public MindPalace createMindPalace(int sizeX, int sizeY, int sizeZ){
        int xPos = (sizeX + 1) * (sizeX + 1);
        int zPos = (sizeZ + 6) * (ConfigHandler.mpIsShared ? 1 : mindPalaces.size());
        return new MindPalace(new BlockPos(xPos, 1, zPos), sizeX, sizeY, sizeZ);
    }

    public MindPalace createMindPalace(int sizeX, int sizeY, int sizeZ, BlockPos mpPos){
        return new MindPalace(mpPos, sizeX, sizeY, sizeZ);
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        isLoading = true;
        if(!nbt.hasKey(DataKeys.LIST)) return;

        // Load mind palaces (critical - fail hard if this breaks)
        try {
            NBTTagList list = nbt.getTagList(DataKeys.LIST, 10);
            for (int i = 0; i < list.tagCount(); i++) {
                NBTTagCompound tags = list.getCompoundTagAt(i);
                mindPalaces.put(
                        UUID.fromString(tags.getString(DataKeys.UUID)),
                        MindPalace.createFromNBT(tags.getCompoundTag(DataKeys.MP))
                );
            }
        } catch (Exception e){
            Tags.LOGGER.error("CRITICAL: Failed to read Mind Palace data! Some mind palaces might be lost.", e);
        }

        // Load dreamingAt connections
        if (nbt.hasKey(DataKeys.DREAMING_AT_LIST)) {
            try {
                NBTTagList list = nbt.getTagList(DataKeys.DREAMING_AT_LIST, 10);
                for (int i = 0; i < list.tagCount(); i++) {
                    NBTTagCompound tags = list.getCompoundTagAt(i);
                    dreamingAt.put(
                            UUID.fromString(tags.getString(DataKeys.UUID_GUEST)),
                            UUID.fromString(tags.getString(DataKeys.UUID_HOST))
                    );
                }
            } catch (Exception e) {
                Tags.LOGGER.error("Failed to read dreamingAt connections. Active shares might be lost.", e);
            }
        }

        // Load pending invitations
        if (nbt.hasKey(DataKeys.PENDING_INVITATIONS_LIST)) {
            try {
                NBTTagList list = nbt.getTagList(DataKeys.PENDING_INVITATIONS_LIST, 10);
                for (int i = 0; i < list.tagCount(); i++) {
                    NBTTagCompound tags = list.getCompoundTagAt(i);
                    pendingInvitations.put(
                            UUID.fromString(tags.getString(DataKeys.UUID_GUEST)),
                            UUID.fromString(tags.getString(DataKeys.UUID_HOST))
                    );
                }
            } catch (Exception e) {
                Tags.LOGGER.error("Failed to read pending invitations. Pending invites might be lost.", e);
            }
        }

        isLoading = false;
    }

    @Override
    @Nonnull
    public NBTTagCompound writeToNBT(NBTTagCompound compound) {
        NBTTagList list = new NBTTagList();
        for (Map.Entry<UUID, MindPalace> entry : mindPalaces.entrySet()) {
            NBTTagCompound tags = new NBTTagCompound();
            tags.setString(DataKeys.UUID, entry.getKey().toString());
            tags.setTag(DataKeys.MP, entry.getValue().writeToNBT());
            list.appendTag(tags);
        }
        compound.setTag(DataKeys.LIST, list);

        NBTTagList list2 = new NBTTagList();
        for (Map.Entry<UUID, UUID> entry : dreamingAt.entrySet()) {
            NBTTagCompound tags = new NBTTagCompound();
            tags.setString(DataKeys.UUID_GUEST, entry.getKey().toString());
            tags.setString(DataKeys.UUID_HOST, entry.getValue().toString());
            list2.appendTag(tags);
        }
        compound.setTag(DataKeys.DREAMING_AT_LIST, list2);

        NBTTagList list3 = new NBTTagList();
        for (Map.Entry<UUID, UUID> entry : pendingInvitations.entrySet()) {
            NBTTagCompound tags = new NBTTagCompound();
            tags.setString(DataKeys.UUID_GUEST, entry.getKey().toString());
            tags.setString(DataKeys.UUID_HOST, entry.getValue().toString());
            list3.appendTag(tags);
        }
        compound.setTag(DataKeys.PENDING_INVITATIONS_LIST, list3);

        return compound;
    }

    @Nonnull
    public MindPalace getForPlayer(EntityPlayer player, boolean ignoreHost){
        if(!ignoreHost) {
            UUID hostUUID = dreamingAt.get(player.getUniqueID());
            if (hostUUID != null) return mindPalaces.get(hostUUID);
        }

        MindPalace mp = mindPalaces.get(player.getUniqueID());
        if(mp == null) {
            mp = this.createMindPalace();
            Tags.LOGGER.info("Creating Mind Palace #{} for {} with uuid {}", mindPalaces.size(), player.getName(), player.getUniqueID().toString());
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

    public Map<UUID, UUID> getDreamingAt() {
        return dreamingAt;
    }

    public Map<UUID, UUID> getPendingInvitations() {
        return pendingInvitations;
    }

    public MindPalace prepareToTravel(EntityPlayer player, int originalDimension){
        if(player.world.isRemote) return null;

        MindPalace mp = getForPlayer(player, true);
        mp.generateMindPalace();
        mp.setOriginalPosition(originalDimension, player.getPosition());
        mp.resetTick(player.world.getWorldTime());

        return mp;
    }
}
