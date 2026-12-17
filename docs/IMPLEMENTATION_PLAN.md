# Complete implementation blueprint

## A. Account and identity

Use one user identity with `email`, `password_hash`, `full_name`, `age`, `phone`, `address`, `latitude`, `longitude`, `email_verified`, `account_status`, `created_at`, `updated_at`. A user may switch between donor and receiver modes at any time. Do not store one exclusive `DONOR` or `RECEIVER` role as a restriction; mode is a UI choice and authorization is based on ownership and the operation being performed.

### Registration

1. Validate all required fields on frontend and backend.
2. Require a valid email, age as a positive integer, exactly ten phone digits, nonblank address, and password length greater than six.
3. Reject duplicate email.
4. Hash the password with BCrypt.
5. Create the account as `PENDING_VERIFICATION` and generate a cryptographically random six-digit OTP.
6. Store only a hash of the OTP with `expires_at = now + 5 minutes`, attempt counter and purpose `REGISTRATION`.
7. Email the OTP. The verification page shows the registered email read-only and accepts only the OTP.
8. On a valid, unexpired OTP, set `email_verified=true`, status `ACTIVE`, consume the OTP, and direct the user to login. Never issue a login JWT at registration.
9. Reject login until email verification is complete. Return distinct user-facing errors for unregistered email and incorrect password as requested; avoid account enumeration in a public production system.

OTP protections: expire after five minutes, limit verification attempts (for example five), rate-limit sending, invalidate older active registration OTPs when issuing a new one, and never log OTP values.

## B. Login and reset password

- Login: email + password, BCrypt comparison, verified and active account required, JWT returned on success.
- Forgot password: validate email; requested UX is to display “Email is not registered” when absent. For public production, use a generic response to prevent email enumeration.
- For a registered account, generate a cryptographically random token; store SHA-256 hash only; email `/reset-password?token=...`; expire in exactly 15 minutes; single use.
- Reset page accepts new password and confirmation, validates equality and length > 6, submits token and new password. Backend checks hash, expiry and unused state, hashes the new password with BCrypt, consumes token, and invalidates other reset tokens.
- Google sign-in requires a Google Cloud OAuth web client ID, authorized JavaScript origins and redirect URI. The backend must verify the Google ID token audience and email verification. Never trust a user-supplied email from the browser.

## C. Profile and deactivation

- User can update name, age, phone, address and coordinates. Email is read-only.
- Password is changed only through the secure password reset flow (or a separate current-password-verified change-password endpoint).
- Deactivation sets `DEACTIVATION_PENDING` and `deactivation_at = now + 24 hours`. Recommended: block new requests and donations immediately, allow login only to cancel deactivation, and allow cancellation before the deadline. A scheduled backend job permanently anonymizes/deletes eligible records after the grace period while retaining only legally necessary audit records. Do not physically cascade-delete completed donation history without considering audit/legal needs.

## D. Donating and food listing

Donation fields: donor_id, title, category, description, quantity, unit, expiry_at, pickup_address, latitude, longitude, donor_radius_km, image object keys (0–10), status, created_at. Validate quantity > 0, expiry in future, radius 0–30 km, and maximum ten images. A radius of zero means exact-location-only matching; consider whether this is useful in a real deployment. Store images in S3 (or local storage for development), not MySQL BLOBs. Use signed upload URLs and validate file type/size server-side.

Current location: browser geolocation requires user permission and HTTPS in production (localhost is an exception). Reverse geocode coordinates to a readable address through a provider. If permission is denied, allow manual address and map pin selection. Never silently invent coordinates from a typed city.

## E. Receiver discovery — agreed distance rule

Both limits are independent upper bounds, measured from the donor's original food pickup coordinates to the receiver's selected/current coordinates.

`distanceKm = Haversine(donorLatitude, donorLongitude, receiverLatitude, receiverLongitude)`

A donation is shown/requestable only when:

`distanceKm <= donation.donorRadiusKm AND distanceKm <= receiver.searchRadiusKm AND donation.status == AVAILABLE AND expiry > now`

Do NOT add the radiuses. Do NOT calculate overlapping circles. Example: donor radius 20 km, receiver radius 15 km, actual distance 16 km => not eligible. Actual distance 12 km => eligible. Search radius choices can be 0, 5, 10, 15, 20, 25, 30 km. Donor chooses the maximum distance from which a receiver may come; it is not a promise that the donor delivers food.

The current intended product is pickup by receiver. If delivery is introduced later, model it as a separate fulfillment method and do not assume it.

## F. Reservation race condition

`System.currentTimeMillis()` is not a concurrency lock. Use a database transaction and atomic state transition. Example SQL pattern:

```sql
UPDATE donations
SET status = 'RESERVED', reserved_by_request_id = ?
WHERE id = ? AND status = 'AVAILABLE' AND expiry_at > CURRENT_TIMESTAMP;
```

Check the affected row count. Exactly one request can change AVAILABLE to RESERVED; all concurrent attempts that affect zero rows receive “This food has already been reserved.” Use a transaction to create the request and update donation status together. Add a unique constraint or equivalent guard preventing multiple active reservations for one donation.

Donor can accept or reject pending requests. If accepted, the donation becomes reserved for that receiver; other pending requests should be rejected/closed. If reservation is cancelled or expires before pickup, release it back to AVAILABLE only if still safe and not expired.

## G. Pickup handover and history

After donor accepts the request, contact details can be revealed to the accepted receiver only. When receiver arrives, donor requests a handover OTP; generate a separate random OTP for purpose `HANDOVER`, send it to donor (email initially), expiry e.g. 10 minutes, attempt-limited and hash stored. Donor shares OTP with receiver in person; receiver enters it in the app. Backend verifies OTP and confirms the accepted request belongs to the donor/receiver pair. Only then set request and donation to COMPLETED and create completed history. A request that is merely accepted is not completed history.

Keep registration OTP, password reset token and handover OTP separate by purpose and data model.

## H. Additional product improvements

- Food expiry and automatic hiding of expired listings.
- Receiver cancellation before collection; release reservation safely.
- Notifications for request, acceptance, rejection, cancellation and completion.
- Contact privacy until acceptance.
- Report listing/user and admin moderation for unsafe or spoiled food.
- Food safety guidance: allergens, preparation time, storage conditions and safe pickup window.
- Prevent duplicate active requests and self-requesting.
- Audit events for acceptance, cancellation and OTP completion.
- Pagination and server-side filtering for large datasets.
- Rate limiting for login, OTP, reset and request endpoints.
- Data retention and privacy policy before public launch.
