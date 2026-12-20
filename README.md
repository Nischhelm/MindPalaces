# Mind Palaces

_Even a bedrock box can be a palace if you start dreaming..._

**Adds a custom dimension in which each player gets their own small bedrock box they can use.**

You travel to the dimension when sleeping in any dimension having a clock in hand. You get back by sleeping in your Mind Palace, or after staying there for the whole night.

Everything is configurable, so

*   The size of the Mind Palace (default 5x5x5)
*   What item you need to hold to enter the Mind Palace
*   How long you are allowed to stay for
*   What dimensions you cannot travel to your Mind Palace from
*   How far and in which ways Mind Palaces can be expanded
*   and a few other less important ones

This mod was mainly done to escape the parasites from Scape and Run: Parasites for a moment to be able to upgrade gear and sort the inventory in safety. But ofc this mod can be used for various things.

Its kinda like an Ender Chest just as a Dimension, just a custom area only you can enter and personalise.

To ensure the privateness of your Mind Palace, i added a few anti-griefing mechanisms. Might need more in the future.

*   The bedrock walls will regenerate every x ticks
*   Players in survival will always teleport back into the Mind Palace they are dreaming in if they find a way to leave it
*   There is no way of have any living entities inside the whole dimension (config option)
*   Explosions are disabled in the whole dimension

## Expanding your Mind Palace

Mind Palaces can grow with two upgrade items. Use them on a wall of your own Mind Palace:

*   **Mind Palace Wall Upgrade** (`mindpalaces:wall_upgrade`): pushes the wall out by one block. Depending on the config, the whole wall moves or only the base sized section you used it on.
*   **Mind Palace Room Upgrade** (`mindpalaces:room_upgrade`): adds a new room behind the wall, connected by a tunnel.

The items have no recipes, modpacks add them as they see fit. The item is only used up if the Mind Palace actually expanded. Guests can't expand the Mind Palace they are visiting.

How far Mind Palaces can grow is limited in the `layout.expansion` and `layout.placement` config categories: max amount of rooms, max amount of wall pushes, max room size and how far Mind Palaces can grow sideways.

## Dream Journals

Crafted from paper, an ink sac and a feather, a **Dream Journal** (`mindpalaces:dream_journal`) is signed by whoever crafts it. Journals without a signer, like from autocrafting, get signed by using them.

Anyone holding a journal in their other hand while traveling to their Mind Palace dreams in the signer's Mind Palace instead. Journals work any number of times and for anyone holding them, so only hand them to people you trust. The signer can still remove anyone from their Mind Palace with `/mindpalaces dream kick`.

## Commands

### Sharing

`/mindpalaces dream ...` lets players share their Mind Palace. Players can be guests in several Mind Palaces at once. These commands need op level 2 by default, set `Dream Command Op Level` in the `sharing` config category to 0 to allow them for everyone. Dream Journals work regardless.

*   `with <player>`: invite a player, they get a clickable accept/decline message
*   `allow <host>` / `reject <host>`: accept or decline an invitation. Accepting makes you dream in the host's Mind Palace from now on
*   `at <host>`: dream in that host's Mind Palace from now on
*   `alone`: dream in your own Mind Palace again, without losing access to the others
*   `leave <host>`: stop being a guest in that host's Mind Palace
*   `kick <player|all>`: remove guests from your Mind Palace, including players who came in with a Dream Journal

Choosing a different Mind Palace while in the Mind Palace dimension moves you there right away.

### Admin (op)

*   `/mindpalaces expand <wall|room>`: expands the Mind Palace at the wall you are looking at, like the upgrade items
*   `/mindpalaces unlock [player|all]`: lets players enter their Mind Palace again right away, for example after the world time was set back with `/time set`
*   `/mindpalaces list [ownerless]`: lists all Mind Palaces, or only the owner-less ones, with their number, owner, position and room count
*   `/mindpalaces assign <player> <new [size|sizeX sizeY sizeZ]|here|number>`: gives the player a new Mind Palace (of the configured size, or the given one as base size for its rooms), the owner-less one you stand in, or the owner-less one with that number from `/mindpalaces list`. Their previous Mind Palace becomes owner-less, nothing in it gets lost, and it can be assigned to someone else later

## CraftTweaker

`mods.mindpalaces.TeleportUtil`

*   `teleportPlayer(IPlayer player, bool toMp, @Optional(true) bool hasTimeLimit)`: teleports the player to their Mind Palace or back to where they came from

`mods.mindpalaces.Expansion`

*   `pushWall(IPlayer player)`, `addRoom(IPlayer player)`: expand the Mind Palace the player is in at the wall they are looking at, like the upgrade items. Return `"success"` or why it failed: `"not_in_mp"`, `"not_owner"`, `"not_a_wall"`, `"no_space"`, `"blocked"`, `"too_many_rooms"`, `"too_many_wall_pushes"` or `"room_too_large"`
*   `getRoomCount(IPlayer player)`: how many rooms the player's own Mind Palace has, including the first one
*   `getWallPushes(IPlayer player)`, `setWallPushes(IPlayer player, int wallPushes)`: how often the walls of the player's own Mind Palace were pushed out. Lower it to allow more pushes than the config limit

```js
import mods.mindpalaces.Expansion;

// e.g. in an item right click event
if (Expansion.addRoom(player) != "success") player.sendMessage("No room for a new room here");
```
