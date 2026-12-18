package mindpalaces.mindpalace;

import com.mojang.authlib.GameProfile;
import mindpalaces.handler.ConfigHandler;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.event.ClickEvent;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Stateless utility class for managing Mind Palace sharing operations.
 * Hosts keep their guests and invitations, guests keep which host they chose to dream at and which mind palace they are in.
 */
public class MindPalaceSharingManager {

    /** Whether the sender may use the /mindpalaces dream commands */
    public static boolean canUseCommands(ICommandSender sender) {
        int level = ConfigHandler.sharing.dreamCommandOpLevel;
        return level <= 0 || sender.canUseCommand(level, "mindpalaces.dream");
    }

    public static void createInvitation(MindPalaceData data, UUID guest, UUID host) {
        data.getOrCreate(host).getInvited().add(guest);
        data.markDirty();
    }

    /**
     * Turns a pending invitation into being a guest. The guest dreams at the host from now on.
     * @return false if there was no invitation
     */
    public static boolean acceptInvitation(MindPalaceData data, UUID guest, UUID host) {
        MindPalace hostMp = data.getOrCreate(host);
        if (!hostMp.getInvited().remove(guest)) return false;
        hostMp.getGuests().add(guest);
        data.getOrCreate(guest).setDreamTarget(host);
        data.markDirty();
        return true;
    }

    /** @return false if there was no invitation */
    public static boolean declineInvitation(MindPalaceData data, UUID guest, UUID host) {
        if (!data.getOrCreate(host).getInvited().remove(guest)) return false;
        data.markDirty();
        return true;
    }

    public static boolean isGuest(MindPalaceData data, UUID guest, UUID host) {
        MindPalace hostMp = data.getByUUID(host);
        return hostMp != null && hostMp.getGuests().contains(guest);
    }

    public static boolean hasInvitation(MindPalaceData data, UUID guest, UUID host) {
        MindPalace hostMp = data.getByUUID(host);
        return hostMp != null && hostMp.getInvited().contains(guest);
    }

    /**
     * Removes the guest from the host's guests and invitations and gets them out of the host's mind palace.
     * Also works for players who are in there with a dream journal.
     * @return true if anything changed
     */
    public static boolean removeGuest(MindPalaceData data, MinecraftServer server, UUID host, UUID guest) {
        MindPalace hostMp = data.getOrCreate(host);
        boolean removed = hostMp.getGuests().remove(guest) | hostMp.getInvited().remove(guest);

        MindPalace guestMp = data.getByUUID(guest);
        if (guestMp != null) {
            if (host.equals(guestMp.getDreamTarget())) guestMp.setDreamTarget(null);
            if (host.equals(guestMp.getVisiting())) {
                EntityPlayerMP online = server.getPlayerList().getPlayerByUUID(guest);
                if (online != null) data.moveToMindPalace(online, null);
                else guestMp.setVisiting(null);
                removed = true;
            }
        }

        if (removed) data.markDirty();
        return removed;
    }

    /**
     * Removes all guests and invitations of the host, and everyone in their mind palace.
     * @return the affected players
     */
    public static Set<UUID> removeAllGuests(MindPalaceData data, MinecraftServer server, UUID host) {
        Set<UUID> affected = new HashSet<>(getGuests(data, host));
        affected.addAll(data.getOrCreate(host).getInvited());
        for (Map.Entry<UUID, MindPalace> entry : data.getAllEntries())
            if (host.equals(entry.getValue().getVisiting()) && !entry.getKey().equals(host))
                affected.add(entry.getKey());
        for (UUID guest : affected) removeGuest(data, server, host, guest);
        return affected;
    }

    /** Hosts whose mind palace the player is allowed to dream in */
    public static Set<UUID> getHosts(MindPalaceData data, UUID guest) {
        Set<UUID> hosts = new HashSet<>();
        for (Map.Entry<UUID, MindPalace> entry : data.getAllEntries())
            if (entry.getValue().getGuests().contains(guest)) hosts.add(entry.getKey());
        return hosts;
    }

    /** Hosts that invited the player and didn't get an answer yet */
    public static Set<UUID> getPendingHosts(MindPalaceData data, UUID guest) {
        Set<UUID> hosts = new HashSet<>();
        for (Map.Entry<UUID, MindPalace> entry : data.getAllEntries())
            if (entry.getValue().getInvited().contains(guest)) hosts.add(entry.getKey());
        return hosts;
    }

    public static Set<UUID> getGuests(MindPalaceData data, UUID host) {
        MindPalace hostMp = data.getByUUID(host);
        return hostMp == null ? new HashSet<>() : new HashSet<>(hostMp.getGuests());
    }

    public static String getPlayerName(MinecraftServer server, UUID playerUUID) {
        EntityPlayerMP onlinePlayer = server.getPlayerList().getPlayerByUUID(playerUUID);
        if (onlinePlayer != null) return onlinePlayer.getName();

        GameProfile profile = server.getPlayerProfileCache().getProfileByUUID(playerUUID);
        if (profile != null) return profile.getName();

        return playerUUID.toString();
    }

    /**
     * Send a clickable invitation message to a guest.
     */
    public static void sendInvitationMessage(EntityPlayer guest, String hostName, UUID hostUUID) {
        String confirmCommand = "/mindpalaces dream allow " + hostUUID.toString();
        String declineCommand = "/mindpalaces dream reject " + hostUUID.toString();

        ITextComponent acceptLink = new TextComponentString("[Accept]");
        acceptLink.getStyle().setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, confirmCommand));
        acceptLink.getStyle().setColor(TextFormatting.GREEN);
        acceptLink.getStyle().setBold(true);

        ITextComponent declineLink = new TextComponentString("[Decline]");
        declineLink.getStyle().setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, declineCommand));
        declineLink.getStyle().setColor(TextFormatting.RED);
        declineLink.getStyle().setBold(true);

        guest.sendMessage(new TextComponentTranslation("commands.mindpalaces.sharing.received", hostName, acceptLink, declineLink));
    }
}
