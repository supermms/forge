package forge.ai;

import forge.game.ability.ApiType;
import forge.game.card.Card;
import forge.game.keyword.Keyword;
import forge.game.phase.PhaseHandler;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.AbilitySub;
import forge.game.spellability.SpellAbility;
import forge.game.trigger.Trigger;
import forge.game.trigger.TriggerType;
import forge.game.zone.ZoneType;

/**
 * Cheap noncreature spells that draw a card (Expedite, Shore Up, Crash Through, Preordain, ...) are worth casting for the
 * spell itself when the AI has payoffs for casting noncreature spells (prowess, Young Pyromancer, Monastery Mentor,
 * Guttersnipe, Storm-Kiln Artist, Archmage Emeritus). The API AI judged each spell by its first effect alone (haste on a
 * creature that can already attack is worth nothing) and kept them in hand for the whole game.
 */
public final class SpellslingerAi {
    private SpellslingerAi() {
    }

    /** Casts the cantrip for its payoffs: true when the AI should play it, with targets already chosen. */
    public static boolean castForPayoff(final Player ai, final SpellAbility sa) {
        try {
            if (!isCantrip(ai, sa) || !hasPayoff(ai) || !goodTiming(ai, sa)) {
                return false;
            }
            if (!ComputerUtilCost.canPayCost(sa, ai, false)) {
                return false;
            }
            if (sa.usesTargeting() || hasTargetingSub(sa)) {
                sa.resetTargets();
                if (!SpellApiToAi.Converter.get(sa).doTrigger(ai, sa, true) || !sa.isTargetNumberValid()
                        || !targetsAreSensible(ai, sa)) {
                    sa.resetTargets();
                    return false;
                }
            }
            return true;
        } catch (final RuntimeException e) {
            return false; // a refinement only: never let it break a turn
        }
    }

    /** a noncreature spell paid with mana alone, mana value at most two, whose effects include drawing a card */
    static boolean isCantrip(final Player ai, final SpellAbility sa) {
        final Card host = sa.getHostCard();
        if (host == null || !sa.isSpell() || host.isCreature() || host.isLand() || host.getCMC() > 2
                || sa.getPayCosts() == null || !sa.getPayCosts().isOnlyManaCost()) {
            return false;
        }
        for (SpellAbility ab = sa; ab != null; ab = ab.getSubAbility()) {
            if (ab.getApi() == ApiType.Draw && !"Opponent".equals(ab.getParam("Defined"))
                    && !"Player.Opponent".equals(ab.getParam("Defined"))) {
                return true;
            }
        }
        return false;
    }

    /** prowess on a creature, or a permanent that triggers on the AI casting a noncreature, instant or sorcery spell */
    static boolean hasPayoff(final Player ai) {
        for (final Card c : ai.getCardsIn(ZoneType.Battlefield)) {
            if (c.isCreature() && c.hasKeyword(Keyword.PROWESS)) {
                return true;
            }
            for (final Trigger t : c.getTriggers()) {
                if (t.getMode() != TriggerType.SpellCast) {
                    continue;
                }
                final String valid = t.getParamOrDefault("ValidCard", "");
                final String who = t.getParamOrDefault("ValidActivatingPlayer", "");
                if (who.startsWith("You") && (valid.contains("nonCreature") || valid.contains("Instant")
                        || valid.contains("Sorcery"))) {
                    return true;
                }
            }
        }
        return false;
    }

    /** before combat when a prowess creature attacks, otherwise in the second main phase or the opponent's end step */
    private static boolean goodTiming(final Player ai, final SpellAbility sa) {
        final PhaseHandler ph = ai.getGame().getPhaseHandler();
        if (!ai.getGame().getStack().isEmpty()) {
            return false;
        }
        if (ph.is(PhaseType.MAIN1, ai)) {
            return ProwessTiming.worthBeforeCombat(ai, sa);
        }
        if (ph.is(PhaseType.MAIN2, ai)) {
            return true;
        }
        return ph.is(PhaseType.END_OF_TURN) && ph.isPlayerNextTurn(ai);
    }

    private static boolean hasTargetingSub(final SpellAbility sa) {
        for (AbilitySub sub = sa.getSubAbility(); sub != null; sub = sub.getSubAbility()) {
            if (sub.usesTargeting()) {
                return true;
            }
        }
        return false;
    }

    /** a helpful effect lands on the AI's own cards, a harmful one on the opponent's */
    private static boolean targetsAreSensible(final Player ai, final SpellAbility sa) {
        for (SpellAbility ab = sa; ab != null; ab = ab.getSubAbility()) {
            if (!ab.usesTargeting()) {
                continue;
            }
            final boolean curse = ab.isCurse() || ab.getApi() == ApiType.DealDamage || ab.getApi() == ApiType.Destroy;
            for (final Card c : ab.getTargets().getTargetCards()) {
                if (curse == ai.equals(c.getController())) {
                    return false;
                }
            }
            for (final Player p : ab.getTargets().getTargetPlayers()) {
                if (curse && ai.equals(p)) {
                    return false;
                }
            }
        }
        return true;
    }
}
