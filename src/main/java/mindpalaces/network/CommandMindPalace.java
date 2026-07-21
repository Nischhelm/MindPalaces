package mindpalaces.network;

import com.mojang.authlib.GameProfile;
import mindpalaces.handler.ConfigHandler;
import mindpalaces.mindpalace.MindPalace;
import mindpalaces.mindpalace.MindPalaceData;
import mindpalaces.mindpalace.MindPalaceSharingManager;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommand;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.*;

public class CommandMindPalace implements ICommand {
    @Override
    @Nonnull
    public String getName() {
        return "mindpalaces";
    }

    @Override
    @Nonnull
    public String getUsage(@Nonnull ICommandSender sender) {
        if (sender.canUseCommand(2, "mindpalaces.create")) {
            return "/mindpalaces <dream|create> ...";
        }
        return "/mindpalaces dream <with|alone|allow|reject> [player]";
    }

    @Override
    @Nonnull
    public List<String> getAliases() {
        return Collections.emptyList();
    }

    @Override
    public void execute(@Nonnull MinecraftServer server, @Nonnull ICommandSender sender, @Nonnull String[] args) throws CommandException {
        if (args.length == 0) throw new CommandException("commands.mindpalaces.invalidusage");

        String mainCommand = args[0];

        if ("create".equals(mainCommand)) {
            handleCreate(server, sender, args);
            return;
        }

        if (!(sender instanceof EntityPlayer)) return;
        EntityPlayer player = (EntityPlayer) sender;

        if (!"dream".equals(mainCommand)) throw new CommandException("commands.mindpalaces.invalidusage");
        if (args.length < 2) throw new CommandException("commands.mindpalaces.invalidusage");

        String subcommand = args[1];

        switch (subcommand) {
            case "with": handleDreamWith(server, player, args); break;
            case "allow": handleAllow(server, player, args); break;
            case "reject": handleReject(server, player, args); break;
            case "alone": handleDreamAlone(server, player, args); break;
            default: throw new CommandException("commands.mindpalaces.invalidusage");
        }
    }

    private void handleDreamWith(MinecraftServer server, EntityPlayer player, String[] args) throws CommandException {
        if (!ConfigHandler.allowSharing) throw new CommandException("commands.mindpalaces.sharing.disabled");
        if (args.length < 3) throw new CommandException("commands.mindpalaces.invalidusage");

        // Handle inviting a player
        String targetName = args[2];
        UUID guestUUID = getPlayerUUIDByName(server, targetName);

        if (guestUUID == null) {
            throw new CommandException("commands.generic.player.notFound", targetName);
        }

        // Create invitation
        MindPalaceData data = MindPalaceData.get();
        MindPalaceSharingManager.createInvitation(data, guestUUID, player.getUniqueID());

        // Check if target is online
        EntityPlayerMP targetPlayer = getOnlinePlayer(server, guestUUID);

        if (targetPlayer != null) {
            // Send clickable message to online player
            MindPalaceSharingManager.sendInvitationMessage(targetPlayer, player.getName(), player.getUniqueID());
            player.sendMessage(new TextComponentTranslation("commands.mindpalaces.sharing.sent", targetName));
        } else {
            // Player is offline, will see message on login
            player.sendMessage(new TextComponentTranslation("commands.mindpalaces.sharing.sent.offline", targetName));
        }
    }

    private void handleAllow(MinecraftServer server, EntityPlayer player, String[] args) throws CommandException {
        if (!ConfigHandler.allowSharing) throw new CommandException("commands.mindpalaces.sharing.disabled");
        if (args.length < 3) throw new CommandException("commands.mindpalaces.invalidusage");

        UUID hostUUID = parseAndVerifyInvitation(player, args[2]);

        // Accept invitation
        MindPalaceData data = MindPalaceData.get();
        MindPalaceSharingManager.acceptInvitation(data, player.getUniqueID());

        // Get host name for message
        String hostName = getPlayerName(server, hostUUID);
        player.sendMessage(new TextComponentTranslation("commands.mindpalaces.sharing.accepted", hostName));

        // Notify host if online
        EntityPlayerMP host = getOnlinePlayer(server, hostUUID);
        if (host != null) {
            host.sendMessage(new TextComponentTranslation("commands.mindpalaces.sharing.host.accepted", player.getName()));
        }
    }

    private void handleReject(MinecraftServer server, EntityPlayer player, String[] args) throws CommandException {
        if (!ConfigHandler.allowSharing) throw new CommandException("commands.mindpalaces.sharing.disabled");
        if (args.length < 3) throw new CommandException("commands.mindpalaces.invalidusage");

        UUID hostUUID = parseAndVerifyInvitation(player, args[2]);

        // Decline invitation
        MindPalaceData data = MindPalaceData.get();
        MindPalaceSharingManager.declineInvitation(data, player.getUniqueID());

        // Get host name for message
        String hostName = getPlayerName(server, hostUUID);
        player.sendMessage(new TextComponentTranslation("commands.mindpalaces.sharing.declined", hostName));

        // Notify host if online
        EntityPlayerMP host = getOnlinePlayer(server, hostUUID);
        if (host != null) {
            host.sendMessage(new TextComponentTranslation("commands.mindpalaces.sharing.host.declined", player.getName()));
        }
    }

    private void handleDreamAlone(MinecraftServer server, EntityPlayer player, String[] args) throws CommandException {
        if (!ConfigHandler.allowSharing) throw new CommandException("commands.mindpalaces.sharing.disabled");

        MindPalaceData data = MindPalaceData.get();
        UUID playerUUID = player.getUniqueID();

        if (args.length == 2) {
            // No player specified - smart command
            // Check if player is a guest (dreaming somewhere)
            UUID currentHost = MindPalaceSharingManager.getCurrentHost(data, playerUUID);
            if (currentHost != null) {
                // Player is a guest - leave the dream
                MindPalaceSharingManager.leaveDream(data, playerUUID);
                player.sendMessage(new TextComponentTranslation("commands.mindpalaces.sharing.left"));
                return;
            }

            // Check if player is a host (has guests)
            Set<UUID> guests = MindPalaceSharingManager.getGuests(data, playerUUID);
            if (!guests.isEmpty()) {
                // Player is a host - kick all guests
                Set<UUID> affected = MindPalaceSharingManager.kickAllGuests(data, playerUUID);
                player.sendMessage(new TextComponentTranslation("commands.mindpalaces.sharing.kickedall"));

                // Notify affected players if online
                for (UUID guestUUID : affected) {
                    EntityPlayerMP guest = getOnlinePlayer(server, guestUUID);
                    if (guest != null) {
                        guest.sendMessage(new TextComponentTranslation("commands.mindpalaces.sharing.kicked", player.getName()));
                    }
                }
                return;
            }

            // Player is neither guest nor host
            throw new CommandException("commands.mindpalaces.sharing.notdreaming");
        } else {
            // Player specified - kick specific guest
            String targetName = args[2];
            UUID guestUUID = getPlayerUUIDByName(server, targetName);

            if (guestUUID == null) {
                throw new CommandException("commands.generic.player.notFound", targetName);
            }

            boolean removed = MindPalaceSharingManager.kickGuest(data, playerUUID, guestUUID);

            if (removed) {
                player.sendMessage(new TextComponentTranslation("commands.mindpalaces.sharing.kicked.specific", targetName));

                // Notify guest if online
                EntityPlayerMP guest = getOnlinePlayer(server, guestUUID);
                if (guest != null) {
                    guest.sendMessage(new TextComponentTranslation("commands.mindpalaces.sharing.kicked", player.getName()));
                }
            } else {
                player.sendMessage(new TextComponentTranslation("commands.mindpalaces.sharing.notguest", targetName));
            }
        }
    }

    private void handleCreate(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (!sender.canUseCommand(2, "mindpalaces.create")) throw new CommandException("commands.generic.permission");
        if (args.length < 2) throw new CommandException("commands.mindpalaces.create.invalidusage");

        String targetName = args[1];
        EntityPlayerMP targetPlayer = server.getPlayerList().getPlayerByUsername(targetName);

        if (targetPlayer == null) throw new CommandException("commands.generic.player.notFound", targetName);

        MindPalaceData data = MindPalaceData.get();
        MindPalace newMP;
        int sizeX, sizeY, sizeZ;

        if (args.length == 2) {
            // No pos, no size - use defaults
            newMP = data.createMindPalace();
            sizeX = ConfigHandler.sizeX;
            sizeY = ConfigHandler.sizeY;
            sizeZ = ConfigHandler.sizeZ;
        } else if (args.length == 5) {
            // Pos specified, size default
            int posX, posY, posZ;
            try {
                posX = Integer.parseInt(args[2]);
                posY = Integer.parseInt(args[3]);
                posZ = Integer.parseInt(args[4]);
            } catch (NumberFormatException e) {
                throw new CommandException("commands.mindpalaces.create.invalidposition");
            }

            sizeX = ConfigHandler.sizeX;
            sizeY = ConfigHandler.sizeY;
            sizeZ = ConfigHandler.sizeZ;

            if (posY + sizeY > 255) throw new CommandException("commands.mindpalaces.create.heighttoolarge");

            BlockPos mpPos = new BlockPos(posX, posY, posZ);
            newMP = data.createMindPalace(sizeX, sizeY, sizeZ, mpPos);
        } else if (args.length == 8) {
            // Both pos and size specified
            int posX, posY, posZ;
            try {
                posX = Integer.parseInt(args[2]);
                posY = Integer.parseInt(args[3]);
                posZ = Integer.parseInt(args[4]);
            } catch (NumberFormatException e) {
                throw new CommandException("commands.mindpalaces.create.invalidposition");
            }

            try {
                sizeX = Integer.parseInt(args[5]);
                sizeY = Integer.parseInt(args[6]);
                sizeZ = Integer.parseInt(args[7]);
            } catch (NumberFormatException e) {
                throw new CommandException("commands.mindpalaces.create.invalidsize");
            }

            if (sizeX < 1 || sizeZ < 1) throw new CommandException("commands.mindpalaces.create.sizetoosmall");
            if (sizeY < 2) throw new CommandException("commands.mindpalaces.create.heighttoosmall");
            if (sizeX > 1000 || sizeZ > 1000) throw new CommandException("commands.mindpalaces.create.sizetoolarge");
            if (sizeY > 254) throw new CommandException("commands.mindpalaces.create.heighttoolarge");
            if (posY + sizeY > 255) throw new CommandException("commands.mindpalaces.create.heighttoolarge");

            BlockPos mpPos = new BlockPos(posX, posY, posZ);
            newMP = data.createMindPalace(sizeX, sizeY, sizeZ, mpPos);
        } else {
            throw new CommandException("commands.mindpalaces.create.invalidusage");
        }

        data.setMindPalace(targetPlayer, newMP);

        sender.sendMessage(new TextComponentTranslation("commands.mindpalaces.create.created", targetName, sizeX, sizeY, sizeZ));
        targetPlayer.sendMessage(new TextComponentTranslation("commands.mindpalaces.create.received", sizeX, sizeY, sizeZ));
    }

    private UUID parseAndVerifyInvitation(EntityPlayer player, String uuidArg) throws CommandException {
        UUID hostUUID;
        try {
            hostUUID = UUID.fromString(uuidArg);
        } catch (IllegalArgumentException e) {
            throw new CommandException("commands.mindpalaces.invalidusage");
        }

        MindPalaceData data = MindPalaceData.get();
        UUID pendingHost = MindPalaceSharingManager.getPendingHost(data, player.getUniqueID());
        if (pendingHost == null || !pendingHost.equals(hostUUID)) {
            throw new CommandException("commands.mindpalaces.sharing.noinvitation");
        }

        return hostUUID;
    }

    @Nullable
    private EntityPlayerMP getOnlinePlayer(MinecraftServer server, UUID playerUUID) {
        return server.getPlayerList().getPlayerByUUID(playerUUID);
    }

    @Nullable
    private UUID getPlayerUUIDByName(MinecraftServer server, String playerName) {
        // Try online players first
        EntityPlayerMP onlinePlayer = server.getPlayerList().getPlayerByUsername(playerName);
        if (onlinePlayer != null) {
            return onlinePlayer.getUniqueID();
        }

        // Try player profile cache for offline players
        GameProfile profile = server.getPlayerProfileCache().getGameProfileForUsername(playerName);
        if (profile != null) {
            return profile.getId();
        }

        return null;
    }

    private String getPlayerName(MinecraftServer server, UUID playerUUID) {
        // Try online players first
        EntityPlayerMP onlinePlayer = server.getPlayerList().getPlayerByUUID(playerUUID);
        if (onlinePlayer != null) {
            return onlinePlayer.getName();
        }

        // Try player profile cache
        GameProfile profile = server.getPlayerProfileCache().getProfileByUUID(playerUUID);
        if (profile != null) {
            return profile.getName();
        }

        return playerUUID.toString(); // Fallback
    }

    @Override
    public boolean checkPermission(@Nonnull MinecraftServer server, @Nonnull ICommandSender sender) {
        return sender instanceof EntityPlayer; // Level 0 - all players
    }

    @Override
    @Nonnull
    public List<String> getTabCompletions(@Nonnull MinecraftServer server, @Nonnull ICommandSender sender, String[] args, @Nullable BlockPos targetPos) {
        if (args.length == 1) {
            if (sender.canUseCommand(2, "mindpalaces.create")) {
                return CommandBase.getListOfStringsMatchingLastWord(args, "dream", "create");
            }
            return CommandBase.getListOfStringsMatchingLastWord(args, "dream");
        } else if (args.length == 2) {
            if ("dream".equals(args[0])) {
                return CommandBase.getListOfStringsMatchingLastWord(args, "with", "allow", "reject", "alone");
            } else if ("create".equals(args[0]) && sender.canUseCommand(2, "mindpalaces.create")) {
                return CommandBase.getListOfStringsMatchingLastWord(args, server.getOnlinePlayerNames());
            }
        }
        // Tab completions für /mindpalaces create
        else if ("create".equals(args[0]) && sender.canUseCommand(2, "mindpalaces.create")) {
            List<String> completions = new ArrayList<>();

            switch (args.length) {
                case 3: case 4: case 5: completions.add("~"); break;
                case 6: completions.add("" + ConfigHandler.sizeX); break;
                case 7: completions.add("" + ConfigHandler.sizeY); break;
                case 8: completions.add("" + ConfigHandler.sizeZ); break;
            }

            return completions;
        }
        else if (args.length == 3) {
            if ("with".equals(args[1]) || "alone".equals(args[1])) {
                return CommandBase.getListOfStringsMatchingLastWord(args, server.getOnlinePlayerNames());
            }
        }
        return Collections.emptyList();
    }

    @Override
    public boolean isUsernameIndex(@Nonnull String[] args, int index) {
        return (index == 2 && args.length > 1 && ("with".equals(args[1]) || "alone".equals(args[1]))) ||
               (index == 1 && args.length > 0 && "create".equals(args[0]));
    }

    @Override
    public int compareTo(ICommand other) {
        return this.getName().compareTo(other.getName());
    }
}