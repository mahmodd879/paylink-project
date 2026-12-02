package com.paylink.paylink.account;

import jakarta.persistence.*;

import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "agent")
public class Agent {

    @Id
    @Column(
            name = "account_holder_id",
            nullable = false,
            updatable = false
    )
    private UUID accountHolderId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId
    @JoinColumn(
            name = "account_holder_id",
            nullable = false,
            updatable = false
    )
    private AccountHolder accountHolder;

    @Column(
            name = "agent_code",
            nullable = false,
            unique = true,
            length = 30
    )
    private String agentCode;

    protected Agent() {
        // Required by JPA
    }

    public Agent(AccountHolder accountHolder, String agentCode) {

        this.accountHolder = Objects.requireNonNull(accountHolder);
        this.accountHolderId = accountHolder.getAccountHolderId();

        if (accountHolder.getHolderType() != HolderType.AGENT) {
            throw new IllegalArgumentException(
                    "Account holder must be an agent"
            );
        }

        validateAgentCode(agentCode);

        this.agentCode = agentCode;
    }

    private void validateAgentCode(String agentCode) {
        if (agentCode == null
                || agentCode.isBlank()
                || agentCode.length() > 30) {

            throw new IllegalArgumentException(
                    "Agent code must contain 1 to 30 characters"
            );
        }
    }

    public UUID getAccountHolderId() {
        return accountHolderId;
    }

    public AccountHolder getAccountHolder() {
        return accountHolder;
    }

    public String getAgentCode() {
        return agentCode;
    }
}