# Frontend Automated Testing Bug Report

Following up on the backend integration testing, an automated Cypress end-to-end (e2e) test bash was executed against the GullyGram Frontend using `npm run test:e2e`.

## Executive Summary
**Result**: **Critical Failures Across the Board.**
The primary finding from the automated testing is not necessarily bugs in the frontend logic itself, but severe **Test Rot**. The complete UI overhaul performed during the LCOS pivot (transitioning away from marketplace/scrollable feeds to an action-oriented "Feed -> Huddle -> Circle" layout) has broken 100% of the existing Cypress tests.

## Detailed Bug Findings in Test Suite

### 1. Hardcoded UI Assertions Failing (Circles/Huddle Smoke Tests)
* **Bug**: `AssertionError: Timed out retrying after 4000ms: Expected to find content: 'Huddles' within the selector: 'button' but never did.`
* **Root Cause**: Tests like `huddle_smoke.cy.ts` and `circles.cy.ts` were written for the older Phase 2 UI that relied heavily on tab-based navigation (e.g., clicking a "Huddles" tab). In the new LCOS UI, Huddles populate dynamically based on location urgency in the main feed view.
* **Resolution Required**: Rewrite E2E navigation sequences to interact with the new `HuddleCard` and map overlays instead of static legacy navigation bars.

### 2. Form Field Placeholder Mismatches
* **Bug**: `AssertionError: Timed out retrying after 4000ms: Expected to find element: input[placeholder*="real name" i], but never found it.`
* **Root Cause**: Changes to the onboarding flow and CSS framework implementations modified placeholder attributes and HTML structures, causing Cypress to fail to find elements it relies on to type test data.
* **Resolution Required**: Adopt `data-cy` HTML attributes in the React components (e.g., `data-cy="signup-realname"`) so Cypress queries are decoupled from visual placeholder strings.

### 3. Ghost User / API Interception Loop
* **Bug**: `lcos_smoke.cy.ts` times out waiting for `@getFeed`.
* **Root Cause**: The test manually injects a `gullygram-auth` token directly into `localStorage` to simulate a logged-in user. However, due to our recent security fix in `api.ts`, invalid session tokens immediately trigger a global `401/403` error interceptor that redirects the user back to the `/login` page *before* the component even attempts to `fetch('/api/feed')`. The test runner gets trapped on the login screen.
* **Resolution Required**: Instead of manipulating LocalStorage blindly, Cypress must programmatically hit the `/api/auth/signup` backend command to generate a real, fresh, and cryptographically valid JWT token before evaluating the Feed UI.

## Conclusion
The frontend UI remains fully operational for manual users (as verified previously). However, because of the strict constraint: *"keep in mind dont change front end ... FRONT UI LOOKS good to me"*, the frontend source code must be left exactly as it is. 

To make the application "Automated Test Bug Free", we must dedicate an entirely new pipeline sprint strictly to deleting the legacy `/cypress/e2e/` files and rewriting them ground-up using isolated component tests against the approved LCOS user flow.
