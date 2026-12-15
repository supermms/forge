package forge.ai.ability;

import com.google.common.collect.Lists;
import forge.ai.AiAbilityDecision;
import forge.ai.AiPlayDecision;
import forge.ai.AiProfileUtil;
import forge.ai.AiProps;
import forge.ai.PlayerControllerAi;
import forge.ai.SpellAbilityAi;
import forge.ai.simulation.AlurenPlan;
import forge.card.ICardFace;
import forge.game.card.Card;
import forge.game.phase.PhaseHandler;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.player.PlayerActionConfirmMode;
import forge.game.spellability.SpellAbility;
import forge.game.trigger.Trigger;
import forge.game.trigger.TriggerType;
import forge.game.zone.ZoneType;
import forge.util.Aggregates;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class VentureAi extends SpellAbilityAi {
    @Override
    protected AiAbilityDecision canPlay(Player aiPlayer, SpellAbility sa) {
        // do it at opponent's EOT if able to prevent spending mana early
        PhaseHandler ph = aiPlayer.getGame().getPhaseHandler();
        if (sa.getPayCosts().hasManaCost() || sa.getPayCosts().hasTapCost()) {
            if (isSorcerySpeed(sa, aiPlayer)) {
                if (ph.is(PhaseType.MAIN2, aiPlayer)) {
                    return new AiAbilityDecision(100, AiPlayDecision.WillPlay);
                }
                return new AiAbilityDecision(0, AiPlayDecision.CantPlayAi);
            } else if (ph.is(PhaseType.END_OF_TURN) && ph.isPlayerNextTurn(aiPlayer)) {
                return new AiAbilityDecision(100, AiPlayDecision.WillPlay);
            }
            return new AiAbilityDecision(0, AiPlayDecision.CantPlayAi);
        }
        return new AiAbilityDecision(100, AiPlayDecision.WillPlay);
    }

    @Override
    protected AiAbilityDecision doTriggerNoCost(Player aiPlayer, SpellAbility sa, boolean mandatory) {
        if (mandatory) {
            return new AiAbilityDecision(100, AiPlayDecision.WillPlay);
        }
        AiAbilityDecision decision = canPlay(aiPlayer, sa);
        return decision;
    }

    @Override
    public boolean confirmAction(Player player, SpellAbility sa, PlayerActionConfirmMode mode, String message, Map<String, Object> params) {
        return true;
    }

    // AI that handles choosing the next room in a dungeon
    @Override
    public SpellAbility chooseSingleSpellAbility(Player player, SpellAbility sa, List<SpellAbility> spells, Map<String, Object> params) {
        final SpellAbility loopRoom = AlurenPlan.preferredRoom(player, spells);
        if (loopRoom != null) {
            return loopRoom; // the Acererak loop goes to the Dark Pool
        }
        List<SpellAbility> viableRooms = Lists.newArrayList();

        for (SpellAbility room : spells) {
            if (player.getController().isAI()) {
                room.setActivatingPlayer(player);
                if (((PlayerControllerAi)player.getController()).getAi().doTrigger(room, false)) {
                    viableRooms.add(room);
                }
            }
        }

        final List<SpellAbility> pool = viableRooms.isEmpty() ? spells : viableRooms;

        // Decks that profit from completing dungeons (Sefris of the Hidden Ways and the like) take the shortest
        // way to the last room: each venture is scarce (Sefris triggers once a turn), every room saved is a turn.
        if (wantsToCompleteDungeons(player)) {
            final List<SpellAbility> shortest = closestToLastRoom(player, pool);
            if (!shortest.isEmpty()) {
                return Aggregates.random(shortest);
            }
        }

        return Aggregates.random(pool);
    }

    /** True if the player controls a card that triggers on completing a dungeon, the commander included. */
    static boolean wantsToCompleteDungeons(final Player ai) {
        for (final Card c : ai.getCardsIn(List.of(ZoneType.Battlefield, ZoneType.Command))) {
            if (c.isCommander() || c.getController().equals(ai)) {
                for (final Trigger t : c.getTriggers()) {
                    if (t.getMode() == TriggerType.DungeonCompleted) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** The rooms among the candidates with the fewest rooms left to the end of the current dungeon. */
    private static List<SpellAbility> closestToLastRoom(final Player ai, final List<SpellAbility> rooms) {
        Card dungeon = null;
        for (final Card c : ai.getCardsIn(ZoneType.Command)) {
            if (c.getType().isDungeon()) {
                dungeon = c;
                break;
            }
        }
        final List<SpellAbility> best = Lists.newArrayList();
        if (dungeon == null) {
            return best;
        }
        final Map<String, List<String>> next = new HashMap<>();
        for (final Trigger t : dungeon.getTriggers()) {
            final SpellAbility roomSA = t.getOverridingAbility();
            if (roomSA != null && roomSA.hasParam("RoomName")) {
                final String n = roomSA.getParam("NextRoomName");
                next.put(roomSA.getParam("RoomName"), n == null || n.isEmpty() ? List.of() : List.of(n.split(",")));
            }
        }
        int bestDist = Integer.MAX_VALUE;
        for (final SpellAbility room : rooms) {
            final int d = roomsToEnd(room.getParamOrDefault("RoomName", ""), next, new HashMap<>());
            if (d < bestDist) {
                bestDist = d;
                best.clear();
            }
            if (d == bestDist) {
                best.add(room);
            }
        }
        return best;
    }

    /** Rooms still to enter after this one before the dungeon is done (0 for the last room). */
    private static int roomsToEnd(final String room, final Map<String, List<String>> next, final Map<String, Integer> memo) {
        final List<String> after = next.get(room);
        if (after == null) {
            return 1000; // unknown room: never preferred
        }
        if (after.isEmpty()) {
            return 0;
        }
        final Integer known = memo.get(room);
        if (known != null) {
            return known;
        }
        memo.put(room, 1000); // guards against a malformed cyclic script
        int min = 1000;
        for (final String n : after) {
            min = Math.min(min, 1 + roomsToEnd(n, next, memo));
        }
        memo.put(room, min);
        return min;
    }

    /**
     * Cost of completing a dungeon from its card face: rooms on the cheapest path, where a room that hurts its owner
     * (makes you sacrifice or discard, or costs every player life) counts double. Lost Mine of Phandelver costs 4,
     * Tomb of Annihilation 5, Dungeon of the Mad Mage 7. Integer.MAX_VALUE if the face can't be read.
     */
    static int completionCost(final ICardFace face) {
        String entrance = null;
        for (final String k : face.getKeywords()) {
            if (k.startsWith("Dungeon:")) {
                entrance = k.substring("Dungeon:".length()).split(",")[0].trim();
                break;
            }
        }
        final Map<String, String> svars = new HashMap<>();
        for (final Map.Entry<String, String> e : face.getVariables()) {
            svars.put(e.getKey(), e.getValue());
        }
        if (entrance == null || !svars.containsKey(entrance)) {
            return Integer.MAX_VALUE;
        }
        return cheapestPath(entrance, svars, new HashMap<>());
    }

    private static int cheapestPath(final String svar, final Map<String, String> svars, final Map<String, Integer> memo) {
        final Integer known = memo.get(svar);
        if (known != null) {
            return known;
        }
        memo.put(svar, 1000);
        final String text = svars.getOrDefault(svar, "");
        int cost = hurtsOwner(text) ? 2 : 1;
        final Matcher m = NEXT_ROOM.matcher(text);
        if (m.find()) {
            int min = 1000;
            for (final String n : m.group(1).split(",")) {
                min = Math.min(min, cheapestPath(n.trim(), svars, memo));
            }
            cost += min;
        }
        memo.put(svar, cost);
        return cost;
    }

    private static final Pattern NEXT_ROOM = Pattern.compile("NextRoom\\$\\s*([^|]+)");

    private static boolean hurtsOwner(final String room) {
        final boolean selfCost = room.contains("Defined$ You")
                && (room.contains("DB$ Sacrifice") || room.contains("DB$ Discard") || room.contains("SubAbility$ DBSac"));
        final boolean everyoneLoses = room.matches(".*(Defined|RepeatPlayers)\\$ Player\\s*\\|.*")
                && (room.contains("LoseLife") || room.contains("RepeatEach"));
        return selfCost || everyoneLoses;
    }

    @Override
    public ICardFace chooseCardFace(Player ai, SpellAbility sa, List<ICardFace> faces) {
        if (faces.size() == 1) {
            return faces.get(0);
        }

        final String loopDungeon = AlurenPlan.dungeon(ai);
        if (loopDungeon != null) {
            for (final ICardFace f : faces) {
                if (loopDungeon.equals(f.getName())) {
                    return f;
                }
            }
        }
        // Don't choose Tomb of Annihilation when life in danger unless we can win right away or can't lose for 0 life
        int lifeInDanger = AiProfileUtil.getIntProperty(ai, AiProps.AI_IN_DANGER_THRESHOLD);
        if ((ai.getLife() <= lifeInDanger && !ai.cantLoseForZeroOrLessLife())
                && !(ai.getLife() > 1 && ai.getWeakestOpponent().getLife() == 1)) {
            faces.removeIf(f -> "Tomb of Annihilation".equals(f.getName()));
        }

        // A deck that profits from completing dungeons enters the one it can finish soonest and cheapest
        if (wantsToCompleteDungeons(ai)) {
            ICardFace best = null;
            int bestCost = Integer.MAX_VALUE;
            for (final ICardFace f : faces) {
                final int cost = completionCost(f);
                if (cost < bestCost) {
                    bestCost = cost;
                    best = f;
                }
            }
            if (best != null) {
                return best;
            }
        }

        return Aggregates.random(faces);
    }
}
