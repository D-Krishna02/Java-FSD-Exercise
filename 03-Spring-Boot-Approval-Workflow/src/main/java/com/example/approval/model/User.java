package com.example.approval.model;

import com.example.approval.model.enums.Role;
import java.time.Instant;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/** Maps to the "users" collection. Never return this class directly from a controller. */
@Data
@NoArgsConstructor
@Document(collection = "users")
public class User {

    @Id
    private String id;

    private String name;

    @Indexed(unique = true)
    private String email;

    // Not used in this project (no login). Kept so documents imported from users.json keep their value.
    private String passwordHash;
    private Role role;
    private Boolean active = true;
    private Integer activeRequestCount = 0;
    private Instant lastLoginAt;
    private Instant createdAt;
    private Instant updatedAt;
    private Long version = 0L;
}
