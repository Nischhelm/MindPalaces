package mindpalaces.mindpalace;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.event.ClickEvent;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Stateless utility class for managing Mind Palace sharing operations.
 * All methods take MindPalaceData as first parameter and operate on its maps.
 */
public class MindPalaceSharingManager {

    /**
     * Create a pending invitation. Overwrites any existing invitation for the guest.
     */
    public static void createInvitation(MindPalaceData data, UUID guest, UUID host) {
        data.getPendingInvitations().put(guest, host);
        data.markDirty();
    }

    /**
     * Accept a pending invitation and move it to active dreaming connection.
     * @return host UUID if invitation existed, null otherwise
     */
    @Nullable
    public static UUID acceptInvitation(MindPalaceData data, UUID guest) {
        UUID host = data.getPendingInvitations().remove(guest);
        if (host != null) {
            data.getDreamingAt().put(guest, host);
            data.markDirty();
        }
        return host;
    }

    /**
     * Decline a pending invitation.
     * @return host UUID if invitation existed, null otherwise
     */
    @Nullable
    public static UUID declineInvitation(MindPalaceData data, UUID guest) {
        UUID host = data.getPendingInvitations().remove(guest);
        if (host != null) {
            data.markDirty();
        }
        return host;
    }

    /**
     * Leave an active dream (stop dreaming at another player's Mind Palace).
     * @return host UUID if was dreaming, null otherwise
     */
    @Nullable
    public static UUID leaveDream(MindPalaceData data, UUID guest) {
        UUID host = data.getDreamingAt().remove(guest);
        if (host != null) {
            data.markDirty();
        }
        return host;
    }

    /**
     * Kick all guests and cancel all pending invitations for a specific host.
     * @return Set of affected guest UUIDs (both dreaming and pending)
     */
    public static Set<UUID> kickAllGuests(MindPalaceData data, UUID host) {
        Set<UUID> affected = new HashSet<>();
        Map<UUID, UUID> dreamingAt = data.getDreamingAt();
        Map<UUID, UUID> pending = data.getPendingInvitations();

        // Remove all active dreamers
        dreamingAt.entrySet().removeIf(entry -> {
            if (entry.getValue().equals(host)) {
                affected.add(entry.getKey());
                return true;
            }
            return false;
        });

        // Remove all pending invitations
        pending.entrySet().removeIf(entry -> {
            if (entry.getValue().equals(host)) {
                affected.add(entry.getKey());
                return true;
            }
            return false;
        });

        if (!affected.isEmpty()) {
            data.markDirty();
        }

        return affected;
    }

    /**
     * Kick a specific guest (and/or cancel their pending invitation).
     * @return true if anything was removed
     */
    public static boolean kickGuest(MindPalaceData data, UUID host, UUID guest) {
        boolean removed = false;

        // Check if guest is dreaming at this host's MP
        UUID dreamingAtHost = data.getDreamingAt().get(guest);
        if (dreamingAtHost != null && dreamingAtHost.equals(host)) {
            data.getDreamingAt().remove(guest);
            removed = true;
        }

        // Check if guest has pending invitation from this host
        UUID pendingFrom = data.getPendingInvitations().get(guest);
        if (pendingFrom != null && pendingFrom.equals(host)) {
            data.getPendingInvitations().remove(guest);
            removed = true;
        }

        if (removed) {
            data.markDirty();
        }

        return removed;
    }

    /**
     * Get the host UUID for a pending invitation.
     * @return host UUID if pending invitation exists, null otherwise (readonly)
     */
    @Nullable
    public static UUID getPendingHost(MindPalaceData data, UUID guest) {
        return data.getPendingInvitations().get(guest);
    }

    /**
     * Get the host UUID for an active dream.
     * @return host UUID if currently dreaming at another MP, null otherwise (readonly)
     */
    @Nullable
    public static UUID getCurrentHost(MindPalaceData data, UUID guest) {
        return data.getDreamingAt().get(guest);
    }

    /**
     * Get all guests currently dreaming at a host's Mind Palace.
     * @return Set of guest UUIDs (readonly)
     */
    public static Set<UUID> getGuests(MindPalaceData data, UUID host) {
        Set<UUID> guests = new HashSet<>();
        data.getDreamingAt().forEach((guest, h) -> {
            if (h.equals(host)) {
                guests.add(guest);
            }
        });
        return guests;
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