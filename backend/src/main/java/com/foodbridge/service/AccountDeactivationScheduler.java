package com.foodbridge.service;

import com.foodbridge.repo.UserRepository; 
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Component
public class AccountDeactivationScheduler {
    private final UserRepository users;
    private final UserAccountService accounts;

    public AccountDeactivationScheduler(UserRepository users, UserAccountService accounts) {
        this.users = users;
        this.accounts = accounts;
    }

    @Scheduled(fixedDelay = 60_000)
    @Transactional
    public void processExpiredDeactivations() {
        LocalDateTime now = LocalDateTime.now();
        users.findByAccountStatusAndDeactivationAtLessThanEqual("DEACTIVATION_PENDING", now)
                .forEach(user -> accounts.archiveIfDue(user, now));
    }
}
