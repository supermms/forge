package forge.ai.ability;

import forge.StaticData;
import forge.ai.AITest;
import forge.card.CardRules;
import forge.card.ICardFace;
import forge.game.Game;
import forge.game.player.Player;
import forge.game.zone.ZoneType;

import org.testng.AssertJUnit;
import org.testng.annotations.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class VentureAiTest extends AITest {

    private List<ICardFace> dungeonFaces() {
        List<ICardFace> faces = new ArrayList<>();
        for (Map.Entry<String, CardRules> e : StaticData.instance().getAllTokens().getRules().entrySet()) {
            if (e.getValue().isEnterableDungeon()) {
                faces.add(e.getValue().getMainPart());
            }
        }
        return faces;
    }

    private ICardFace face(String name) {
        for (ICardFace f : dungeonFaces()) {
            if (f.getName().equals(name)) {
                return f;
            }
        }
        throw new AssertionError("dungeon not found: " + name);
    }

    /** Rooms that hurt their owner count double: Lost Mine 4, Tomb 5 (Trapped Entry, Oubliette, Cradle), Mad Mage 7. */
    @Test
    public void completionCostOfEachDungeon() {
        initAndCreateGame();
        AssertJUnit.assertEquals(4, VentureAi.completionCost(face("Lost Mine of Phandelver")));
        AssertJUnit.assertEquals(5, VentureAi.completionCost(face("Tomb of Annihilation")));
        AssertJUnit.assertEquals(7, VentureAi.completionCost(face("Dungeon of the Mad Mage")));
    }

    /** With Sefris out the AI enters the dungeon it finishes soonest, never the seven rooms of the Mad Mage. */
    @Test
    public void sefrisEntersLostMine() {
        Game game = initAndCreateGame();
        Player ai = game.getPlayers().get(1);
        addCard("Sefris of the Hidden Ways", ai);
        AssertJUnit.assertTrue(VentureAi.wantsToCompleteDungeons(ai));

        for (int i = 0; i < 20; i++) {
            ICardFace chosen = new VentureAi().chooseCardFace(ai, null, dungeonFaces());
            AssertJUnit.assertEquals("Lost Mine of Phandelver", chosen.getName());
        }
    }

    /** Sefris in the command zone still counts: she comes back, and other cards keep venturing meanwhile. */
    @Test
    public void sefrisInCommandZoneCounts() {
        Game game = initAndCreateGame();
        Player ai = game.getPlayers().get(1);
        addCardToZone("Sefris of the Hidden Ways", ai, ZoneType.Command).setCommander(true);
        AssertJUnit.assertTrue(VentureAi.wantsToCompleteDungeons(ai));
    }

    /** Without a completion payoff nothing changes. */
    @Test
    public void noPayoffNoPreference() {
        Game game = initAndCreateGame();
        Player ai = game.getPlayers().get(1);
        addCard("Grizzly Bears", ai);
        AssertJUnit.assertFalse(VentureAi.wantsToCompleteDungeons(ai));
    }
}
