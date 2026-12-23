package com.betterspawnprotect;

import net.neoforged.neoforge.server.permission.events.PermissionGatherEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class AccessTest {
    @ParameterizedTest
    @CsvSource({
            "0, false, false",
            "1, false, false",
            "2, false, true",
            "4, false, true",
            "0, true, true",
            "1, true, true",
            "2, true, true",
    })
    void operatorsAndNodeHoldersBypass(int opLevel, boolean node, boolean expected) {
        assertEquals(expected, Access.canBypass(required -> opLevel >= required, () -> node));
    }

    @Test
    void registersTheBypassNode() {
        PermissionGatherEvent.Nodes event = new PermissionGatherEvent.Nodes();
        Access.register(event);
        assertEquals(Set.of(Access.BYPASS), Set.copyOf(event.getNodes()));
        assertEquals("betterspawnprotect.bypass", Access.BYPASS.getNodeName());
    }

    @Test
    void nodeIsNotGrantedByDefault() {
        assertFalse(Access.BYPASS.getDefaultResolver().resolve(null, new UUID(0, 0)));
    }
}
