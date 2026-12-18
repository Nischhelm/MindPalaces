package mindpalaces.network;

import com.mojang.authlib.GameProfile;
import mindpalaces.MindPalaces;
import mindpalaces.handler.ConfigHandler;
import mindpalaces.mindpalace.MindPalace;
import mindpalaces.mindpalace.MindPalaceData;
import mindpalaces.mindpalace.MindPalaceLayout;
import mindpalaces.mindpalace.MindPalaceSharingManager;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommand;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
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
        if (sender.canUseCommand(2, "mindpalaces.expand")) {
            return "/mindpalaces <dream|expand|unlock|assign|list> ...";
        }
        return "/mindpalaces dream <with|allow|reject|at|alone|leave|kick> [player]";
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

        if ("unlock".equals(mainCommand)) {
            handleUnlock(server, sender, args);
            return;
        }

        if ("assign".equals(mainCommand)) {
            handleAssign(server, sender, args);
            return;
        }

        if ("list".equals(mainCommand)) {
            handleList(server, sender, args);
            return;
        }

        if (!(sender instanceof EntityPlayer)) return;
        EntityPlayer player = (EntityPlayer) sender;

        if ("expand".equals(mainCommand)) {
            handleExpand(player, args);
            return;
        }

        if (!"dream".equals(mainCommand)) throw new CommandException("commands.mindpalaces.invalidusage");
        if (!MindPalaceSharingManager.canUseCommands(player)) throw new CommandException("commands.generic.permission");
        if (!ConfigHandler.sharing.allowSharing) throw new CommandException("commands.mindpalaces.sharing.disabled");
        if (args.length < 2) throw new CommandException("commands.mindpalaces.invalidusage");

        switch (args[1]) {
            case "with": handleDreamWith(server, player, args); break;
            case "allow": handleAllow(server, player, args, true); break;
            case "reject": handleAllow(server, player, args, false); break;
            case "at": handleDreamAt(server, player, args); break;
            case "alone": handleDreamAlone(player); break;
            case "leave": handleLeave(server, player, args); break;
            case "kick": handleKick(server, player, args); break;
            default: throw new CommandException("commands.mindpalaces.invalidusage");
        }
    }

    private void handleDreamWith(MinecraftServer server, EntityPlayer player, String[] args) throws CommandException {
        if (args.length != 3) throw new CommandException("commands.mindpalaces.invalidusage");
        String targetName = args[2];
        UUID guestUUID = getPlayerUUIDByName(server, targetName);
        if (guestUUID == null) throw new CommandException("commands.generic.player.notFound", targetName);
        if (guestUUID.equals(player.getUniqueID())) throw new CommandException("commands.mindpalaces.sharing.self");

        MindPalaceData data = MindPalaceData.get();
        if (MindPalaceSharingManager.isGuest(data, guestUUID, player.getUniqueID())) throw new CommandException("commands.mindpalaces.sharing.alreadyguest", targetName);
        MindPalaceSharingManager.createInvitation(data, guestUUID, player.getUniqueID());

        EntityPlayerMP targetPlayer = getOnlinePlayer(server, guestUUID);
        if (targetPlayer != null) {
            MindPalaceSharingManager.sendInvitationMessage(targetPlayer, player.getName(), player.getUniqueID());
            player.sendMessage(new TextComponentTranslation("commands.mindpalaces.sharing.sent", targetName));
        } else {
            player.sendMessage(new TextComponentTranslation("commands.mindpalaces.sharing.sent.offline", targetName));
        }
    }

    private void handleAllow(MinecraftServer server, EntityPlayer player, String[] args, boolean accept) throws CommandException {
        if (args.length != 3) throw new CommandException("commands.mindpalaces.invalidusage");
        UUID hostUUID = parseHost(server, args[2]);
        String hostName = getPlayerName(server, hostUUID);
        MindPalaceData data = MindPalaceData.get();
        EntityPlayerMP host = getOnlinePlayer(server, hostUUID);

        if (accept) {
            if (!MindPalaceSharingManager.acceptInvitation(data, player.getUniqueID(), hostUUID)) throw new CommandException("commands.mindpalaces.sharing.noinvitation", hostName);
            data.moveToMindPalace(player, hostUUID);
            player.sendMessage(new TextComponentTranslation("commands.mindpalaces.sharing.accepted", hostName));
            if (host != null) host.sendMessage(new TextComponentTranslation("commands.mindpalaces.sharing.host.accepted", player.getName()));
        } else {
            if (!MindPalaceSharingManager.declineInvitation(data, player.getUniqueID(), hostUUID)) throw new CommandException("commands.mindpalaces.sharing.noinvitation", hostName);
            player.sendMessage(new TextComponentTranslation("commands.mindpalaces.sharing.declined", hostName));
            if (host != null) host.sendMessage(new TextComponentTranslation("commands.mindpalaces.sharing.host.declined", player.getName()));
        }
    }

    private void handleDreamAt(MinecraftServer server, EntityPlayer player, String[] args) throws CommandException {
        if (args.length != 3) throw new CommandException("commands.mindpalaces.invalidusage");
        UUID hostUUID = parseHost(server, args[2]);
        String hostName = getPlayerName(server, hostUUID);
        MindPalaceData data = MindPalaceData.get();
        if (!MindPalaceSharingManager.isGuest(data, player.getUniqueID(), hostUUID)) throw new CommandException("commands.mindpalaces.sharing.notguestof", hostName);

        data.getForPlayer(player, true).setDreamTarget(hostUUID);
        data.moveToMindPalace(player, hostUUID);
        player.sendMessage(new TextComponentTranslation("commands.mindpalaces.sharing.at", hostName));
    }

    private void handleDreamAlone(EntityPlayer player) throws CommandException {
        MindPalaceData data = MindPalaceData.get();
        MindPalace own = data.getForPlayer(player, true);
        boolean inOther = player.dimension == MindPalaces.DIMENSION_ID && own.getVisiting() != null;
        if (own.getDreamTarget() == null && !inOther) throw new CommandException("commands.mindpalaces.sharing.notdreaming");

        own.setDreamTarget(null);
        if (inOther) data.moveToMindPalace(player, null);
        player.sendMessage(new TextComponentTranslation("commands.mindpalaces.sharing.left"));
    }

    private void handleLeave(MinecraftServer server, EntityPlayer player, String[] args) throws CommandException {
        if (args.length != 3) throw new CommandException("commands.mindpalaces.invalidusage");
        UUID hostUUID = parseHost(server, args[2]);
        String hostName = getPlayerName(server, hostUUID);
        MindPalaceData data = MindPalaceData.get();
        if (!MindPalaceSharingManager.isGuest(data, player.getUniqueID(), hostUUID)) throw new CommandException("commands.mindpalaces.sharing.notguestof", hostName);

        MindPalaceSharingManager.removeGuest(data, server, hostUUID, player.getUniqueID());
        player.sendMessage(new TextComponentTranslation("commands.mindpalaces.sharing.leave", hostName));
        EntityPlayerMP host = getOnlinePlayer(server, hostUUID);
        if (host != null) host.sendMessage(new TextComponentTranslation("commands.mindpalaces.sharing.host.left", player.getName()));
    }

    private void handleKick(MinecraftServer server, EntityPlayer player, String[] args) throws CommandException {
        if (args.length != 3) throw new CommandException("commands.mindpalaces.invalidusage");
        MindPalaceData data = MindPalaceData.get();

        if ("all".equals(args[2])) {
            Set<UUID> affected = MindPalaceSharingManager.removeAllGuests(data, server, player.getUniqueID());
            if (affected.isEmpty()) throw new CommandException("commands.mindpalaces.sharing.noguests");
            player.sendMessage(new TextComponentTranslation("commands.mindpalaces.sharing.kickedall"));
            for (UUID guestUUID : affected) {
                EntityPlayerMP guest = getOnlinePlayer(server, guestUUID);
                if (guest != null) guest.sendMessage(new TextComponentTranslation("commands.mindpalaces.sharing.kicked", player.getName()));
            }
            return;
        }

        String targetName = args[2];
        UUID guestUUID = getPlayerUUIDByName(server, targetName);
        if (guestUUID == null) throw new CommandException("commands.generic.player.notFound", targetName);
        if (!MindPalaceSharingManager.removeGuest(data, server, player.getUniqueID(), guestUUID)) throw new CommandException("commands.mindpalaces.sharing.notguest", targetName);

        player.sendMessage(new TextComponentTranslation("commands.mindpalaces.sharing.kicked.specific", targetName));
        EntityPlayerMP guest = getOnlinePlayer(server, guestUUID);
        if (guest != null) guest.sendMessage(new TextComponentTranslation("commands.mindpalaces.sharing.kicked", player.getName()));
    }

    /** Host given by UUID (from the clickable invitation) or name */
    private UUID parseHost(MinecraftServer server, String arg) throws CommandException {
        try {
            return UUID.fromString(arg);
        } catch (IllegalArgumentException e) {
            UUID uuid = getPlayerUUIDByName(server, arg);
            if (uuid == null) throw new CommandException("commands.generic.player.notFound", arg);
            return uuid;
        }
    }

    private void handleExpand(EntityPlayer player, String[] args) throws CommandException {
        if (!player.canUseCommand(2, "mindpalaces.expand")) throw new CommandException("commands.generic.permission");
        if (args.length != 2 || !("wall".equals(args[1]) || "room".equals(args[1]))) throw new CommandException("commands.mindpalaces.expand.invalidusage");
        MindPalaceLayout.Expansion expansion = "wall".equals(args[1]) ? MindPalaceLayout.Expansion.WALL : MindPalaceLayout.Expansion.ROOM;
        MindPalaceLayout.ExpandResult result = MindPalaceData.get().expandAtLook(player, expansion);

        if (result != MindPalaceLayout.ExpandResult.SUCCESS) throw new CommandException(result.getTranslationKey());
        player.sendMessage(new TextComponentTranslation(result.getTranslationKey()));
    }

    private void handleUnlock(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (!sender.canUseCommand(2, "mindpalaces.unlock")) throw new CommandException("commands.generic.permission");
        if (args.length > 2) throw new CommandException("commands.mindpalaces.unlock.invalidusage");
        MindPalaceData data = MindPalaceData.get();

        if (args.length == 2 && "all".equals(args[1])) {
            data.getAllMindPalaces().forEach(MindPalace::unlockTravel);
            sender.sendMessage(new TextComponentTranslation("commands.mindpalaces.unlock.all"));
            return;
        }

        UUID targetUUID;
        String targetName;
        if (args.length == 2) {
            targetName = args[1];
            targetUUID = getPlayerUUIDByName(server, targetName);
            if (targetUUID == null) throw new CommandException("commands.generic.player.notFound", targetName);
        } else {
            if (!(sender instanceof EntityPlayer)) throw new CommandException("commands.mindpalaces.unlock.invalidusage");
            targetName = sender.getName();
            targetUUID = ((EntityPlayer) sender).getUniqueID();
        }

        MindPalace mp = data.getByUUID(targetUUID);
        if (mp == null) throw new CommandException("commands.mindpalaces.unlock.nomp", targetName);
        mp.unlockTravel();
        sender.sendMessage(new TextComponentTranslation("commands.mindpalaces.unlock.success", targetName));
    }

    private void handleAssign(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (!sender.canUseCommand(2, "mindpalaces.assign")) throw new CommandException("commands.generic.permission");
        boolean isNew = args.length >= 3 && "new".equals(args[2]);
        if (args.length != 3 && !(isNew && (args.length == 4 || args.length == 6))) throw new CommandException("commands.mindpalaces.assign.invalidusage");
        if (ConfigHandler.sharing.mpIsShared) throw new CommandException("commands.mindpalaces.assign.globallyshared");

        String targetName = args[1];
        UUID targetUUID = getPlayerUUIDByName(server, targetName);
        if (targetUUID == null) throw new CommandException("commands.generic.player.notFound", targetName);

        MindPalaceData data = MindPalaceData.get();
        MindPalaceLayout layout = isNew ? null : findLayout(sender, data, args[2]);
        int[] size = isNew ? parseSize(args) : null;
        MindPalace mp = data.getOrCreate(targetUUID, targetName);

        if (layout != null && !data.isOwnerless(layout)) {
            int index = data.getLayoutsInLine().indexOf(layout);
            if (layout == mp.getPersonalLayout()) throw new CommandException("commands.mindpalaces.assign.alreadyowned", targetName, index);
            UUID owner = data.getOwner(layout);
            if (owner == null) throw new CommandException("commands.mindpalaces.assign.sharedmp", index);
            throw new CommandException("commands.mindpalaces.assign.owned", index, getPlayerName(server, owner));
        }

        if (isNew) layout = data.createLayout(size[0], size[1], size[2]);
        MindPalaceLayout previous = data.assignLayout(mp, layout);
        List<MindPalaceLayout> line = data.getLayoutsInLine();
        sender.sendMessage(new TextComponentTranslation("commands.mindpalaces.assign.success", targetName, line.indexOf(mp.getPersonalLayout())));
        if (previous != null) sender.sendMessage(new TextComponentTranslation("commands.mindpalaces.assign.previous", line.indexOf(previous)));
    }

    private void handleList(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (!sender.canUseCommand(2, "mindpalaces.assign")) throw new CommandException("commands.generic.permission");
        boolean onlyOwnerless = args.length == 2 && "ownerless".equals(args[1]);
        if (args.length > 2 || (args.length == 2 && !onlyOwnerless)) throw new CommandException("commands.mindpalaces.list.invalidusage");

        MindPalaceData data = MindPalaceData.get();
        List<MindPalaceLayout> line = data.getLayoutsInLine();
        int shown = 0;
        for (int i = 0; i < line.size(); i++) {
            MindPalaceLayout layout = line.get(i);
            boolean ownerless = data.isOwnerless(layout);
            if (onlyOwnerless && !ownerless) continue;

            ITextComponent owner;
            if (ownerless) owner = new TextComponentTranslation("commands.mindpalaces.list.ownerless");
            else {
                UUID ownerUUID = data.getOwner(layout);
                owner = ownerUUID == null ? new TextComponentTranslation("commands.mindpalaces.list.shared") : new TextComponentString(getPlayerName(server, ownerUUID));
            }
            BlockPos pos = layout.getMainRoom().getMin();
            sender.sendMessage(new TextComponentTranslation("commands.mindpalaces.list.entry", i, owner, pos.getX(), pos.getY(), pos.getZ(), layout.getRoomCount()));
            shown++;
        }
        if (shown == 0) sender.sendMessage(new TextComponentTranslation(onlyOwnerless ? "commands.mindpalaces.list.noownerless" : "commands.mindpalaces.list.empty"));
    }

    /** Size of a new mind palace: the configured one, a single number for a cube, or x y z */
    private int[] parseSize(String[] args) throws CommandException {
        if (args.length == 3) return new int[]{ConfigHandler.layout.sizeX, ConfigHandler.layout.sizeY, ConfigHandler.layout.sizeZ};
        if (args.length == 4) {
            int size = CommandBase.parseInt(args[3], 2, 254);
            return new int[]{size, size, size};
        }
        return new int[]{CommandBase.parseInt(args[3], 1), CommandBase.parseInt(args[4], 2, 254), CommandBase.parseInt(args[5], 1)};
    }

    /** The mind palace the sender stands in for "here", otherwise the one at the given index in the line */
    private MindPalaceLayout findLayout(ICommandSender sender, MindPalaceData data, String arg) throws CommandException {
        if ("here".equals(arg)) {
            MindPalaceLayout layout = null;
            if (sender instanceof EntityPlayer && ((EntityPlayer) sender).dimension == MindPalaces.DIMENSION_ID)
                layout = data.getLayoutAt(sender.getPosition());
            if (layout == null) throw new CommandException("commands.mindpalaces.assign.notinmp");
            return layout;
        }

        List<MindPalaceLayout> line = data.getLayoutsInLine();
        int index = CommandBase.parseInt(arg, 0);
        if (index >= line.size()) throw new CommandException("commands.mindpalaces.assign.noindex", index, line.size() - 1);
        return line.get(index);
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
        return MindPalaceSharingManager.getPlayerName(server, playerUUID);
    }

    @Override
    public boolean checkPermission(@Nonnull MinecraftServer server, @Nonnull ICommandSender sender) {
        return sender instanceof EntityPlayer || sender.canUseCommand(2, "mindpalaces.unlock") || sender.canUseCommand(2, "mindpalaces.assign"); // Level 0 - all players, console for unlock, assign and list
    }

    @Override
    @Nonnull
    public List<String> getTabCompletions(@Nonnull MinecraftServer server, @Nonnull ICommandSender sender, String[] args, @Nullable BlockPos targetPos) {
        if (args.length == 1) {
            if (sender.canUseCommand(2, "mindpalaces.expand")) {
                return CommandBase.getListOfStringsMatchingLastWord(args, "dream", "expand", "unlock", "assign", "list");
            }
            return CommandBase.getListOfStringsMatchingLastWord(args, "dream");
        } else if (args.length == 2) {
            if ("dream".equals(args[0]) && MindPalaceSharingManager.canUseCommands(sender)) {
                return CommandBase.getListOfStringsMatchingLastWord(args, "with", "allow", "reject", "at", "alone", "leave", "kick");
            } else if ("expand".equals(args[0]) && sender.canUseCommand(2, "mindpalaces.expand")) {
                return CommandBase.getListOfStringsMatchingLastWord(args, "wall", "room");
            } else if ("unlock".equals(args[0]) && sender.canUseCommand(2, "mindpalaces.unlock")) {
                List<String> options = new ArrayList<>(Arrays.asList(server.getOnlinePlayerNames()));
                options.add("all");
                return CommandBase.getListOfStringsMatchingLastWord(args, options);
            } else if ("assign".equals(args[0]) && sender.canUseCommand(2, "mindpalaces.assign")) {
                return CommandBase.getListOfStringsMatchingLastWord(args, server.getOnlinePlayerNames());
            } else if ("list".equals(args[0]) && sender.canUseCommand(2, "mindpalaces.assign")) {
                return CommandBase.getListOfStringsMatchingLastWord(args, "ownerless");
            }
        }
        else if (args.length == 3) {
            if ("assign".equals(args[0]) && sender.canUseCommand(2, "mindpalaces.assign")) {
                return CommandBase.getListOfStringsMatchingLastWord(args, "new", "here");
            }
            if ("dream".equals(args[0]) && sender instanceof EntityPlayer && MindPalaceSharingManager.canUseCommands(sender)) {
                MindPalaceData data = MindPalaceData.get();
                UUID self = ((EntityPlayer) sender).getUniqueID();
                switch (args[1]) {
                    case "with": return CommandBase.getListOfStringsMatchingLastWord(args, server.getOnlinePlayerNames());
                    case "allow": case "reject": return CommandBase.getListOfStringsMatchingLastWord(args, getNames(server, MindPalaceSharingManager.getPendingHosts(data, self)));
                    case "at": case "leave": return CommandBase.getListOfStringsMatchingLastWord(args, getNames(server, MindPalaceSharingManager.getHosts(data, self)));
                    case "kick":
                        List<String> options = getNames(server, MindPalaceSharingManager.getGuests(data, self));
                        options.add("all");
                        return CommandBase.getListOfStringsMatchingLastWord(args, options);
                }
            }
        }
        else if (args.length <= 6 && "assign".equals(args[0]) && "new".equals(args[2]) && sender.canUseCommand(2, "mindpalaces.assign")) {
            int[] defaults = {ConfigHandler.layout.sizeX, ConfigHandler.layout.sizeY, ConfigHandler.layout.sizeZ};
            return CommandBase.getListOfStringsMatchingLastWord(args, String.valueOf(defaults[args.length - 4]));
        }
        return Collections.emptyList();
    }

    @Override
    public boolean isUsernameIndex(@Nonnull String[] args, int index) {
        return index == 2 && args.length > 1 && "with".equals(args[1]);
    }

    private List<String> getNames(MinecraftServer server, Collection<UUID> uuids) {
        List<String> names = new ArrayList<>();
        for (UUID uuid : uuids) names.add(getPlayerName(server, uuid));
        return names;
    }

    @Override
    public int compareTo(ICommand other) {
        return this.getName().compareTo(other.getName());
    }
}