package com.paylink.accounts.web;

import com.paylink.accounts.service.CustomerService;
import com.paylink.accounts.service.RegisteredCustomer;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/customers")
public class CustomerController {

    private final CustomerService customers;

    public CustomerController(CustomerService customers) {
        this.customers = customers;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RegisterCustomerResponse register(@Valid @RequestBody RegisterCustomerRequest request) {
        RegisteredCustomer registered =
                customers.register(request.name(), request.phone(), request.email());
        return new RegisterCustomerResponse(
                registered.customerId(), registered.walletId(), registered.verificationLevel());
    }
}
