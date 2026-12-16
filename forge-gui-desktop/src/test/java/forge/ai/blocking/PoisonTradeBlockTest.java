package forge.ai.blocking;

import forge.ai.PlayerControllerAi;
import forge.ai.simulation.SimulationTest;
import forge.game.Game;
import forge.game.card.Card;
import forge.game.combat.Combat;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import org.testng.AssertJUnit;
import org.testng.annotations.Test;

/**
 * In a 40-life game each poison counter is worth four life: the AI should be willing to trade a small creature for a
 * small infect attacker long before it has seven poison counters, and keep ignoring a vanilla attacker of that size.
 */
public class PoisonTradeBlockTest extends SimulationTest {

    private int trades(String attackerName, String blockerName, int poison, int tries) {
        int n = 0;
        for (int i = 0; i < tries; i++) {
            Game game = initAndCreateGame();
            Player attacker = game.getPlayers().get(1);
            Player defender = game.getPlayers().get(0);
            defender.setStartingLife(40);
            defender.setLife(40, null);
            defender.setPoisonCounters(poison, null);
            Card blocker = addCard(blockerName, defender);
            blocker.setSickness(false);
            Card att = addCard(attackerName, attacker);
            att.setSickness(false);
            // the infect deck goes wide: it has more creatures than the defender
            addCard("Plague Myr", attacker).setSickness(false);
            game.getPhaseHandler().devModeSet(PhaseType.COMBAT_DECLARE_ATTACKERS, attacker);
            game.getAction().checkStateEffects(true);
            Combat combat = new Combat(attacker);
            combat.addAttacker(att, defender);
            ((PlayerControllerAi) defender.getController()).getAi().declareBlockersFor(defender, combat);
            n += combat.getBlockers(att).size();
        }
        return n;
    }

    @Test
    public void tradesWithInfectAtLowPoison() {
        int n = trades("Plague Myr", "Merfolk Looter", 3, 30);
        AssertJUnit.assertTrue("should trade some of the time at 3 poison, traded " + n + "/30", n >= 5);
    }

    /** a bigger blocker still trades with a toxic attacker: its power is not what the poison costs */
    @Test
    public void biggerBlockerTradesWithToxic() {
        int n = trades("Blightbelly Rat", "Woe Strider", 4, 30);
        AssertJUnit.assertTrue("Woe Strider should trade with Blightbelly Rat at 4 poison, traded " + n + "/30", n >= 5);
    }

    @Test
    public void biggerBlockerIgnoresVanilla() {
        int n = trades("Grizzly Bears", "Woe Strider", 4, 30);
        AssertJUnit.assertEquals("a 2/2 that hits for life is still no reason to trade a 3/2 at 40 life", 0, n);
    }

    @Test
    public void stillIgnoresVanillaOfTheSameSize() {
        int n = trades("Savannah Lions", "Merfolk Looter", 3, 30);
        AssertJUnit.assertEquals("a 2/1 that hits for life is no reason to trade at 40 life", 0, n);
    }
}
