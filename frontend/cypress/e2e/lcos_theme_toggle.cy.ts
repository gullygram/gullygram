/**
 * Smoke Test: Dark / Light Mode Theme Toggle
 *
 * Verifies:
 * 1. Login → Settings navigation works
 * 2. The theme toggle switch is visible in the Appearance section
 * 3. Clicking the toggle switches from dark to light mode (data-theme attribute)
 * 4. CSS variable `--bg-base` changes to the light mode value
 * 5. Toggling back restores dark mode
 * 6. Theme persists across a page reload (localStorage)
 */

const API = 'http://localhost:8080/api';

// Reuse an existing test user or create one ad hoc
const TEST_USER = {
    email: `theme_smoke_${Date.now()}@test.com`,
    password: 'TestPass123!',
    alias: `theme_${Date.now()}`.slice(0, 20),
};

const authHeader = (token: string) => ({ Authorization: `Bearer ${token}` });

describe('🎨 Theme Toggle Smoke Test', () => {
    let token: string;

    before(() => {
        // Register + login via API so we land straight in the app
        cy.request({ method: 'POST', url: `${API}/auth/signup`, body: TEST_USER, failOnStatusCode: false })
            .then(() => {
                cy.request({ method: 'POST', url: `${API}/auth/login`, body: { email: TEST_USER.email, password: TEST_USER.password } })
                    .then((res) => {
                        token = res.body.data.accessToken;

                        // Inject auth state into localStorage so the React app thinks we're logged in
                        cy.window().then((win) => {
                            const authState = {
                                state: {
                                    userId: res.body.data.userId,
                                    alias: TEST_USER.alias,
                                    token: res.body.data.accessToken,
                                    isAuthenticated: true,
                                    profileComplete: true,
                                    isNewUser: false,
                                    _hasHydrated: true,
                                },
                                version: 0,
                            };
                            win.localStorage.setItem('gullygram-auth', JSON.stringify(authState));
                            // Start in dark mode explicitly
                            win.localStorage.setItem('gullygram-theme', JSON.stringify({ state: { theme: 'dark' }, version: 0 }));
                        });
                    });
            });
    });

    it('navigates to Settings and toggles theme from dark → light → dark, persists on reload', () => {
        // ── Step 1: Visit Settings directly (we already have auth in localStorage)
        cy.visit('/settings');

        // ── Step 2: Confirm we're in dark mode — html element should have data-theme="dark"
        cy.get('html').should('have.attr', 'data-theme', 'dark');
        cy.log('✅ Initial state: dark mode confirmed');

        // ── Step 3: The Appearance section heading should be visible
        cy.contains('Appearance').should('be.visible');

        // ── Step 4: "Dark Mode" label should be visible
        cy.contains('Dark Mode').should('be.visible');
        cy.log('✅ Dark Mode label visible');

        // ── Step 5: Click the toggle button
        cy.get('[aria-label="Toggle theme"]').should('be.visible').click();

        // ── Step 6: Confirm switch to light mode
        cy.get('html').should('have.attr', 'data-theme', 'light');
        cy.contains('Light Mode').should('be.visible');
        cy.log('✅ Switched to light mode');

        // ── Step 7: Verify --bg-base CSS variable is the light mode value
        cy.window().then((win) => {
            const bgBase = win.getComputedStyle(win.document.documentElement)
                .getPropertyValue('--bg-base')
                .trim();
            // Light mode bg-base is #EFF4FF
            expect(bgBase).to.equal('#EFF4FF');
            cy.log(`✅ --bg-base resolved to ${bgBase} (light mode confirmed via CSS var)`);
        });

        // ── Step 8: Verify localStorage was updated to light
        cy.window().then((win) => {
            const stored = JSON.parse(win.localStorage.getItem('gullygram-theme') || '{}');
            expect(stored.state.theme).to.equal('light');
            cy.log('✅ localStorage persisted as light');
        });

        // ── Step 9: Reload and verify light mode persists
        cy.reload();
        cy.get('html').should('have.attr', 'data-theme', 'light');
        cy.contains('Light Mode').should('be.visible');
        cy.log('✅ Theme persisted after reload');

        // ── Step 10: Toggle back to dark
        cy.get('[aria-label="Toggle theme"]').click();
        cy.get('html').should('have.attr', 'data-theme', 'dark');
        cy.contains('Dark Mode').should('be.visible');
        cy.log('✅ Toggled back to dark mode');

        // ── Step 11: Verify --bg-base resolves to dark value
        cy.window().then((win) => {
            const bgBase = win.getComputedStyle(win.document.documentElement)
                .getPropertyValue('--bg-base')
                .trim();
            expect(bgBase).to.equal('#0a0a12');
            cy.log(`✅ --bg-base resolved to ${bgBase} (dark mode confirmed via CSS var)`);
        });
    });
});
