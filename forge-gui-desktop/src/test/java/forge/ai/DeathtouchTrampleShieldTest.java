package forge.ai;

import java.util.Arrays;

import forge.game.Game;
import forge.game.card.Card;
import forge.game.combat.Combat;
import forge.game.phase.PhaseType;
import forge.game.player.Player;

import org.testng.AssertJUnit;
import org.testng.annotations.Test;

/** A deathtouch trampler needs to assign only 1 damage to each blocker: the rest tramples over (CR 702.2c). */
public class DeathtouchTrampleShieldTest extends AITest {

    private Card attacker;
    private Card giant1;
    private Card giant2;
    private Player ai;

    private Game setUp(boolean deathtouch) {
        Game game = initAndCreateGame();
        ai = game.getPlayers().get(1);
        Player opp = game.getPlayers().get(0);
        ai.setStartingLife(40);
        ai.setLife(40, null);
        // a 6/4 commander with trample, like Wilson attacking with Agent of the Shadow Thieves
        attacker = addCard("Craw Wurm", opp);
        attacker.addIntrinsicKeyword("Trample");
        if (deathtouch) {
            attacker.addIntrinsicKeyword("Deathtouch");
        }
        attacker.setCommander(true);
        ai.addCommanderDamage(attacker, 17);
        giant1 = addCard("Hill Giant", ai);
        giant2 = addCard("Hill Giant", ai);
        game.getPhaseHandler().devModeSet(PhaseType.COMBAT_DECLARE_BLOCKERS, opp);
        game.getAction().checkStateEffects(true);
        return game;
    }

    private Combat doubleBlock(Game game) {
        Combat combat = new Combat(attacker.getController());
        combat.addAttacker(attacker, ai);
        combat.addBlocker(attacker, giant1);
        combat.addBlocker(attacker, giant2);
        game.getPhaseHandler().setCombat(combat);
        return combat;
    }

    @Test
    public void deathtouchTramplerNeedsOneDamagePerBlocker() {
        Game game = setUp(true);
        AssertJUnit.assertEquals(2, ComputerUtilCombat.totalShieldDamage(attacker, Arrays.asList(giant1, giant2)));
        Combat combat = doubleBlock(game);
        AssertJUnit.assertEquals(36, ComputerUtilCombat.lifeThatWouldRemain(ai, combat));
        AssertJUnit.assertFalse("4 trampling damage on top of 17 is lethal commander damage",
                ComputerUtilCombat.getLifeThreateningCommanders(ai, combat).isEmpty());
    }

    @Test
    public void plainTramplerIsFullyAbsorbed() {
        Game game = setUp(false);
        AssertJUnit.assertEquals(6, ComputerUtilCombat.totalShieldDamage(attacker, Arrays.asList(giant1, giant2)));
        Combat combat = doubleBlock(game);
        AssertJUnit.assertTrue(ComputerUtilCombat.getLifeThreateningCommanders(ai, combat).isEmpty());
    }
}
