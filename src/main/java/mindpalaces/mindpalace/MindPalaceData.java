package mindpalaces.mindpalace;

import mindpalaces.MindPalaces;
import mindpalaces.Tags;
import mindpalaces.content.PotionSleepParalysis;
import mindpalaces.handler.ConfigHandler;
import mindpalaces.content.ItemDreamJournal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.fml.common.FMLCommonHandler;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class MindPalaceData extends WorldSavedData {
    private static final String KEY = "mindpalaces";
    private static final int DATA_VERSION = 2;
    private static final int GAP_BETWEEN_MPS = 4;
    private static final int EXPAND_REACH = 32;
    private static MindPalaceData clientCache = null;

    private final Map<UUID, MindPalace> mindPalaces = new HashMap<>();
    private final List<MindPalaceLayout> ownerlessLayouts = new ArrayList<>();
    private MindPalaceLayout sharedLayout = null;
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

    /** Creates a layout in the current placement mode and the configured size behind all existing ones */
    public MindPalaceLayout createLayout(){
        return createLayout(ConfigHandler.layout.sizeX, ConfigHandler.layout.sizeY, ConfigHandler.layout.sizeZ);
    }

    /** Creates a layout in the current placement mode with the given base size behind all existing ones */
    public MindPalaceLayout createLayout(int sizeX, int sizeY, int sizeZ){
        int maxZ = Integer.MIN_VALUE;
        for(MindPalaceLayout layout : getAllLayouts())
            maxZ = Math.max(maxZ, layout.getClaim().maxZ);
        int startZ = maxZ == Integer.MIN_VALUE ? 0 : maxZ + 1 + GAP_BETWEEN_MPS;
        return MindPalaceLayout.create(ConfigHandler.layout.placement.placementMode, startZ, sizeX, sizeY, sizeZ);
    }

    public MindPalaceLayout getSharedLayout(){
        if(sharedLayout == null) {
            sharedLayout = createLayout();
            this.markDirty();
        }
        return sharedLayout;
    }

    public List<MindPalaceLayout> getAllLayouts(){
        List<MindPalaceLayout> layouts = new ArrayList<>();
        for(MindPalace mp : mindPalaces.values())
            if(mp.getPersonalLayout() != null) layouts.add(mp.getPersonalLayout());
        layouts.addAll(ownerlessLayouts);
        if(sharedLayout != null) layouts.add(sharedLayout);
        return layouts;
    }

    /** All layouts in the order they are lined up along z */
    public List<MindPalaceLayout> getLayoutsInLine(){
        List<MindPalaceLayout> layouts = getAllLayouts();
        layouts.sort(Comparator.comparingInt(layout -> layout.getClaim().minZ));
        return layouts;
    }

    @Nullable
    public MindPalaceLayout getLayoutAt(BlockPos pos){
        for(MindPalaceLayout layout : getAllLayouts())
            if(layout.positionIsInMindPalace(pos)) return layout;
        return null;
    }

    public boolean isOwnerless(MindPalaceLayout layout){
        return ownerlessLayouts.contains(layout);
    }

    @Nullable
    public UUID getOwner(MindPalaceLayout layout){
        for(Map.Entry<UUID, MindPalace> entry : mindPalaces.entrySet())
            if(entry.getValue().getPersonalLayout() == layout) return entry.getKey();
        return null;
    }

    /**
     * Gives the mind palace the given owner-less or newly created layout. The previous layout becomes owner-less.
     * @return the previous layout, null if there was none
     */
    @Nullable
    public MindPalaceLayout assignLayout(MindPalace mp, MindPalaceLayout layout){
        MindPalaceLayout previous = mp.getPersonalLayout();
        ownerlessLayouts.remove(layout);
        mp.setPersonalLayout(layout);
        if(previous != null) ownerlessLayouts.add(previous);
        layout.generate();
        this.markDirty();
        return previous;
    }

    /** Shared mind palaces used to be one per player, all at the same position. The most common one becomes the shared layout. */
    private void migrateLegacySharedLayout(){
        Map<Box, List<MindPalace>> byRoom = new HashMap<>();
        for(MindPalace mp : mindPalaces.values())
            if(mp.getPersonalLayout() != null)
                byRoom.computeIfAbsent(mp.getPersonalLayout().getMainRoom(), k -> new ArrayList<>()).add(mp);

        List<MindPalace> mostCommon = null;
        for(List<MindPalace> mps : byRoom.values())
            if(mostCommon == null || mps.size() > mostCommon.size()) mostCommon = mps;
        if(mostCommon == null) return;

        sharedLayout = mostCommon.get(0).getPersonalLayout();
        mostCommon.forEach(MindPalace::removePersonalLayout);
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        isLoading = true;
        boolean legacy = !nbt.hasKey(DataKeys.VERSION);

        // Load mind palaces (critical - fail hard if this breaks)
        try {
            NBTTagList list = nbt.getTagList(DataKeys.LIST, 10);
            for (int i = 0; i < list.tagCount(); i++) {
                NBTTagCompound tags = list.getCompoundTagAt(i);
                mindPalaces.put(
                        UUID.fromString(tags.getString(DataKeys.UUID)),
                        MindPalace.createFromNBT(tags.getCompoundTag(DataKeys.MP), legacy)
                );
            }
            NBTTagList ownerless = nbt.getTagList(DataKeys.OWNERLESS_LAYOUTS, 10);
            for (int i = 0; i < ownerless.tagCount(); i++)
                ownerlessLayouts.add(MindPalaceLayout.readFromNBT(ownerless.getCompoundTagAt(i)));
            if(nbt.hasKey(DataKeys.SHARED_LAYOUT))
                sharedLayout = MindPalaceLayout.readFromNBT(nbt.getCompoundTag(DataKeys.SHARED_LAYOUT));
        } catch (Exception e){
            Tags.LOGGER.error("CRITICAL: Failed to read Mind Palace data! Some mind palaces might be lost.", e);
        }

        if(legacy && !mindPalaces.isEmpty()) {
            Tags.LOGGER.info("Converting {} Mind Palaces from before data versioning", mindPalaces.size());
            if(ConfigHandler.sharing.mpIsShared) migrateLegacySharedLayout();
            this.markDirty();
        }

        // Guests and invitations from before guests could be in multiple mind palaces
        try {
            NBTTagList dreaming = nbt.getTagList(DataKeys.DREAMING_AT_LIST, 10);
            for (int i = 0; i < dreaming.tagCount(); i++) {
                NBTTagCompound tags = dreaming.getCompoundTagAt(i);
                UUID guest = UUID.fromString(tags.getString(DataKeys.UUID_GUEST));
                UUID host = UUID.fromString(tags.getString(DataKeys.UUID_HOST));
                getOrCreate(host).getGuests().add(guest);
                getOrCreate(guest).setDreamTarget(host);
                getOrCreate(guest).setVisiting(host);
            }
            NBTTagList pending = nbt.getTagList(DataKeys.PENDING_INVITATIONS_LIST, 10);
            for (int i = 0; i < pending.tagCount(); i++) {
                NBTTagCompound tags = pending.getCompoundTagAt(i);
                getOrCreate(UUID.fromString(tags.getString(DataKeys.UUID_HOST))).getInvited().add(UUID.fromString(tags.getString(DataKeys.UUID_GUEST)));
            }
            if (dreaming.tagCount() > 0 || pending.tagCount() > 0) this.markDirty();
        } catch (Exception e) {
            Tags.LOGGER.error("Failed to convert old guests and invitations. Some might be lost.", e);
        }

        isLoading = false;
    }

    @Override
    @Nonnull
    public NBTTagCompound writeToNBT(NBTTagCompound compound) {
        compound.setInteger(DataKeys.VERSION, DATA_VERSION);

        NBTTagList list = new NBTTagList();
        for (Map.Entry<UUID, MindPalace> entry : mindPalaces.entrySet()) {
            NBTTagCompound tags = new NBTTagCompound();
            tags.setString(DataKeys.UUID, entry.getKey().toString());
            tags.setTag(DataKeys.MP, entry.getValue().writeToNBT());
            list.appendTag(tags);
        }
        compound.setTag(DataKeys.LIST, list);
        NBTTagList ownerless = new NBTTagList();
        for (MindPalaceLayout layout : ownerlessLayouts) ownerless.appendTag(layout.writeToNBT());
        compound.setTag(DataKeys.OWNERLESS_LAYOUTS, ownerless);
        if(sharedLayout != null)
            compound.setTag(DataKeys.SHARED_LAYOUT, sharedLayout.writeToNBT());

        return compound;
    }

    @Nonnull
    public MindPalace getForPlayer(EntityPlayer player, boolean ignoreHost){
        MindPalace own = getOrCreate(player.getUniqueID(), player.getName());
        if(!ignoreHost && own.getVisiting() != null) {
            MindPalace host = mindPalaces.get(own.getVisiting());
            if(host != null) return host;
        }
        return own;
    }

    @Nonnull
    public MindPalace getOrCreate(UUID uuid, String name){
        MindPalace mp = mindPalaces.get(uuid);
        if(mp == null) {
            mp = new MindPalace(null);
            Tags.LOGGER.info("Creating Mind Palace #{} for {} with uuid {}", mindPalaces.size(), name, uuid.toString());
            mindPalaces.put(uuid, mp);
            this.markDirty();
        }

        return mp;
    }

    /** Only for players whose name isn't known */
    @Nonnull
    public MindPalace getOrCreate(UUID uuid){
        return getOrCreate(uuid, uuid.toString());
    }

    @Nullable
    public MindPalace getByUUID(UUID uuid){
        return mindPalaces.get(uuid);
    }

    public Collection<MindPalace> getAllMindPalaces(){
        return mindPalaces.values();
    }

    public Collection<Map.Entry<UUID, MindPalace>> getAllEntries(){
        return mindPalaces.entrySet();
    }

    /** Only hosts can expand their mind palace, guests can't. If mind palaces are shared, everyone can. */
    public boolean canExpand(EntityPlayer player){
        return getForPlayer(player, false).getLayout() == getForPlayer(player, true).getLayout();
    }

    /** Expands the mind palace the player is in at the given wall block, as seen from the side it got hit on */
    public MindPalaceLayout.ExpandResult expand(EntityPlayer player, MindPalaceLayout.Expansion expansion, BlockPos wallPos, EnumFacing hitSide){
        if(player.dimension != MindPalaces.DIMENSION_ID) return MindPalaceLayout.ExpandResult.NOT_IN_MP;
        if(!canExpand(player)) return MindPalaceLayout.ExpandResult.NOT_OWNER;
        return getForPlayer(player, false).getLayout().expand(expansion, wallPos, hitSide);
    }

    /** Expands the mind palace the player is in at the wall block the player is looking at */
    public MindPalaceLayout.ExpandResult expandAtLook(EntityPlayer player, MindPalaceLayout.Expansion expansion){
        Vec3d eyes = player.getPositionEyes(1);
        Vec3d end = eyes.add(player.getLookVec().scale(EXPAND_REACH));
        RayTraceResult hit = player.world.rayTraceBlocks(eyes, end, false, true, false);
        if(hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK) return MindPalaceLayout.ExpandResult.NOT_A_WALL;
        return expand(player, expansion, hit.getBlockPos(), hit.sideHit);
    }

    public void clear() {
        mindPalaces.clear();
    }

    /**
     * Whose mind palace the player dreams in when traveling now: the signer of a held dream journal, otherwise the host they chose to dream at.
     * @return null for their own mind palace
     */
    @Nullable
    public UUID getDreamDestination(EntityPlayer player){
        if(!ConfigHandler.sharing.allowSharing) return null;
        for(EnumHand hand : EnumHand.values()) {
            ItemStack stack = player.getHeldItem(hand);
            UUID signer = ItemDreamJournal.getSigner(stack);
            if(signer == null || signer.equals(player.getUniqueID())) continue;
            getOrCreate(signer, ItemDreamJournal.getSignerName(stack));
            return signer;
        }
        UUID target = getForPlayer(player, true).getDreamTarget();
        if(target != null && MindPalaceSharingManager.isGuest(this, player.getUniqueID(), target)) return target;
        return null;
    }

    /** Sets whose mind palace the player is in (their own for null) and moves them there right away if they are in the mind palace dimension */
    public void moveToMindPalace(EntityPlayer player, @Nullable UUID host){
        MindPalace own = getForPlayer(player, true);
        own.setVisiting(host);
        if(player.dimension != MindPalaces.DIMENSION_ID) return;

        MindPalaceLayout layout = getForPlayer(player, false).getLayout();
        layout.generate();
        Vec3d spawn = own.getSpawnPos(layout);
        if(player.isRiding()) player.dismountRidingEntity();
        player.setPositionAndUpdate(spawn.x, spawn.y, spawn.z);
        player.fallDistance = 0;
    }

    public MindPalace prepareToTravel(EntityPlayer player, int originalDimension){
        if(player.world.isRemote) return null;

        MindPalace mp = getForPlayer(player, true);
        mp.setVisiting(getDreamDestination(player));
        getForPlayer(player, false).generateMindPalace();
        mp.setOriginalPosition(originalDimension, player.getPosition());
        mp.resetTick(player.world.getWorldTime());

        return mp;
    }
}
