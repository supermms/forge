package forge.ai;

import forge.game.ability.ApiType;
import forge.game.card.Card;
import forge.game.combat.Combat;
import forge.game.phase.PhaseHandler;
import forge.game.phase.PhaseType;
import forge.game.spellability.SpellAbility;
import forge.game.trigger.Trigger;
import forge.game.trigger.TriggerType;

/**
 * Keywords a creature gives itself when it attacks ("Whenever this creature attacks, it gains deathtouch and
 * indestructible until end of turn": Agent of the Shadow Thieves on Wilson, Refined Grizzly). The combat prediction
 * already counted the +1/+1 of such triggers but judged survival by the keywords the creature had before attacking, so
 * the AI kept an attacker home that no blocker could kill.
 */
public final class AttackTriggerKeywords {
    private AttackTriggerKeywords() {
    }

    /** true when the attacker is about to be declared and one of its own attack triggers gives it the keyword */
    public static boolean gains(final Card attacker, final String keyword, final Combat combat) {
        try {
            // the game's own combat tells whether the attack (and its trigger) already happened; the combat passed in
            // may be a hypothetical one the AI builds to test blocks
            final Combat real = attacker == null ? null : attacker.getGame().getCombat();
            if (attacker == null || !attacker.isCreature() || (real != null && real.isAttacking(attacker))) {
                return false;
            }
            final PhaseHandler ph = attacker.getGame().getPhaseHandler();
            if (!ph.isPlayerTurn(attacker.getController()) || ph.getPhase().isAfter(PhaseType.COMBAT_DECLARE_ATTACKERS)) {
                return false;
            }
            for (final Trigger t : attacker.getTriggers()) {
                if (t.getMode() != TriggerType.Attacks || !"Card.Self".equals(t.getParam("ValidCard"))) {
                    continue;
                }
                if (t.hasParam("CheckSVar") && !leaderCondition(t)) {
                    continue; // an intervening condition the AI cannot judge before attacking
                }
                for (SpellAbility ab = t.ensureAbility(); ab != null; ab = ab.getSubAbility()) {
                    if (ab.getApi() == ApiType.Pump && "Self".equals(ab.getParamOrDefault("Defined", "Self"))
                            && !ab.usesTargeting() && ab.getParamOrDefault("KW", "").contains(keyword)) {
                        return true;
                    }
                }
            }
        } catch (final RuntimeException e) {
            return false; // a prediction refinement only
        }
        return false;
    }

    /** "if no opponent has more life than that player": true when attacking the opponent with the most life */
    private static boolean leaderCondition(final Trigger t) {
        return t.getParam("CheckSVar").contains("LifeTotal")
                && t.getParamOrDefault("SVarCompare", "").contains("OppGreatestLifeTotal");
    }
}
