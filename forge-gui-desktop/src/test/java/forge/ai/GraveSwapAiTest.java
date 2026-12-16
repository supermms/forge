package forge.ai;

import forge.game.Game;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.zone.ZoneType;

import org.testng.AssertJUnit;
import org.testng.annotations.Test;

/** Tortured Existence: discard a creature card to return a creature card from the graveyard to hand. */
public class GraveSwapAiTest extends AITest {

    private Player setUp(Game game, String inHand, String inGrave) {
        Player ai = game.getPlayers().get(1);
        addCard("Tortured Existence", ai);
        addCards("Swamp", 2, ai);
        addCardToZone(inHand, ai, ZoneType.Hand);
        addCardToZone(inGrave, ai, ZoneType.Graveyard);
        return ai;
    }

    private void playOpponentsEndStep(Game game) {
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, game.getPlayers().get(0));
        game.getAction().checkStateEffects(true);
        playUntilPhase(game, PhaseType.CLEANUP);
    }

    /** A seven-drop with two lands is stuck in hand: it goes to the graveyard for a two-drop the AI can cast. */
    @Test
    public void stuckCreatureIsSwapped() {
        Game game = initAndCreateGame();
        setUp(game, "Sepulchral Primordial", "Walking Corpse");
        playOpponentsEndStep(game);

        AssertJUnit.assertEquals(1, countCardsWithName(game, "Sepulchral Primordial", ZoneType.Graveyard));
        AssertJUnit.assertEquals(1, countCardsWithName(game, "Walking Corpse", ZoneType.Hand));
    }

    /** Swapping a creature for an equal one gains nothing without a payoff. */
    @Test
    public void noSwapWithoutGain() {
        Game game = initAndCreateGame();
        setUp(game, "Walking Corpse", "Walking Corpse");
        playOpponentsEndStep(game);

        AssertJUnit.assertEquals(1, countCardsWithName(game, "Walking Corpse", ZoneType.Hand));
        AssertJUnit.assertEquals(1, countCardsWithName(game, "Walking Corpse", ZoneType.Graveyard));
    }

    /** With Sefris out the discard ventures into the dungeon, so the even swap is worth it. */
    @Test
    public void sefrisMakesTheDiscardPay() {
        Game game = initAndCreateGame();
        Player ai = setUp(game, "Walking Corpse", "Walking Corpse");
        AssertJUnit.assertFalse(GraveSwapAi.discardPaysOff(ai));
        addCard("Sefris of the Hidden Ways", ai);
        AssertJUnit.assertTrue(GraveSwapAi.discardPaysOff(ai));
        playOpponentsEndStep(game);

        AssertJUnit.assertEquals("the creature card went to the graveyard and the other came back", 1,
                countCardsWithName(game, "Walking Corpse", ZoneType.Hand));
        AssertJUnit.assertTrue("Sefris ventured", ai.getCardsIn(ZoneType.Command).anyMatch(c -> c.getType().isDungeon()));
    }

    /** Big creatures in the graveyard stay there for reanimation: nothing castable to return, no swap. */
    @Test
    public void uncastableTargetsStayInGraveyard() {
        Game game = initAndCreateGame();
        setUp(game, "Sepulchral Primordial", "Sun Titan");
        playOpponentsEndStep(game);

        AssertJUnit.assertEquals(1, countCardsWithName(game, "Sun Titan", ZoneType.Graveyard));
        AssertJUnit.assertEquals(1, countCardsWithName(game, "Sepulchral Primordial", ZoneType.Hand));
    }
}
