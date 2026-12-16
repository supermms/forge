package forge.ai;

import forge.game.ability.ApiType;
import forge.game.card.Card;
import forge.game.card.CardCollection;
import forge.game.card.CardLists;
import forge.game.phase.PhaseHandler;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.trigger.Trigger;
import forge.game.trigger.TriggerType;

/**
 * "Return two target creatures controlled by different players to their owners' hands" (Run Away Together). The
 * generic bounce logic only aims at opposing creatures, so it never found a legal pair and the AI never cast it. One of
 * ours worth returning (an enters-the-battlefield creature to replay) and the opponent's best creature make the pair.
 */
public final class BounceTwoAi {
    private BounceTwoAi() {
    }

    public static boolean isBounceTwo(final SpellAbility sa) {
        return sa.getApi() == ApiType.ChangeZone && sa.usesTargeting() && sa.hasParam("TargetsWithDifferentControllers")
                && "Battlefield".equals(sa.getParam("Origin")) && "Hand".equals(sa.getParam("Destination"))
                && sa.getMinTargets() == 2;
    }

    public static AiAbilityDecision consider(final Player ai, final SpellAbility sa) {
        final PhaseHandler ph = ai.getGame().getPhaseHandler();
        // before combat on our turn: the blocker is gone and we can replay our creature
        if (!ph.isPlayerTurn(ai) || !ph.is(PhaseType.MAIN1) || !ai.getGame().getStack().isEmpty()) {
            return new AiAbilityDecision(0, AiPlayDecision.AnotherTime);
        }
        final CardCollection ours = CardLists.filter(ai.getCreaturesInPlay(),
                c -> !c.isToken() && sa.canTarget(c) && !c.isCommander());
        final CardCollection theirs = CardLists.filter(ai.getOpponents().getCreaturesInPlay(), sa::canTarget);
        if (ours.isEmpty() || theirs.isEmpty()) {
            return new AiAbilityDecision(0, AiPlayDecision.TargetingFailed);
        }
        final int manaAfter = ComputerUtilMana.getAvailableManaEstimate(ai, false) - sa.getPayCosts().getTotalMana().getCMC();

        Card own = null;
        int ownScore = Integer.MIN_VALUE;
        for (final Card c : ours) {
            // an ETB we can replay soon is a gain; otherwise returning it costs tempo
            int score = -ComputerUtilCard.evaluateCreature(c) / 2;
            if (hasEtb(c)) {
                score += 150 + (c.getCMC() <= Math.max(manaAfter, 0) ? 60 : 0);
            }
            if (c.isSick()) {
                score += 20; // could not attack this turn anyway
            }
            if (score > ownScore) {
                ownScore = score;
                own = c;
            }
        }
        final Card their = bestToReturn(theirs);
        final int theirScore = ComputerUtilCard.evaluateCreature(their) + (their.isToken() ? 150 : 0);
        if (theirScore + ownScore < 120) {
            return new AiAbilityDecision(0, AiPlayDecision.CantPlayAi);
        }
        sa.resetTargets();
        sa.getTargets().add(their);
        sa.getTargets().add(own);
        if (!sa.isTargetNumberValid()) {
            sa.resetTargets();
            return new AiAbilityDecision(0, AiPlayDecision.TargetingFailed);
        }
        return new AiAbilityDecision(100, AiPlayDecision.WillPlay);
    }

    private static Card bestToReturn(final CardCollection theirs) {
        Card best = null;
        int bestScore = Integer.MIN_VALUE;
        for (final Card c : theirs) {
            final int s = ComputerUtilCard.evaluateCreature(c) + (c.isToken() ? 150 : 0);
            if (s > bestScore) {
                bestScore = s;
                best = c;
            }
        }
        return best;
    }

    static boolean hasEtb(final Card c) {
        for (final Trigger t : c.getTriggers()) {
            if (t.getMode() == TriggerType.ChangesZone && "Battlefield".equals(t.getParam("Destination"))
                    && t.getParamOrDefault("ValidCard", "").startsWith("Card.Self")) {
                return true;
            }
        }
        return false;
    }
}
