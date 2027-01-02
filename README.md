# Glowify for Fabric 1.21.11

[Download Glowify 1.9.0](https://github.com/addalarutvik-rgb/minecraftrasm/releases/download/glowify-v1.9.0/glowify-1.9.0.jar)

Remove the previous mod JAR. Put Glowify and Fabric API for Minecraft 1.21.11 in your client’s mods folder. Launch with Fabric Loader and Java 21.

## Rerun

1. Run `/rerun` and select the indicated empty hotbar slot. This slimeball is a client-side control and stays out of inventory transactions.
2. Stand still on a solid block and right-click the slimeball. You control a second local Survival player with your skin while your original player stays in place. The practice player is visible only on your client and disappears on replay or cancellation. The action bar updates the runtime in ticks every 20 game ticks.
3. Move, look, jump, sprint and sneak. You can select another slot for attack or use actions. Right-click with a block to place a temporary practice block. Playback can use real items and change the world.
4. Select the slimeball and right-click again to return to the original view and replay. When the last frame finishes, the control stays until you land. A 30-second landing timeout leaves it available for another attempt.

`/rerun cancel` during recording restores your view and keeps the slimeball. Run it while idle to remove the control. During playback it aborts and removes the control immediately. Death, changing worlds or disconnecting also clears the active run.

Press your normal inventory key (default **E**) during practice to manage your real inventory. Inventory changes are immediate and are not repeated by playback. If you fill the control’s slot, it moves to another empty slot. If the entire hotbar is full, free a slot to get the control back.

Practice uses Minecraft player movement with Survival abilities. Your real game mode stays unchanged. Fluids, unusual surfaces, effects and server corrections can change the outcome. Playback uses the current world and hotbar. Inventory screens and chat are outside the recording. Recordings last up to one hour.

### Practicing block placement

Select an empty slot and run `/gi dirt 64`, then run `/rerun`. Start with the slimeball, switch to dirt, and place blocks as you move. Switch back to the slimeball and right-click to replay. Practice blocks disappear first and the original count is restored. Three successful placements leave 61 dirt after playback. The same steps work with `/rerun macro` to save the run.

Use real hotbar blocks for real placements during replay. Ghost items always stay local. For saved runs, put the same kind of block (real or ghost) in the recorded slot. Positions are relative to the starting block. Use a matching starting position, terrain and hotbar for the closest replay. The guard skips unavailable stacks, obstructed faces and out-of-reach clicks. Server permissions and movement corrections still apply. Practice supports single blocks placed into air with the main hand, not full multi-block structures.

### Saved reruns

Run `/rerun macro`, then right-click the magma cream to start practice. Right-click the same control again to save a timestamped recording without playing it. The regular `/rerun` slimeball still replays immediately. Both modes show the ghost’s XYZ to three decimal places and yaw and pitch to one decimal place during practice only. Open `/rerun menu` → **Ghost HUD**, enter a color such as `#00FFFF`, and choose **Move HUD**. Click or drag the sample into place, release, then choose **Save**. Settings persist between sessions. The runtime counter is cosmetic. Mouse turns update independently of the counter.

Run `/rerun menu` to browse your recordings. **Edit** changes the name, **Delete** asks for confirmation and **Play** repeats the saved inputs from your current position with the recorded viewing angles. You stay in the current world. Check your hotbar and surroundings before playback because recorded attacks and item uses are real during replay. Use `/rerun cancel` to interrupt playback.

Recordings are stored locally in `config/glowify/reruns` under the active game directory. Each file contains inputs, viewing angles and relative placement targets, without absolute starting coordinates or server information.

To upgrade, replace only the mod JAR. Saved runs use the same folder across releases. Each version makes one local ZIP snapshot in `config/glowify/rerun-backups` on its first startup with existing runs. Deleted runs may remain in earlier snapshots. To recover a run, close Minecraft and extract the desired .rerun file into `config/glowify/reruns`. If you switch game directories or Lunar profiles, copy the `config/glowify` folder to the new game directory.

## Color avoidance

Use `/nocolor green` before reaching a hazard. Choose any of the 16 dye colors with Tab, including `lime`, `light_blue` and `light_gray`. Use `/nocolor blue red lime` or `/nocolor blue, red, lime` for multiple colors. Each valid list replaces the current selection. Run `/nocolor` to check the setting or `/nocolor off` to disable it. Disconnecting resets it.

When you jump toward a raised forbidden block, the guard keeps a side barrier in place unless your current speed and jump arc predict that your entire hitbox will clear it. Changing direction or slowing midair can invalidate that prediction.

The client keeps a 0.025-block gap around matching surfaces and cobwebs. You can slide along a wall or manually jump across hazards. For a single ground-level cobweb, try a straight sprint jump with about 1½ blocks of space between your leading edge and the web. Jump before the guard stops you. Wider or stacked webs can require a different route.

Dye names take priority over Minecraft map colors, which approximate natural blocks. Custom textures and server rules may differ. This only limits local movement. It cannot undo existing contact, prevent teleports or server corrections, or guarantee survival on a missed landing. Use it where permitted.

## Ghost items

Use `/gi <item> [count]` with a registry ID and a count from 1 to 64 (default 1). Tab completes item IDs. Select an empty hotbar slot first, or switch to the free slot named in chat.

- `/gi egg` gives a local throwable egg. Snowballs, blue eggs and brown eggs also work.
- `/gi dirt 64` gives 64 local blocks. Right-click a block face to place one in adjacent air. Placement previews a single block, so complex structures such as doors may look incomplete.
- `/gi minecraft:diamond_sword` shows a sword in the hotbar and first-person hand. Items without placement or throwing behavior are previews.
- `/gi clear` removes all ghost stacks, projectiles and placed blocks. Death, world changes and disconnects also clear them.

Ghosts are visible only to you. They don't enter inventory screens or grant server items. A real item entering the slot takes priority. Server updates can undo ghost placements. Don't rely on ghost blocks to prevent falls.

## Glow commands

Run `/glow` or `/unglow` without arguments to display usage. In Lunar, check the active Fabric profile’s game log for `Glowify client initialized` at startup and `Glowify registering` after joining a world.

Commands run locally and succeed silently. Rules reset on disconnect. They leave vanilla glow and server teams unchanged.

| Command | Effect |
| --- | --- |
| `/glow players red` | Outline players in red. Also accepts `@a`. |
| `/unglow player Alex` | Exclude Alex from the group. |
| `/glow Alex #33CCFF` | Give online player Alex a custom color. Use `player Alex` to force a player lookup. |
| `/glow hostile` | Outline hostile mobs in white. Also accepts `hostiles`, `passive` and `passives` for their respective groups. |
| `/glow minecraft:creeper green` | Color an entity type. The minecraft namespace is optional. |
| `/glow only zombie gold` | Clear all rules and teams first. Works with any target. |
| `/glow Alex scouts` | Create or join a local team. Add more targets with the same team name. |
| `/glow scouts blue` | Recolor every team member. |
| `/unglow scouts` | Remove the team and exclude its members. |
| `/unglow creeper` | Exclude a type. Any target can be excluded. |
| `/unglow clear` | Reset everything. Both commands accept `off` or `clear`. |

The latest matching rule wins. Use Minecraft color names or #RRGGBB. Team names take 1–32 letters, digits, underscores or hyphens. Choose a name distinct from targets, colors and command keywords.

Build and run the rule tests with `./gradlew clean build`. The client JAR is in `build/libs/`.
