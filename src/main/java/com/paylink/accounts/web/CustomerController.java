package com.paylink.accounts.web;

import com.paylink.accounts.service.CustomerService;
import com.paylink.notifications.inbox.WorkspaceSessions;
import jakarta.servlet.http.HttpServletResponse;
import com.paylink.accounts.service.CustomerView;
import com.paylink.accounts.service.RegisteredCustomer;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/customers")
public class CustomerController {

    private final CustomerService customers;
    private final WorkspaceSessions sessions;

    public CustomerController(CustomerService customers, WorkspaceSessions sessions) {
        this.customers = customers;
        this.sessions = sessions;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RegisterCustomerResponse register(@Valid @RequestBody RegisterCustomerRequest request, HttpServletResponse response) {
        RegisteredCustomer registered =
                customers.register(request.name(), request.phone(), request.email());
        response.setHeader("X-PayLink-Session", sessions.issue(registered.customerId()));
        return new RegisterCustomerResponse(
                registered.customerId(), registered.walletId(), registered.verificationLevel());
    }

    public record SignInRequest(@jakarta.validation.constraints.NotBlank String identifier) {}

    @PostMapping("/sign-in")
    public RegisterCustomerResponse signIn(
            @Valid @RequestBody SignInRequest request, HttpServletResponse response) {
        CustomerView view = customers.findByIdentifier(request.identifier());
        if (view.walletId() == null) {
            throw new IllegalStateException("No wallet is attached to this customer account");
        }
        response.setHeader("X-PayLink-Session", sessions.issue(view.id()));
        return new RegisterCustomerResponse(
                view.id(), view.walletId(), view.verificationLevel());
    }

    @GetMapping("/{customerId}")
    public CustomerResponse get(@PathVariable UUID customerId) {
        CustomerView view = customers.find(customerId);
        return new CustomerResponse(
                view.id(),
                view.name(),
                view.phone(),
                view.email(),
                view.verificationLevel(),
                view.walletId());
    }
}
