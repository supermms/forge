package forge.ai;

import forge.game.Game;
import forge.game.card.Card;
import forge.game.spellability.SpellAbility;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.zone.ZoneType;

import org.testng.AssertJUnit;
import org.testng.annotations.Test;

/** Which creature card the AI brings back from its graveyard to the battlefield. */
public class ReanimationTargetAiTest extends AITest {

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

    private boolean onBattlefield(Game game, String name) {
        return countCardsWithName(game, name, ZoneType.Battlefield) == 1;
    }

    /** Liliana, Death's Majesty -3: two creatures with the same mana value, the vanilla one is the last in the graveyard. */
    @Test
    public void lilianaReturnsTheBetterCreatureOnATie() {
        Game game = setUp("Liliana, Death's Majesty");
        addCards("Swamp", 5, ai);
        addCardToZone("Grave Titan", ai, ZoneType.Graveyard);
        addCardToZone("Gempalm Polluter", ai, ZoneType.Graveyard);
        addCard("Craw Wurm", opp);
        play(game);
        AssertJUnit.assertTrue("Liliana was cast", onBattlefield(game, "Liliana, Death's Majesty")
                || countCardsWithName(game, "Liliana, Death's Majesty", ZoneType.Graveyard) == 1);
        AssertJUnit.assertTrue("Grave Titan comes back, not Gempalm Polluter", onBattlefield(game, "Grave Titan"));
        AssertJUnit.assertFalse(onBattlefield(game, "Gempalm Polluter"));
    }

    /** An ETB reanimation (Karmic Guide here) takes the best creature, not the one that just hit the graveyard. */
    @Test
    public void etbReanimationTakesTheBestCreature() {
        Game game = setUp("Karmic Guide");
        addCards("Plains", 5, ai);
        addCardToZone("Nevinyrral, Urborg Tyrant", ai, ZoneType.Graveyard);
        addCardToZone("Midnight Reaper", ai, ZoneType.Graveyard);
        addCardToZone("Obsessive Stitcher", ai, ZoneType.Graveyard);
        play(game);
        AssertJUnit.assertTrue(onBattlefield(game, "Karmic Guide"));
        AssertJUnit.assertTrue("Nevinyrral comes back", onBattlefield(game, "Nevinyrral, Urborg Tyrant"));
    }

    /** Sefris of the Hidden Ways, "Create Undead": the target the AI picks for the trigger (Cloud_Juyce_s108, turn 23). */
    private int aiLife = 40;
    private String sefrisTarget(boolean onOpponentsTurn, String... graveyard) {
        Game game = setUp("Island");
        ai.setLife(aiLife, null);
        addCard("Valkyrie's Call", ai);
        addCard("Angel of Sanctions", ai);
        addCard("Merfolk Looter", ai);
        addCard("Helitrooper", opp);
        addCard("Flickerwisp", opp);
        Card sefris = addCard("Sefris of the Hidden Ways", ai);
        for (String c : graveyard) {
            addCardToZone(c, ai, ZoneType.Graveyard);
        }
        game.getPhaseHandler().devModeSet(PhaseType.MAIN1, onOpponentsTurn ? opp : ai);
        SpellAbility trig = sefris.getTriggers().stream()
                .filter(t -> "DBReturn".equals(t.getMapParams().get("Execute")))
                .map(t -> t.ensureAbility()).findFirst().orElseThrow();
        if (trig instanceof forge.game.trigger.WrappedAbility) {
            trig = ((forge.game.trigger.WrappedAbility) trig).getWrappedAbility();
        }
        trig.setActivatingPlayer(ai);
        boolean ok = SpellApiToAi.Converter.get(trig).doTrigger(ai, trig, true);
        AssertJUnit.assertTrue("the mandatory trigger finds a target", ok);
        return trig.getTargets().getFirstTargetedCard().getName();
    }

    @Test
    public void sefrisTriggerAtLowLife() {
        aiLife = 4;
        AssertJUnit.assertEquals("Nevinyrral, Urborg Tyrant",
                sefrisTarget(true, "Nevinyrral, Urborg Tyrant", "Midnight Reaper", "Obsessive Stitcher"));
    }

    @Test
    public void sefrisTriggerTakesTheBestCreature() {
        AssertJUnit.assertEquals("Nevinyrral, Urborg Tyrant",
                sefrisTarget(true, "Nevinyrral, Urborg Tyrant", "Midnight Reaper", "Obsessive Stitcher"));
        AssertJUnit.assertEquals("Nevinyrral, Urborg Tyrant",
                sefrisTarget(false, "Nevinyrral, Urborg Tyrant", "Midnight Reaper", "Obsessive Stitcher"));
    }

    /** A creature that reanimates another one on entering is worth both: Dread Return takes Phyrexian Delver, which brings the Titan. */
    @Test
    public void reanimationPrefersAChainCreature() {
        Game game = setUp("Dread Return");
        addCards("Swamp", 4, ai);
        addCardToZone("Grave Titan", ai, ZoneType.Graveyard);
        addCardToZone("Phyrexian Delver", ai, ZoneType.Graveyard);
        addCardToZone("Hill Giant", ai, ZoneType.Graveyard);
        play(game);
        AssertJUnit.assertTrue("Delver comes back", onBattlefield(game, "Phyrexian Delver"));
        AssertJUnit.assertTrue("and brings the Titan", onBattlefield(game, "Grave Titan"));
    }
}
