package forge.ai;

import forge.game.Game;
import forge.game.card.Card;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.zone.ZoneType;

import org.testng.AssertJUnit;
import org.testng.annotations.Test;

/** Wilson, Refined Grizzly with Agent of the Shadow Thieves becomes indestructible with deathtouch when it attacks. */
public class AttackTriggerKeywordsTest extends AITest {

    private Game setUp(boolean withAgent) {
        Game game = initAndCreateGame();
        Player ai = game.getPlayers().get(1);
        Player opp = game.getPlayers().get(0);
        ai.setStartingLife(40);
        ai.setLife(40, null);
        opp.setStartingLife(40);
        opp.setLife(40, null);
        Card wilson = addCard("Wilson, Refined Grizzly", ai);
        wilson.setSickness(false);
        wilson.setCommander(true);
        if (withAgent) {
            addCard("Agent of the Shadow Thieves", ai);
        }
        addCard("Hill Giant", opp).setSickness(false);
        addCard("Hill Giant", opp).setSickness(false);
        for (int i = 0; i < 20; i++) {
            addCardToZone("Forest", ai, ZoneType.Library);
            addCardToZone("Mountain", opp, ZoneType.Library);
        }
        game.getPhaseHandler().devModeSet(PhaseType.MAIN1, ai);
        game.getAction().checkStateEffects(true);
        game.getAction().checkStaticAbilities();
        return game;
    }

    private boolean wilsonAttacks(Game game) {
        playUntilPhase(game, PhaseType.COMBAT_DECLARE_BLOCKERS);
        Card wilson = findCardWithName(game, "Wilson, Refined Grizzly");
        return game.getCombat() != null && game.getCombat().isAttacking(wilson);
    }

    @Test
    public void agentMakesWilsonSafeToAttack() {
        Game game = setUp(true);
        Card wilson = findCardWithName(game, "Wilson, Refined Grizzly");
        AssertJUnit.assertTrue(AttackTriggerKeywords.gains(wilson, "Indestructible", null));
        AssertJUnit.assertTrue(AttackTriggerKeywords.gains(wilson, "Deathtouch", null));
        AssertJUnit.assertTrue("Wilson should attack into two 3/3s: it becomes indestructible with deathtouch",
                wilsonAttacks(game));
    }

    @Test
    public void withoutAgentWilsonStaysHome() {
        Game game = setUp(false);
        Card wilson = findCardWithName(game, "Wilson, Refined Grizzly");
        AssertJUnit.assertFalse(AttackTriggerKeywords.gains(wilson, "Indestructible", null));
        AssertJUnit.assertFalse("a 2/2 does not attack into two 3/3s", wilsonAttacks(game));
    }
}
