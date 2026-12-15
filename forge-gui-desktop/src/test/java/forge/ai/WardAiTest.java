package forge.ai;

import forge.game.Game;
import forge.game.card.Card;
import forge.game.card.CardCollection;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;

import org.testng.AssertJUnit;
import org.testng.annotations.Test;

import java.util.List;

/** Ward on the targets of enter-the-battlefield removal (Ravenous Chupacabra against Wilson, Refined Grizzly). */
public class WardAiTest extends AITest {

    private SpellAbility castSpell(Card c) {
        for (SpellAbility sa : c.getSpellAbilities()) {
            if (sa.isSpell()) {
                return sa;
            }
        }
        throw new AssertionError("no spell on " + c);
    }

    /** Four lands pay for the Chupacabra and nothing more: its trigger would be countered by Wilson's ward {2}. */
    @Test
    public void chupacabraWaitsForWardMana() {
        Game game = initAndCreateGame();
        Player ai = game.getPlayers().get(1);
        Player opp = game.getPlayers().get(0);
        addCard("Wilson, Refined Grizzly", opp);
        addCards("Swamp", 4, ai);
        Card chupa = addCardToZone("Ravenous Chupacabra", ai, ZoneType.Hand);
        SpellAbility spell = castSpell(chupa);
        spell.setActivatingPlayer(ai);
        AssertJUnit.assertTrue(WardAi.etbRemovalWouldBeWarded(ai, spell));

        addCards("Swamp", 2, ai);
        AssertJUnit.assertFalse("six lands pay the ward too", WardAi.etbRemovalWouldBeWarded(ai, spell));
    }

    /** A creature without ward is a fine target at any time. */
    @Test
    public void noWardNoWait() {
        Game game = initAndCreateGame();
        Player ai = game.getPlayers().get(1);
        addCard("Grizzly Bears", game.getPlayers().get(0));
        addCards("Swamp", 4, ai);
        Card chupa = addCardToZone("Ravenous Chupacabra", ai, ZoneType.Hand);
        SpellAbility spell = castSpell(chupa);
        spell.setActivatingPlayer(ai);
        AssertJUnit.assertFalse(WardAi.etbRemovalWouldBeWarded(ai, spell));
    }

    /** With no mana left the trigger leaves out the warded creature when there is another target, not otherwise. */
    @Test
    public void triggerSkipsUnpayableWard() {
        Game game = initAndCreateGame();
        Player ai = game.getPlayers().get(1);
        Player opp = game.getPlayers().get(0);
        Card wilson = addCard("Wilson, Refined Grizzly", opp);
        Card bears = addCard("Grizzly Bears", opp);
        Card chupa = addCard("Ravenous Chupacabra", ai);
        SpellAbility trig = chupa.getTriggers().get(0).ensureAbility();
        trig.setActivatingPlayer(ai);
        trig.setTrigger(chupa.getTriggers().get(0));
        AssertJUnit.assertTrue(trig.isTrigger());

        CardCollection both = WardAi.dropUnpayableWard(trig, ai, new CardCollection(List.of(wilson, bears)));
        AssertJUnit.assertEquals(1, both.size());
        AssertJUnit.assertTrue(both.contains(bears));

        CardCollection only = WardAi.dropUnpayableWard(trig, ai, new CardCollection(wilson));
        AssertJUnit.assertTrue("the only target stays", only.contains(wilson));
    }

    /** In a real turn the AI keeps the Chupacabra in hand instead of throwing it at Wilson's ward. */
    @Test
    public void aiHoldsChupacabraInGame() {
        Game game = initAndCreateGame();
        Player ai = game.getPlayers().get(1);
        Player opp = game.getPlayers().get(0);
        addCard("Wilson, Refined Grizzly", opp);
        addCards("Swamp", 4, ai);
        addCardToZone("Ravenous Chupacabra", ai, ZoneType.Hand);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
        game.getAction().checkStateEffects(true);
        playUntilPhase(game, PhaseType.END_OF_TURN);

        AssertJUnit.assertEquals("Chupacabra should still be in hand", 1,
                countCardsWithName(game, "Ravenous Chupacabra", ZoneType.Hand));
    }
}
