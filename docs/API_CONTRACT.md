# Suggested REST API contract

Base URL: `http://localhost:8080/api`. Protected endpoints use `Authorization: Bearer <JWT>`.

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/auth/register` | Create pending account and send registration OTP |
| POST | `/auth/verify-email` | Verify email OTP; activate account |
| POST | `/auth/login` | Login verified account |
| POST | `/auth/forgot-password` | Validate email and send reset link |
| POST | `/auth/reset-password` | Consume 15-minute reset token |
| POST | `/auth/google` | Verify Google ID token |
| GET | `/users/me` | Current profile, including account status and deactivation deadline |
| PUT | `/users/me` | Update full name, age, phone and address; email is read-only |
| PUT | `/users/me` | Update editable profile fields; email excluded |
| POST | `/users/me/deactivation` | Schedule deactivation for 24 hours |
| DELETE | `/users/me/deactivation` | Cancel pending deactivation within grace period |
| POST | `/donations` | Create donation with coordinates, radius and up to 10 image keys |
| GET | `/donations/nearby?latitude=&longitude=&radiusKm=` | Receiver search; applies both radius limits |
| GET | `/donations/mine` | Donor's listings and statuses |
| POST | `/donations/{id}/requests` | Request an eligible available donation |
| GET | `/requests/incoming` | Requests for current user's donations |
| GET | `/requests/mine` | Receiver's requests |
| PATCH | `/requests/{id}/accept` | Atomic donor acceptance/reservation |
| PATCH | `/requests/{id}/reject` | Reject request |
| POST | `/requests/{id}/handover-otp` | Donor creates/sends pickup OTP |
| POST | `/requests/{id}/complete` | Receiver submits handover OTP; completes pickup |
| POST | `/requests/{id}/cancel` | Receiver cancels before completion |
| GET | `/history/donations` | Only completed donations |
| GET | `/history/collections` | Only OTP-verified completed collections |

The profile and deactivation endpoints above are implemented in this ZIP. The remaining donation/request endpoints are a target contract and are not all implemented. See `IMPLEMENTATION_STATUS.md`.
