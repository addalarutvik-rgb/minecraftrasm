# Glowify for Fabric 1.21.11

[Download Glowify 1.0.1](https://raw.githubusercontent.com/addalarutvik-rgb/minecraftrasm/main/downloads/glowify-1.0.1.jar)

Remove the previous mod JAR. Put Glowify and Fabric API for Minecraft 1.21.11 in your client’s mods folder. Launch with Fabric Loader and Java 21.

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
