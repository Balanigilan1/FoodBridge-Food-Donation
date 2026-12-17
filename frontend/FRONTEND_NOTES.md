# Frontend notes

This frontend uses React with one JSX file for each page and React Router for navigation. The API requests use the browser built-in `fetch()` method. Axios is not used or installed.

## Where to look

- `src/pages/LoginPage.jsx` - login request with `fetch()`
- `src/pages/RegisterPage.jsx` - registration request with `fetch()`
- `src/pages/ForgotPasswordPage.jsx` - forgot-password request with `fetch()`
- `src/pages/ResetPasswordPage.jsx` - reset-password request with `fetch()`
- `src/pages/DashboardPage.jsx` - donation and food-request requests with `fetch()`
- `src/api.js` - backend URL, common request headers and response handling
- `src/App.jsx` - page navigation routes

The code uses ordinary React functions, `useState`, `useEffect`, event handlers and `async/await`. It is intentionally kept readable so a beginner can follow and edit it.

## Important about login security

The browser `fetch()` method sends the HTTP request. After a successful login, the backend returns a JWT token. The frontend stores that token and sends it in the `Authorization: Bearer ...` header for protected actions. This is required by the Spring Security backend; it is separate from using Axios or fetch.
