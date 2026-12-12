package com.paylink.accounts.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/** A customer. New customers start at the BASIC verification level. */
@Entity
@Table(name = "customers")
public class CustomerEntity {

    public static final String BASIC = "BASIC";
    public static final String VERIFIED = "VERIFIED";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, unique = true)
    private String phone;

    private String email;

    @Column(name = "verification_level", nullable = false)
    private String verificationLevel = BASIC;

    protected CustomerEntity() {}

    public CustomerEntity(String name, String phone, String email) {
        this.name = name;
        this.phone = phone;
        this.email = email;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getPhone() {
        return phone;
    }

    public String getEmail() {
        return email;
    }

    public String getVerificationLevel() {
        return verificationLevel;
    }

    public void markVerified() {
        this.verificationLevel = VERIFIED;
    }
}
