package com.paytabs.router.security;

import com.paytabs.router.model.AppUser;
import com.paytabs.router.model.Role;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Repository
public class InMemoryUserRepository {

    private final ConcurrentHashMap<String, AppUser> users = new ConcurrentHashMap<>();

    public InMemoryUserRepository(PasswordEncoder passwordEncoder) {
        save(new AppUser(
                "admin@paytabs.com",
                passwordEncoder.encode("Admin@123"),
                "PayTabs Super Admin",
                Role.SUPER_ADMIN,
                null
        ));
        save(new AppUser(
                "john.doe@paytabs.com",
                passwordEncoder.encode("Customer@123"),
                "John Doe",
                Role.CUSTOMER,
                "4123456789012345"
        ));
        save(new AppUser(
                "jane.smith@paytabs.com",
                passwordEncoder.encode("Customer@123"),
                "Jane Smith",
                Role.CUSTOMER,
                "4987654321098765"
        ));
        save(new AppUser(
                "robert.brown@paytabs.com",
                passwordEncoder.encode("Customer@123"),
                "Robert Brown",
                Role.CUSTOMER,
                "4000123456789012"
        ));
    }

    public void save(AppUser user) {
        users.put(user.username().toLowerCase(), user);
    }

    public Optional<AppUser> findByUsername(String username) {
        if (username == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(users.get(username.trim().toLowerCase()));
    }
}
