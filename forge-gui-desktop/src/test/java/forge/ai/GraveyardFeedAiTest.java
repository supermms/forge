package forge.ai;

import forge.ai.ability.GraveyardFeed;
import forge.game.Game;
import forge.game.card.Card;
import forge.game.card.CardCollection;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.zone.ZoneType;

import org.testng.AssertJUnit;
import org.testng.annotations.Test;

/** Sefris of the Hidden Ways ventures once a turn when a creature card goes to the graveyard: the AI feeds it. */
public class GraveyardFeedAiTest extends AITest {

    private Player ai;
    private Player opp;

    private Game setUp(boolean sefris) {
        Game game = initAndCreateGame();
        ai = game.getPlayers().get(1);
        opp = game.getPlayers().get(0);
        for (int i = 0; i < 30; i++) {
            addCardToZone("Island", ai, ZoneType.Library);
            addCardToZone("Island", opp, ZoneType.Library);
        }
        addCards("Swamp", 3, ai);
        if (sefris) {
            addCard("Sefris of the Hidden Ways", ai);
        }
        return game;
    }

    private AiController aic() {
        return ((PlayerControllerAi) ai.getController()).getAi();
    }

    private CardCollection hand() {
        return new CardCollection(ai.getCardsIn(ZoneType.Hand));
    }

    @Test
    public void lootThrowsAwayACreatureWhileSefrisCanVenture() {
        Game game = setUp(true);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
        addCardToZone("Island", ai, ZoneType.Hand);
        addCardToZone("Island", ai, ZoneType.Hand);
        addCardToZone("Island", ai, ZoneType.Hand);
        addCardToZone("Island", ai, ZoneType.Hand);
        addCardToZone("Hill Giant", ai, ZoneType.Hand);
        AssertJUnit.assertTrue(GraveyardFeed.pending(ai));
        CardCollection d = aic().getCardsToDiscard(1, 1, hand(), null);
        AssertJUnit.assertEquals(1, d.size());
        AssertJUnit.assertTrue("a creature card goes, to venture", d.getFirst().isCreature());
    }

    @Test
    public void discardIsNormalWithoutSefris() {
        Game game = setUp(false);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
        for (int i = 0; i < 4; i++) {
            addCardToZone("Island", ai, ZoneType.Hand);
        }
        addCardToZone("Hill Giant", ai, ZoneType.Hand);
        AssertJUnit.assertFalse(GraveyardFeed.pending(ai));
        CardCollection d = aic().getCardsToDiscard(1, 1, hand(), null);
        AssertJUnit.assertFalse("an extra land goes", d.getFirst().isCreature());
    }

    @Test
    public void looterWaitsForTheEndOfTheTurn() {
        Game game = setUp(true);
        Card looter = addCard("Merfolk Looter", ai);
        looter.setSickness(false);
        addCardToZone("Hill Giant", ai, ZoneType.Hand);
        addCardToZone("Island", ai, ZoneType.Hand);
        final forge.game.spellability.SpellAbility loot = looter.getSpellAbilities().stream()
                .filter(s -> s.getApi() == forge.game.ability.ApiType.Draw).findFirst().get();
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
        AssertJUnit.assertEquals(Boolean.FALSE, GraveyardFeed.lootTiming(ai, loot));
        game.getPhaseHandler().devModeSet(PhaseType.END_OF_TURN, ai);
        AssertJUnit.assertEquals(Boolean.TRUE, GraveyardFeed.lootTiming(ai, loot));
        game.getPhaseHandler().devModeSet(PhaseType.END_OF_TURN, opp);
        AssertJUnit.assertEquals(Boolean.TRUE, GraveyardFeed.lootTiming(ai, loot));
    }

    /** At the opponent's end step Viscera Seer gives up the small creature card, not the token: Sefris ventures. */
    @Test
    public void visceraSeerFeedsSefrisAtTheEndOfTheOpponentsTurn() {
        Game game = setUp(true);
        addCard("Viscera Seer", ai);
        addCard("Stitcher's Supplier", ai);
        addToken("b_2_2_zombie", ai);
        addCard("Hill Giant", opp);
        game.getPhaseHandler().devModeSet(PhaseType.END_OF_TURN, opp);
        game.getAction().checkStateEffects(true);
        AssertJUnit.assertTrue(GraveyardFeed.pending(ai));
        playUntilNextTurn(game);
        AssertJUnit.assertEquals("Stitcher's Supplier was sacrificed", 1,
                countCardsWithName(game, "Stitcher's Supplier", ZoneType.Graveyard));
        AssertJUnit.assertEquals("Viscera Seer stays", 1, countCardsWithName(game, "Viscera Seer", ZoneType.Battlefield));
    }

    /** In the AI's own main phase the outlet waits: the creature could still block or attack. */
    @Test
    public void visceraSeerWaitsInTheMainPhase() {
        Game game = setUp(true);
        addCard("Viscera Seer", ai);
        Card supplier = addCard("Stitcher's Supplier", ai);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
        Card seer = findCardWithName(game, "Viscera Seer");
        AssertJUnit.assertNotNull(GraveyardFeed.fodder(ai, seer, new CardCollection(supplier)));
        AssertJUnit.assertFalse(GraveyardFeed.wantsSacrifice(ai, seer, new CardCollection(supplier)));
    }
}
