package com.paylink.paylink.account;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AgentTest {

    private AccountHolder createAgentHolder() {
        return new AccountHolder(
                UUID.randomUUID(),
                HolderType.AGENT,
                "Ahmed Ali",
                "01098765432"
        );
    }

    @Test
    void createAgent_shouldStoreHolderAndAgentCode() {

        AccountHolder holder = createAgentHolder();

        Agent agent = new Agent(holder, "AGENT-001");

        assertEquals(holder, agent.getAccountHolder());
        assertEquals(holder.getAccountHolderId(),
                agent.getAccountHolderId());
        assertEquals("AGENT-001", agent.getAgentCode());
    }

    @Test
    void createAgent_shouldRejectNonAgentHolder() {

        AccountHolder customerHolder = new AccountHolder(
                UUID.randomUUID(),
                HolderType.CUSTOMER,
                "Mona Ahmed",
                "01012345678"
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> new Agent(customerHolder, "AGENT-001")
        );
    }

    @Test
    void createAgent_shouldRejectBlankAgentCode() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new Agent(createAgentHolder(), " ")
        );
    }

    @Test
    void createAgent_shouldRejectAgentCodeExceeding30Characters() {

        String longCode = "A".repeat(31);

        assertThrows(
                IllegalArgumentException.class,
                () -> new Agent(createAgentHolder(), longCode)
        );
    }
}