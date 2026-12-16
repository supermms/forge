package forge.ai;

import forge.game.Game;
import forge.game.card.Card;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.zone.ZoneType;

import org.testng.AssertJUnit;
import org.testng.annotations.Test;

/** Cheap cantrips are cast for the prowess and spell-cast triggers they feed (Monges Binho, Elsha). */
public class SpellslingerAiTest extends AITest {

    private Game setUp(String payoff, String spell) {
        Game game = initAndCreateGame();
        Player ai = game.getPlayers().get(1);
        Player opp = game.getPlayers().get(0);
        addCard("Grizzly Bears", opp);
        Card c = addCard(payoff, ai);
        c.setSickness(false);
        addCards("Island", 1, ai);
        addCards("Mountain", 1, ai);
        addCards("Plains", 1, ai);
        addCardToZone(spell, ai, ZoneType.Hand);
        for (int i = 0; i < 30; i++) {
            addCardToZone("Island", ai, ZoneType.Library);
            addCardToZone("Island", opp, ZoneType.Library);
        }
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
        game.getAction().checkStateEffects(true);
        return game;
    }

    @Test
    public void expediteIsCastWithYoungPyromancer() {
        Game game = setUp("Young Pyromancer", "Expedite");
        playUntilPhase(game, PhaseType.CLEANUP);
        AssertJUnit.assertEquals(0, countCardsWithName(game, "Expedite", ZoneType.Hand));
        AssertJUnit.assertEquals("Young Pyromancer made a token", 1,
                countCardsWithName(game, "Elemental Token", ZoneType.Battlefield));
    }

    @Test
    public void defiantStrikeIsCastWithElsha() {
        Game game = setUp("Elsha, Threefold Master", "Defiant Strike");
        playUntilPhase(game, PhaseType.CLEANUP);
        AssertJUnit.assertEquals(0, countCardsWithName(game, "Defiant Strike", ZoneType.Hand));
    }

    @Test
    public void noPayoffKeepsTheCantrip() {
        Game game = setUp("Grizzly Bears", "Expedite");
        playUntilPhase(game, PhaseType.CLEANUP);
        AssertJUnit.assertEquals(1, countCardsWithName(game, "Expedite", ZoneType.Hand));
    }

    @Test
    public void payoffDetection() {
        Game game = setUp("Guttersnipe", "Opt");
        Player ai = game.getPlayers().get(1);
        AssertJUnit.assertTrue(SpellslingerAi.hasPayoff(ai));
        Game other = setUp("Grizzly Bears", "Opt");
        AssertJUnit.assertFalse(SpellslingerAi.hasPayoff(other.getPlayers().get(1)));
    }
}
