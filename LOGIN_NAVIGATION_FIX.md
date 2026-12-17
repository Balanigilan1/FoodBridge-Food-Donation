# Login and registration navigation fix

This update fixes the landing-page Login and Create Account navigation.

Changes:
- `/login`, `/register`, `/verify-email`, `/forgot-password`, and `/reset-password` are directly reachable from the public landing page.
- The Login page navigates to `/dashboard` only after the backend returns a successful response containing both a JWT token and user object.
- The registration page continues to navigate to `/verify-email` after the backend accepts registration. It does not log the user in or navigate to the dashboard.
- On application startup, the frontend validates any saved JWT against `GET /api/users/me`. Invalid/expired sessions are cleared.
- Dashboard and Profile remain protected and require a valid backend-confirmed session.

After extracting:
1. Start the Spring Boot backend.
2. In the frontend folder, run `npm install` if needed.
3. Run `npm run dev`.
4. Open the Vite URL and test Create account -> Register -> OTP verification -> Login -> Dashboard.

Build note: The frontend dependency installation timed out in the build environment, so a Vite production build could not be confirmed here. The ZIP structure and edited source files were checked.
