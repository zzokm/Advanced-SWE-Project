package com.paylink.accounts.web;

import com.paylink.accounts.persistence.AgentEntity;
import com.paylink.accounts.persistence.AgentRepository;
import com.paylink.accounts.persistence.WalletEntity;
import com.paylink.accounts.persistence.WalletRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Registers an agent and the wallet that receives the commission (FR-17). */
@RestController
@RequestMapping("/api/v1/agents")
public class AgentController {

    public record AgentRequest(@NotBlank String terminalId, @NotBlank String name) {}

    public record AgentResponse(UUID agentId, UUID walletId) {}

    private final AgentRepository agents;
    private final WalletRepository wallets;

    public AgentController(AgentRepository agents, WalletRepository wallets) {
        this.agents = agents;
        this.wallets = wallets;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public AgentResponse register(@Valid @RequestBody AgentRequest request) {
        AgentEntity agent = agents.save(new AgentEntity(request.terminalId(), request.name()));
        WalletEntity wallet = wallets.save(new WalletEntity(agent.getId(), "AGENT"));
        return new AgentResponse(agent.getId(), wallet.getId());
    }
}
