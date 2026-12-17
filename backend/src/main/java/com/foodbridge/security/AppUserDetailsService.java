package com.foodbridge.security;

import com.foodbridge.repo.UserRepository; 
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class AppUserDetailsService implements UserDetailsService {
    private final UserRepository users;

    public AppUserDetailsService(UserRepository users) {
        this.users = users;
    }

    @Override
    public UserDetails loadUserByUsername(String email) {
        var user = users.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        if (!"ACTIVE".equals(user.getAccountStatus()) && !"DEACTIVATION_PENDING".equals(user.getAccountStatus())) {
            throw new UsernameNotFoundException("Account is deactivated");
        }
        return User.withUsername(user.getEmail())
                .password(user.getPassword())
                .authorities("ROLE_DONOR", "ROLE_RECEIVER")
                .build();
    }
}
