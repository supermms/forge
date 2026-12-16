package forge.ai;

import forge.game.ability.ApiType;
import forge.game.card.Card;
import forge.game.card.CardCollection;
import forge.game.card.CardLists;
import forge.game.card.CardPredicates;
import forge.game.cost.Cost;
import forge.game.cost.CostDiscard;
import forge.game.cost.CostPart;
import forge.game.phase.PhaseHandler;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.trigger.Trigger;
import forge.game.trigger.TriggerType;
import forge.game.zone.ZoneType;

/**
 * "Discard a creature card: return target creature card from your graveyard to your hand" (Tortured Existence).
 * The generic AI never paid this cost: the discard needs an AIPreference the script does not have. Here the swap is
 * made when it trades a card that is stuck in hand for one the AI can cast soon, when it clearly upgrades the creature
 * in hand, or when a creature card hitting the graveyard is itself worth something (Sefris of the Hidden Ways ventures).
 */
public final class GraveSwapAi {
    private GraveSwapAi() {
    }

    /** a creature evaluation gap that counts as a real upgrade */
    private static final int UPGRADE_MARGIN = 15;
    /** how much worse the returned card may be when the discard itself pays off */
    private static final int PAYOFF_SLACK = 30;

    public static boolean isGraveSwap(final SpellAbility sa) {
        if (sa == null || sa.getApi() != ApiType.ChangeZone || !sa.usesTargeting()
                || !"Graveyard".equals(sa.getParam("Origin")) || !"Hand".equals(sa.getParam("Destination"))) {
            return false;
        }
        return creatureDiscard(sa.getPayCosts()) != null;
    }

    public static boolean isGraveSwapSource(final Card source) {
        if (source == null) {
            return false;
        }
        for (final SpellAbility sa : source.getSpellAbilities()) {
            if (isGraveSwap(sa)) {
                return true;
            }
        }
        return false;
    }

    private static CostDiscard creatureDiscard(final Cost cost) {
        if (cost == null) {
            return null;
        }
        for (final CostPart part : cost.getCostParts()) {
            if (part instanceof CostDiscard disc && !disc.payCostFromSource() && disc.getType().contains("Creature")
                    && "1".equals(disc.getAmount())) {
                return disc;
            }
        }
        return null;
    }

    /** activate at the end of the opponent's turn, or in the AI's own second main phase when the discard pays off */
    public static boolean timingOk(final Player ai, final PhaseHandler ph) {
        if (ph.is(PhaseType.END_OF_TURN) && ph.isPlayerNextTurn(ai)) {
            return true;
        }
        return ph.is(PhaseType.MAIN2, ai) && discardPaysOff(ai);
    }

    public static AiAbilityDecision consider(final Player ai, final SpellAbility sa) {
        final Card host = sa.getHostCard();
        final CostDiscard disc = creatureDiscard(sa.getPayCosts());
        final CardCollection handCreatures = CardLists.getValidCards(ai.getCardsIn(ZoneType.Hand),
                disc.getType().split(";"), ai, host, sa);
        final Card discard = chooseDiscard(ai, handCreatures);
        if (discard == null) {
            return new AiAbilityDecision(0, AiPlayDecision.CantAfford);
        }
        final Card target = chooseReturn(ai, sa);
        if (target == null) {
            return new AiAbilityDecision(0, AiPlayDecision.TargetingFailed);
        }
        final int evalDiscard = ComputerUtilCard.evaluateCreature(discard);
        final int evalTarget = ComputerUtilCard.evaluateCreature(target);
        final boolean stuck = isStuck(ai, discard);
        final boolean upgrade = evalTarget > evalDiscard + UPGRADE_MARGIN;
        final boolean payoff = discardPaysOff(ai) && evalTarget + PAYOFF_SLACK >= evalDiscard;
        if (!stuck && !upgrade && !payoff) {
            return new AiAbilityDecision(0, AiPlayDecision.CantPlayAi);
        }
        sa.resetTargets();
        sa.getTargets().add(target);
        return new AiAbilityDecision(100, AiPlayDecision.WillPlay);
    }

    /** the creature card to discard: one marked DiscardMe, else one stuck in hand (a reanimation target), else the worst */
    public static Card chooseDiscard(final Player ai, final CardCollection handCreatures) {
        final CardCollection options = CardLists.filter(handCreatures, CardPredicates.CREATURES);
        if (options.isEmpty()) {
            return null;
        }
        final CardCollection marked = CardLists.filter(options, CardPredicates.hasSVar("DiscardMe"));
        if (!marked.isEmpty()) {
            return marked.getFirst();
        }
        final CardCollection stuck = CardLists.filter(options, c -> isStuck(ai, c));
        if (!stuck.isEmpty()) {
            return ComputerUtilCard.getBestCreatureAI(stuck);
        }
        return ComputerUtilCard.getWorstCreatureAI(options);
    }

    /** the best creature card in the graveyard the AI can cast soon; big ones stay there for reanimation */
    static Card chooseReturn(final Player ai, final SpellAbility sa) {
        final CardCollection grave = CardLists.getValidCards(ai.getCardsIn(ZoneType.Graveyard),
                sa.getTargetRestrictions().getValidTgts(), ai, sa.getHostCard(), sa);
        final int mana = manaSoon(ai);
        final CardCollection castable = CardLists.filter(grave,
                c -> c.isCreature() && c.canBeTargetedBy(sa) && c.getCMC() <= mana);
        return castable.isEmpty() ? null : ComputerUtilCard.getBestCreatureAI(castable);
    }

    private static boolean isStuck(final Player ai, final Card c) {
        return c.getCMC() > manaSoon(ai) + 1;
    }

    private static int manaSoon(final Player ai) {
        final int lands = ai.getLandsInPlay().size();
        final int estimate = Math.max(lands, ComputerUtilMana.getAvailableManaEstimate(ai, false));
        final boolean landInHand = ai.getCardsIn(ZoneType.Hand).anyMatch(Card::isLand);
        return estimate + (landInHand ? 1 : 0);
    }

    /** a permanent of the AI triggers on its creature cards going to the graveyard and has not used it up this turn */
    static boolean discardPaysOff(final Player ai) {
        for (final Card c : ai.getCardsIn(ZoneType.Battlefield)) {
            for (final Trigger t : c.getTriggers()) {
                final TriggerType mode = t.getMode();
                if ((mode != TriggerType.ChangesZone && mode != TriggerType.ChangesZoneAll)
                        || !"Graveyard".equals(t.getParam("Destination"))) {
                    continue;
                }
                final String valid = t.hasParam("ValidCards") ? t.getParam("ValidCards") : t.getParamOrDefault("ValidCard", "");
                if (!valid.startsWith("Creature") || !valid.contains("YouOwn") && !valid.contains("YouCtrl")) {
                    continue;
                }
                if (t.limitByActivations(1) > 0) {
                    return true;
                }
            }
        }
        return false;
    }
}
