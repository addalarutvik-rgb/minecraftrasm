package dev.glowify.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GlowRulesTest {
    @Test void unglowExcludesOnlyTheMatchingSubsetAndCanBeReenabled() {
        var rules = new GlowRules();
        rules.set("players", 0xFF0000, null);
        rules.remove("glowifyore");
        assertNull(rules.color(key -> true));
        assertEquals(0xFF0000, rules.color(key -> key.equals("players")));
        rules.set("glowifyore", 0x0000FF, null);
        assertEquals(0x0000FF, rules.color(key -> true));
    }
    @Test void teamColorUpdatesAllMembersWithoutAffectingOtherRules() {
        var rules = new GlowRules();
        rules.set("glowifyore", null, "hiphop");
        rules.set("alex", null, "hiphop");
        rules.set("creeper", 0x00FF00, null);
        rules.colorTeam("hiphop", 0x0000FF);
        assertEquals(0x0000FF, rules.color(key -> key.equals("glowifyore")));
        assertEquals(0x0000FF, rules.color(key -> key.equals("alex")));
        assertEquals(0x00FF00, rules.color(key -> key.equals("creeper")));
        rules.removeTeam("hiphop");
        assertNull(rules.color(key -> key.equals("glowifyore")));
        assertNull(rules.color(key -> key.equals("alex")));
        assertEquals(0x00FF00, rules.color(key -> key.equals("creeper")));
    }
    @Test void latestMatchingCommandWins() {
        var rules = new GlowRules();
        rules.set("type:creeper", 0x00FF00, null);
        rules.remove("hostile");
        assertNull(rules.color(key -> true));
        rules.set("type:creeper", 0xFF0000, null);
        assertEquals(0xFF0000, rules.color(key -> true));
    }
    @Test void removingTeamOverridesALaterAllPlayersRule() {
        var rules = new GlowRules();
        rules.set("glowifyore", null, "hiphop");
        rules.set("players", 0xFF0000, null);
        rules.removeTeam("hiphop");
        assertNull(rules.color(key -> true));
        assertEquals(0xFF0000, rules.color(key -> key.equals("players")));
    }
    @Test void movingMemberToNewTeamAndResetDoNotLeaveOldColor() {
        var rules = new GlowRules();
        rules.set("glowifyore", null, "team1");
        rules.set("glowifyore", null, "hiphop");
        rules.colorTeam("team1", 0xFF0000);
        assertEquals(0xFFFFFF, rules.color(key -> true));
        rules.colorTeam("hiphop", 0x0000FF);
        assertEquals(0x0000FF, rules.color(key -> true));
        rules.clear();
        assertNull(rules.color(key -> true));
        assertTrue(rules.teams().isEmpty());
    }
}
