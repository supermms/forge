package forge.ai;

import forge.game.ability.ApiType;
import forge.game.card.Card;
import forge.game.card.CardCollection;
import forge.game.card.CardLists;
import forge.game.cost.Cost;
import forge.game.keyword.Keyword;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.trigger.Trigger;
import forge.game.trigger.TriggerType;
import forge.game.zone.ZoneType;

/**
 * Ward for targets of triggered abilities. A spell's ward is weighed when it is cast (ComputerUtilCost), but a trigger
 * takes its target after the creature is down, usually with the mana spent: Ravenous Chupacabra cast with four lands
 * aimed at Wilson, Refined Grizzly (ward {2}) and was countered, again and again.
 */
public final class WardAi {
    private WardAi() {
    }

    /** True if the ward of this opposing permanent asks for more mana than the AI has left. */
    public static boolean unpayableWard(final Player ai, final Card tgt, final int manaLeft) {
        if (!tgt.hasKeyword(Keyword.WARD) || !tgt.isInPlay() || !tgt.getController().isOpponentOf(ai)) {
            return false;
        }
        final Cost ward = ComputerUtilCard.getTotalWardCost(tgt);
        return ward.hasManaCost() && ward.getTotalMana().getCMC() > manaLeft;
    }

    /** For a trigger, leaves out targets whose ward can't be paid, as long as enough other targets remain. */
    public static CardCollection dropUnpayableWard(final SpellAbility sa, final Player ai, final CardCollection targets) {
        if (sa == null || ai == null || !sa.isTrigger() || targets.isEmpty()) {
            return targets;
        }
        final int mana = ComputerUtilMana.getAvailableManaEstimate(ai, false);
        final CardCollection payable = CardLists.filter(targets, c -> !unpayableWard(ai, c, mana));
        return payable.size() >= Math.max(1, sa.getMinTargets()) ? payable : targets;
    }

    /**
     * True if casting this creature now wastes its enter-the-battlefield removal: the opposing permanent it would aim
     * at has a ward the mana left after casting can't pay. Better to wait a turn or two for the mana.
     */
    public static boolean etbRemovalWouldBeWarded(final Player ai, final SpellAbility spell) {
        final Card card = spell.getHostCard();
        if (card == null || !spell.isSpell() || spell.getPayCosts() == null) {
            return false;
        }
        int manaLeft = ComputerUtilMana.getAvailableManaEstimate(ai, false);
        if (spell.getPayCosts().getTotalMana() != null) {
            manaLeft -= spell.getPayCosts().getTotalMana().getCMC();
        }
        for (final Trigger t : card.getTriggers()) {
            if (t.getMode() != TriggerType.ChangesZone || !ZoneType.Battlefield.toString().equals(t.getParam("Destination"))
                    || !t.getParamOrDefault("ValidCard", "").contains("Self")) {
                continue;
            }
            final SpellAbility etb = t.ensureAbility();
            if (etb == null || !etb.usesTargeting() || !isRemoval(etb)) {
                continue;
            }
            etb.setActivatingPlayer(ai);
            final CardCollection targets = CardLists.getTargetableCards(ai.getOpponents().getCardsIn(ZoneType.Battlefield), etb);
            if (targets.isEmpty()) {
                continue;
            }
            final Card best = ComputerUtilCard.getBestRemovalTargetAI(ai, targets);
            if (best != null && unpayableWard(ai, best, manaLeft)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isRemoval(final SpellAbility sa) {
        if (sa.getApi() == ApiType.Destroy) {
            return true;
        }
        return sa.getApi() == ApiType.ChangeZone && "Battlefield".equals(sa.getParam("Origin"))
                && !"Battlefield".equals(sa.getParam("Destination"));
    }
}
