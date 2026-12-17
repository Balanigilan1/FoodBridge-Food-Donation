# Implementation status — read before use

This ZIP is a **working development baseline plus a detailed implementation blueprint**, not a fully completed, production-ready application. The existing login page JSX and shared visual style were preserved. Several authentication changes have been made in both frontend and backend, but the full food-sharing lifecycle still needs implementation and testing.

## Implemented in this ZIP

- Registration form with full name, email, password, confirmation, age, phone and address.
- Frontend and backend password-length validation: password must be longer than six characters.
- Ten-digit phone validation.
- Backend creates a pending account, hashes the password, generates a six-digit OTP, stores only its BCrypt hash and emails it with a five-minute expiry.
- OTP verification endpoint checks expiry and limits incorrect attempts; the verification page displays the email read-only and asks for the OTP.
- Successful email verification activates the account and returns the user to login; registration does not issue a JWT.
- Login rejects unverified accounts and distinguishes unknown email from incorrect password.
- Forgot-password endpoint returns an error for an unregistered email as requested; for a registered account it emails a reset link.
- Reset token is stored as a SHA-256 hash, expires after 15 minutes and is single-use; password is BCrypt hashed.
- Account identity is set up for both donor and receiver authorities; the dashboard has a Donor/Receiver mode switch.
- Dashboard now links to a Profile page. Profile details can be viewed and edited; registered email is read-only.
- Account deactivation can be scheduled for 24 hours and cancelled before the deadline. A scheduled backend task processes expired requests.
- When deactivation completes, the profile details are copied to `deactivated_users`; the original `users` row is anonymized and retained only as a foreign-key anchor for donation/request history. The password hash is not copied to the archive.
- `application.yml` was converted to `application.properties`.
- Existing frontend calls continue to use native `fetch()`.
- Secure AWS deployment guidance and detailed data model/API/test specifications are included.

## Not yet implemented end-to-end

- Google sign-in frontend button and client integration. Backend token verification endpoint exists, but you must create a Google Cloud OAuth client ID and connect the frontend SDK.
- Full donor/receiver dashboard redesign and broader account-management hardening.
- Donation coordinates, donor radius field, up to ten S3 image uploads and geolocation/reverse-geocoding flow.
- Receiver radius control and the agreed two-limit Haversine search filter. The rule is documented precisely in `IMPLEMENTATION_PLAN.md`, but is not yet wired into the donation API.
- Atomic database reservation, cancellation/release and concurrent-request tests.
- Handover OTP, completion endpoint and completed-only donor/receiver history.
- Food-expiry scheduler, notifications, moderation/reporting and full privacy/contact gating.
- Production AWS resources, CI/CD, SMTP, OAuth and S3 buckets. These require your AWS account, credentials and deliberate configuration; this ZIP does not deploy resources automatically.

## Verification limitations

The ZIP archive integrity was checked. A frontend production build could not be run because dependencies were not installed in this environment (`vite` was unavailable); Maven is also unavailable here, so a backend compile/test could not be run. Please run both builds on your Windows laptop using the commands in `TESTING_CHECKLIST.md` before relying on the application. Run the commands in `TESTING_CHECKLIST.md` on your Windows laptop before relying on the application.

I am listing these gaps explicitly so you are not misled into thinking that every requested feature is already operational just because its screen or documentation exists.
