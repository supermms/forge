package forge.ai.ability;

import forge.ai.AiProps;
import forge.ai.AiProfileUtil;
import forge.ai.ComputerUtilCard;
import forge.game.ability.ApiType;
import forge.game.card.Card;
import forge.game.card.CardCollection;
import forge.game.card.CardCollectionView;
import forge.game.card.CardLists;
import forge.game.card.CardPredicates;
import forge.game.phase.PhaseHandler;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.trigger.Trigger;
import forge.game.trigger.TriggerType;
import forge.game.zone.ZoneType;

/**
 * Feeding a once-per-turn "whenever one or more creature cards are put into your graveyard" trigger (Sefris of the
 * Hidden Ways ventures into the dungeon): while it has not fired this turn, a loot throws away a creature card, a
 * looter waits for the end of the turn in which the trigger is still unused, and a sacrifice outlet gives up a
 * creature card of little value at the end of a turn.
 */
public final class GraveyardFeed {

    /** A creature worth less than this (a 2/2 with nothing else) is fodder. */
    static final int FODDER_EVAL = 175;
    /** A creature whose entering is worth something again is fodder up to this value: it comes back for value. */
    static final int FODDER_EVAL_WITH_ETB = 230;

    private GraveyardFeed() {
    }

    /** Whether the player controls a once-per-turn trigger on its creature cards going to its graveyard. */
    public static boolean hasFeedTrigger(final Player ai) {
        return feedTrigger(ai, false) != null;
    }

    /** Whether such a trigger is there and has not fired yet this turn. */
    public static boolean pending(final Player ai) {
        return feedTrigger(ai, true) != null;
    }

    private static Trigger feedTrigger(final Player ai, final boolean unusedOnly) {
        if (ai == null) {
            return null;
        }
        try {
            for (final Card c : ai.getCardsIn(ZoneType.Battlefield)) {
                for (final Trigger t : c.getTriggers()) {
                    if (!isFeedTrigger(t)) {
                        continue;
                    }
                    if (!unusedOnly) {
                        return t;
                    }
                    final int limit = Integer.parseInt(t.getParam("ActivationLimit"));
                    if (t.getActivationsThisTurn() < limit) {
                        return t;
                    }
                }
            }
        } catch (final RuntimeException e) {
            return null;
        }
        return null;
    }

    static boolean isFeedTrigger(final Trigger t) {
        if (t.getMode() != TriggerType.ChangesZoneAll && t.getMode() != TriggerType.ChangesZone) {
            return false;
        }
        if (!"Graveyard".equals(t.getParam("Destination")) || !t.hasParam("ActivationLimit")) {
            return false;
        }
        final String valid = t.getParamOrDefault("ValidCards", t.getParamOrDefault("ValidCard", ""));
        if (!valid.startsWith("Creature") || !(valid.contains("YouOwn") || valid.contains("YouCtrl"))) {
            return false;
        }
        // only triggers that do something for us: venture, cards, tokens
        final SpellAbility exec = t.ensureAbility();
        if (exec == null) {
            return false;
        }
        for (SpellAbility s = exec; s != null; s = s.getSubAbility()) {
            final ApiType api = s.getApi();
            if (api == ApiType.Venture || api == ApiType.Draw || api == ApiType.Token || api == ApiType.Dig) {
                return true;
            }
        }
        return false;
    }

    /** The end of a turn: where a feed made now costs least (the looter and the outlet were not needed this turn). */
    static boolean atEndOfTurn(final Player ai) {
        final PhaseHandler ph = ai.getGame().getPhaseHandler();
        return ph.is(PhaseType.END_OF_TURN);
    }

    /**
     * The timing of a loot ({T}: draw, then discard) of the player while a feed trigger is around, or null when this
     * rule has no opinion (no trigger, not a loot, no creature card to throw away). The loot waits for the end step of
     * a turn in which the trigger is still unused; at the opponent's end step it is made anyway, since the looter
     * untaps next.
     */
    public static Boolean lootTiming(final Player ai, final SpellAbility sa) {
        try {
            if (!isOwnLoot(ai, sa) || !hasFeedTrigger(ai)) {
                return null;
            }
            if (CardLists.count(ai.getCardsIn(ZoneType.Hand), CardPredicates.CREATURES) == 0) {
                return null; // nothing to feed with: the normal timing
            }
            final PhaseHandler ph = ai.getGame().getPhaseHandler();
            if (!ph.is(PhaseType.END_OF_TURN)) {
                return false;
            }
            return pending(ai) || ph.isPlayerNextTurn(ai);
        } catch (final RuntimeException e) {
            return null;
        }
    }

    private static boolean isOwnLoot(final Player ai, final SpellAbility sa) {
        if (sa == null || sa.getApi() != ApiType.Draw || !sa.isActivatedAbility() || sa.getPayCosts() == null
                || !sa.getPayCosts().hasTapCost()) {
            return false;
        }
        final SpellAbility discard = sa.findSubAbilityByType(ApiType.Discard);
        return discard != null && "You".equals(discard.getParamOrDefault("Defined", "You"))
                && ai.equals(sa.getHostCard().getController());
    }

    /**
     * A creature card of the list worth putting into the graveyard to feed the trigger: owned and controlled by the
     * player, not a token, not the commander, not the source of the trigger and with no activated ability of its own
     * (a looter, an outlet, a mana creature keep working); the weakest one, or null.
     */
    public static Card fodder(final Player ai, final Card outlet, final CardCollectionView choices) {
        if (choices == null || !pending(ai)) {
            return null;
        }
        Card best = null;
        int bestEval = Integer.MAX_VALUE;
        for (final Card c : choices) {
            try {
                if (!c.isCreature() || c.isToken() || c.isCommander() || c.equals(outlet) || !ai.equals(c.getOwner())
                        || !ai.equals(c.getController()) || !c.isInZone(ZoneType.Battlefield)) {
                    continue;
                }
                if (feedsItself(c) || hasOwnAbility(c)) {
                    continue;
                }
                final int eval = ComputerUtilCard.evaluateCreature(c);
                final int limit = ChangeZoneAi.hasBeneficialEtb(ai, c) || ComputerUtilCard.hasActiveUndyingOrPersist(c)
                        ? FODDER_EVAL_WITH_ETB : FODDER_EVAL;
                if (eval <= limit && eval < bestEval) {
                    best = c;
                    bestEval = eval;
                }
            } catch (final RuntimeException e) {
                // skip the card
            }
        }
        return best;
    }

    private static boolean feedsItself(final Card c) {
        for (final Trigger t : c.getTriggers()) {
            if (isFeedTrigger(t)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasOwnAbility(final Card c) {
        for (final SpellAbility sa : c.getSpellAbilities()) {
            if (sa.isActivatedAbility() || sa.isManaAbility()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether to sacrifice a creature now to feed the trigger: it is unused, a fodder creature is there and it is the
     * end of a turn (at the AI's own end step only while its life is not in danger, the creature could block).
     */
    public static boolean wantsSacrifice(final Player ai, final Card outlet, final CardCollectionView choices) {
        try {
            if (!atEndOfTurn(ai) || fodder(ai, outlet, choices) == null) {
                return false;
            }
            if (ai.getGame().getPhaseHandler().isPlayerTurn(ai)) {
                final int threshold = AiProfileUtil.getIntProperty(ai, AiProps.AI_IN_DANGER_THRESHOLD);
                return ai.getLife() > threshold;
            }
            return true;
        } catch (final RuntimeException e) {
            return false;
        }
    }

    /**
     * The cards to discard with a creature card among them while the trigger is unused: the chosen ones, with the
     * one the AI was least keen to throw away swapped for the creature card it misses least. The chosen ones as they
     * are when they already hold a creature card, the trigger has fired or no creature card can go.
     */
    public static CardCollection withCreature(final Player ai, final CardCollection chosen, final CardCollectionView valid) {
        try {
            if (chosen == null || chosen.isEmpty() || !pending(ai)) {
                return chosen;
            }
            for (final Card c : chosen) {
                if (c.isCreature()) {
                    return chosen;
                }
            }
            final Card creature = creatureToDiscard(ai, valid);
            if (creature == null) {
                return chosen;
            }
            final CardCollection result = new CardCollection(chosen);
            result.remove(result.size() - 1);
            result.add(creature);
            return result;
        } catch (final RuntimeException e) {
            return chosen;
        }
    }

    /**
     * The creature card in hand that is best to throw away: one the AI cannot cast before its next turn is over goes
     * first, the best reanimation target among them (it comes back later); otherwise the weakest creature.
     */
    static Card creatureToDiscard(final Player ai, final CardCollectionView valid) {
        final int mana = ai.getLandsInPlay().size() + 1;
        Card late = null;
        int lateScore = Integer.MIN_VALUE;
        Card weak = null;
        int weakEval = Integer.MAX_VALUE;
        for (final Card c : valid) {
            if (!c.isCreature() || !c.isInZone(ZoneType.Hand)) {
                continue;
            }
            if (c.getCMC() > mana) {
                final int s = ComputerUtilCard.evaluateCreature(c);
                if (s > lateScore) {
                    late = c;
                    lateScore = s;
                }
            } else {
                final int e = ComputerUtilCard.evaluateCreature(c);
                if (e < weakEval) {
                    weak = c;
                    weakEval = e;
                }
            }
        }
        return late != null ? late : weak;
    }
}
