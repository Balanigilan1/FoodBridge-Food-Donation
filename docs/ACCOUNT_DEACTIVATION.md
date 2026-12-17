# FoodBridge profile and account deactivation

## Profile page

After login, open **My Profile** from the dashboard header. The page calls:

- `GET /api/users/me` to load the current profile.
- `PUT /api/users/me` to update full name, age, phone and address.

The email is deliberately not accepted in the update request and is displayed read-only in the frontend.

## 24-hour deactivation flow

1. The user selects **Deactivate Account** and confirms the browser confirmation prompt.
2. `POST /api/users/me/deactivation` changes the account status to `DEACTIVATION_PENDING` and stores a deadline 24 hours in the future.
3. The user can log in during the grace period and select **Cancel Deactivation**.
4. `DELETE /api/users/me/deactivation` restores the status to `ACTIVE` and clears the deadline.
5. `AccountDeactivationScheduler` checks once per minute for expired requests.
6. At expiry, the user's profile details are copied into `deactivated_users`. The password hash is intentionally not copied.

## Why the original users row is retained as a placeholder

`donations` and `food_requests` have foreign keys to `users`. Physically deleting a user row would either fail because of those constraints or require destructive changes to historical donations and requests. To preserve that history, the archive process:

- stores the original profile data in `deactivated_users`;
- replaces the original user's name, email and password with non-personal placeholder values;
- clears profile contact/location fields;
- marks the original row `DEACTIVATED`.

The original email is released from `users` and can be used for a future registration. Historical donation/request rows still reference the placeholder row by its original numeric ID.

## Database

Hibernate creates/updates the `deactivated_users` table because `spring.jpa.hibernate.ddl-auto=update` is configured. Back up the database before testing this feature. Do not manually delete users or disable foreign-key checks.

## Local verification

Run the backend and frontend, then follow the profile/deactivation checks in `TESTING_CHECKLIST.md`. The scheduler runs every 60 seconds, so a deadline that has passed may take up to about one minute to process. For a quick test, use a disposable test account and set its `deactivation_at` to a past time while its status is `DEACTIVATION_PENDING`.
