package org.screamingsandals.bedwars.custom;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class PlayerStateTest {

    @Test
    void combatTagLastsTenSeconds() {
        PlayerState state = new PlayerState();
        UUID attacker = UUID.randomUUID();
        state.recordAttack(attacker, 1_000L);
        assertEquals(attacker, state.recentAttacker(11_000L));
        assertNull(state.recentAttacker(11_001L));
    }

    @Test
    void newAttackReplacesPreviousAttacker() {
        PlayerState state = new PlayerState();
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        state.recordAttack(first, 1_000L);
        state.recordAttack(second, 5_000L);
        assertEquals(second, state.recentAttacker(14_000L));
        assertNull(state.recentAttacker(15_001L));
    }

    @Test
    void nullAttackerIsIgnoredAndClearRemovesTag() {
        PlayerState state = new PlayerState();
        UUID attacker = UUID.randomUUID();
        state.recordAttack(null, 1_000L);
        assertNull(state.recentAttacker(1_000L));
        state.recordAttack(attacker, 1_000L);
        state.clearAttack();
        assertNull(state.recentAttacker(1_000L));
    }
}
