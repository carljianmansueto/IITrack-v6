package com.iitrack.model;

import java.io.Serializable;
import java.time.LocalDateTime;

/** One person's place in an item's claim line, with their answer to the finder's verification question. */
public record Claim(String userId, String answer, LocalDateTime date) implements Serializable {
    private static final long serialVersionUID = 2L;
}
