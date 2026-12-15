package forge.ai.sacrifice;

import forge.ai.AITest;
import forge.ai.ComputerUtil;
import forge.game.Game;
import forge.game.card.Card;
import forge.game.card.CardCollection;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;

import org.testng.AssertJUnit;
import org.testng.annotations.Test;

/** The AI keeps its own commander when something else can be sacrificed. */
public class CommanderSacrificeTest extends AITest {

    /** Plaguecrafter makes each player sacrifice: the AI gives up the Plaguecrafter, not Sefris. */
    @Test
    public void plaguecrafterKeepsSefris() {
        Game game = initAndCreateGame();
        Player ai = game.getPlayers().get(1);
        Card sefris = addCard("Sefris of the Hidden Ways", ai);
        sefris.setCommander(true);
        Card plaguecrafter = addCard("Plaguecrafter", ai);
        SpellAbility sa = plaguecrafter.getTriggers().get(0).ensureAbility();
        sa.setActivatingPlayer(ai);

        CardCollection chosen = ComputerUtil.choosePermanentsToSacrifice(ai,
                new CardCollection(java.util.List.of(sefris, plaguecrafter)), 1, sa, false, false);
        AssertJUnit.assertEquals(1, chosen.size());
        AssertJUnit.assertTrue("should sacrifice the Plaguecrafter", chosen.contains(plaguecrafter));
    }

    /** Without the commander flag the old choice stands: the 2/3 is the worst creature here. */
    @Test
    public void nonCommanderUsesCreatureEvaluation() {
        Game game = initAndCreateGame();
        Player ai = game.getPlayers().get(1);
        Card sefris = addCard("Sefris of the Hidden Ways", ai);
        Card plaguecrafter = addCard("Plaguecrafter", ai);
        SpellAbility sa = plaguecrafter.getTriggers().get(0).ensureAbility();
        sa.setActivatingPlayer(ai);

        CardCollection chosen = ComputerUtil.choosePermanentsToSacrifice(ai,
                new CardCollection(java.util.List.of(sefris, plaguecrafter)), 1, sa, false, false);
        AssertJUnit.assertTrue(chosen.contains(sefris));
    }

    /** When the commander is the only choice it still goes: the sacrifice is mandatory. */
    @Test
    public void commanderAloneIsSacrificed() {
        Game game = initAndCreateGame();
        Player ai = game.getPlayers().get(1);
        Card sefris = addCard("Sefris of the Hidden Ways", ai);
        sefris.setCommander(true);
        Card plaguecrafter = addCard("Plaguecrafter", game.getPlayers().get(0));
        SpellAbility sa = plaguecrafter.getTriggers().get(0).ensureAbility();
        sa.setActivatingPlayer(game.getPlayers().get(0));

        CardCollection chosen = ComputerUtil.choosePermanentsToSacrifice(ai,
                new CardCollection(sefris), 1, sa, false, false);
        AssertJUnit.assertTrue(chosen.contains(sefris));
    }
}
