package forge.ai;

import forge.game.Game;
import forge.game.card.Card;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.zone.ZoneType;

import org.testng.AssertJUnit;
import org.testng.annotations.Test;

/** Cataclysmic Gearhulk and Run Away Together, freed from AI:RemoveDeck:All. */
public class FreedCardsAiTest extends AITest {

    private Player ai;
    private Player opp;

    private Game setUp(String card) {
        Game game = initAndCreateGame();
        ai = game.getPlayers().get(1);
        opp = game.getPlayers().get(0);
        for (int i = 0; i < 30; i++) {
            addCardToZone("Island", ai, ZoneType.Library);
            addCardToZone("Island", opp, ZoneType.Library);
        }
        addCardToZone(card, ai, ZoneType.Hand);
        return game;
    }

    private void play(Game game) {
        game.getPhaseHandler().devModeSet(PhaseType.MAIN1, ai);
        game.getAction().checkStateEffects(true);
        playUntilPhase(game, PhaseType.END_OF_TURN);
    }

    @Test
    public void gearhulkWhenOpponentIsWideKeepsOurSecondCreature() {
        Game game = setUp("Cataclysmic Gearhulk");
        addCards("Plains", 5, ai);
        addCard("Grizzly Bears", ai);
        addCards("Hill Giant", 4, opp);
        addCard("Sol Ring", opp);
        addCard("Mind Stone", opp);
        addCard("Glorious Anthem", opp);
        addCard("Honor of the Pure", opp);
        play(game);
        AssertJUnit.assertEquals(1, countCardsWithName(game, "Cataclysmic Gearhulk", ZoneType.Battlefield));
        AssertJUnit.assertEquals("the Gearhulk is the artifact, the Bears stay as the creature", 1,
                countCardsWithName(game, "Grizzly Bears", ZoneType.Battlefield));
        AssertJUnit.assertEquals(1, countCardsWithName(game, "Hill Giant", ZoneType.Battlefield));
    }

    @Test
    public void gearhulkStaysInHandWhenWeAreWide() {
        Game game = setUp("Cataclysmic Gearhulk");
        addCards("Plains", 5, ai);
        addCards("Hill Giant", 4, ai);
        addCard("Sol Ring", ai);
        addCard("Glorious Anthem", ai);
        addCard("Grizzly Bears", opp);
        play(game);
        AssertJUnit.assertEquals(1, countCardsWithName(game, "Cataclysmic Gearhulk", ZoneType.Hand));
        AssertJUnit.assertEquals(4, countCardsWithName(game, "Hill Giant", ZoneType.Battlefield));
    }

    @Test
    public void runAwayTogetherReturnsOurEtbCreatureAndTheirBest() {
        Game game = setUp("Run Away Together");
        addCards("Island", 3, ai);
        addCard("Mulldrifter", ai);
        addCard("Grizzly Bears", ai);
        addCard("Craw Wurm", opp);
        play(game);
        AssertJUnit.assertEquals(1, countCardsWithName(game, "Mulldrifter", ZoneType.Hand));
        AssertJUnit.assertEquals(1, countCardsWithName(game, "Craw Wurm", ZoneType.Hand));
        AssertJUnit.assertEquals(1, countCardsWithName(game, "Grizzly Bears", ZoneType.Battlefield));
    }

    @Test
    public void runAwayTogetherKeptWithoutAGoodPair() {
        Game game = setUp("Run Away Together");
        addCards("Island", 3, ai);
        addCard("Craw Wurm", ai);
        addCard("Grizzly Bears", opp);
        play(game);
        AssertJUnit.assertEquals(1, countCardsWithName(game, "Run Away Together", ZoneType.Hand));
    }
}
