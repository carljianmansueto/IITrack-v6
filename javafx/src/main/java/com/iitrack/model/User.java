package com.iitrack.model;

import java.io.Serializable;
import java.time.LocalDate;

public class User implements Serializable {
    private static final long serialVersionUID = 2L;

    private final String id;
    private String name;
    private final String email;
    private String salt;
    private String passwordHash;
    private final LocalDate joined;

    public User(String id, String name, String email, String salt, String passwordHash, LocalDate joined) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.salt = salt;
        this.passwordHash = passwordHash;
        this.joined = joined;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getEmail() { return email; }
    public String getSalt() { return salt; }
    public String getPasswordHash() { return passwordHash; }
    public LocalDate getJoined() { return joined; }

    public void setCredentials(String salt, String passwordHash) {
        this.salt = salt;
        this.passwordHash = passwordHash;
    }
}
