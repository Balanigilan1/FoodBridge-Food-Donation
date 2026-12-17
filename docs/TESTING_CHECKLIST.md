# Manual test checklist

## Account
- [ ] Registration rejects missing fields, invalid email, password of 6 or fewer characters, mismatched confirmation and phone not exactly 10 digits.
- [ ] Registration creates pending account and sends six-digit OTP.
- [ ] OTP page displays registered email read-only.
- [ ] Correct OTP within five minutes activates account and returns to login.
- [ ] Wrong OTP displays an error; expired OTP displays an expiry message; attempts are limited.
- [ ] Unverified account cannot log in.
- [ ] Unknown email and incorrect password show the agreed messages.
- [ ] Login returns JWT and protected routes reject missing/invalid JWT.

## Password reset
- [ ] Forgot page rejects invalid email format.
- [ ] Unknown email displays “Email is not registered”.
- [ ] Registered email receives reset link.
- [ ] Link works before 15 minutes; expired and already-used links fail.
- [ ] New password and confirmation must match; password is hashed; user returns to login.

## Profile and lifecycle
- [ ] Name, age, phone and address can be updated.
- [ ] Email is not editable in profile.
- [ ] Deactivation is scheduled for 24 hours; cancellation before deadline restores account.
- [ ] Pending deactivation blocks new donations/requests as defined.

## Donation and discovery
- [ ] Donation requires food name, quantity, category, expiry, address, coordinates and donor radius 0–30 km.
- [ ] Image upload accepts zero through ten images and rejects eleven.
- [ ] Geolocation permission denied offers manual address entry.
- [ ] Expired and unavailable donations are hidden.
- [ ] Both donor and receiver radius conditions are checked using donor/receiver original coordinates; radiuses are not added.
- [ ] Self-request is rejected.

## Reservation and completion
- [ ] Two simultaneous receiver requests cannot reserve the same donation.
- [ ] First successful database reservation wins; losing request gets already-reserved response.
- [ ] Donor can accept/reject; accepted contact details are revealed only to that receiver.
- [ ] Receiver can cancel before completion and donation can be released only when still valid.
- [ ] Handover OTP is separate from registration OTP and password reset token.
- [ ] Wrong/expired handover OTP cannot complete a request.
- [ ] Only successful handover OTP creates completed donor/receiver history.
- [ ] Pending/accepted requests do not appear in completed history.

## Run checks on Windows

Frontend:

```powershell
cd frontend
npm install
npm run build
```

Backend:

```powershell
cd backend
mvn clean test
mvn spring-boot:run
```

Test API requests with Postman or curl. Run two simultaneous acceptance requests to verify the race-condition protection at database level.

## Profile and account deactivation

- Sign in and open **My Profile** from the dashboard header.
- Confirm the registered email is displayed as read-only.
- Edit full name, age, 10-digit phone number and address; save and refresh to confirm persistence.
- Select **Deactivate Account** and confirm the prompt. Verify the profile shows `DEACTIVATION_PENDING` and a deadline approximately 24 hours ahead.
- Select **Cancel Deactivation** before the deadline. Verify the status returns to `ACTIVE` and the deadline clears.
- For scheduler testing only, set a test account's `deactivation_at` to a past timestamp while its status is `DEACTIVATION_PENDING`; wait up to one minute. Verify a row appears in `deactivated_users`, the old email is no longer in `users`, and the `users` row remains as an anonymized foreign-key anchor.
- Confirm existing donation and food-request records still load after account archival.
