package com.affiliatelink.profile.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.Table;

@Entity
@Table(name = "profile_admins")
@PrimaryKeyJoinColumn(name = "id")
public class Admin extends Profile {

    protected Admin() {
    }

    public Admin(String email, String passwordHash) {
        super(email, passwordHash);
    }
}