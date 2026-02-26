/// <reference types="cypress" />
export { };
// circles.cy.ts - Tests the Circle Flow via DashboardHub.
// Uses API signup + localStorage seeding for auth. No UI signup each time.

Cypress.on('uncaught:exception', (err) => {
    if (
        err.message.includes("Cannot read properties of null (reading 'document')") ||
        err.message.includes('ResizeObserver loop') ||
        err.message.includes('leaflet')
    ) { return false; }
});

// ─── Module-level state ───────────────────────────────────────────────────────
const ts = Date.now();
let authToken = '';
let authUserId = '';
let authAlias = '';

const seedAuth = () => {
    cy.window().then((win) => {
        win.localStorage.setItem('gullygram-auth', JSON.stringify({
            state: {
                isAuthenticated: true,
                userId: authUserId,
                token: authToken,
                alias: authAlias,
                profileComplete: true,
                isNewUser: false,
                _hasHydrated: true,
            },
            version: 0,
        }));
    });
};

const visitDashboard = () => {
    seedAuth();
    cy.visit('/dashboard');
    cy.contains('My Hub', { timeout: 10000 }).should('be.visible');
};

// ─────────────────────────────────────────────────────────────────────────────
describe('Circle Flow - Complete Smoke Test', () => {
    before(() => {
        // Create user via API once
        cy.request({
            method: 'POST',
            url: 'http://localhost:8080/api/auth/signup',
            body: {
                email: `circle_${ts}@test.com`,
                password: 'password123',
                alias: `CircleTester${ts}`,
                realName: 'Circle Tester',
            },
            failOnStatusCode: false,
        }).then((res) => {
            expect(res.status).to.be.oneOf([200, 201]);
            const d = res.body.data || res.body;
            authToken = d.accessToken || d.token;
            authUserId = d.userId;
            authAlias = `CircleTester${ts}`;
        });
    });

    // ── Dashboard Hub ─────────────────────────────────────────────────────────
    describe('Dashboard Hub', () => {
        it('should navigate to dashboard and show My Hub header', () => {
            visitDashboard();
        });

        it('should display My Circles and Upcoming Huddles tabs', () => {
            visitDashboard();
            cy.contains('My Circles').should('be.visible');
            cy.contains('Upcoming Huddles').should('be.visible');
        });

        it('should show Create New Circle button', () => {
            visitDashboard();
            cy.contains('Create New Circle').should('be.visible');
        });

        it('should show Discover Circles Nearby button', () => {
            visitDashboard();
            cy.contains('Discover Circles Nearby').should('be.visible');
        });

        it('should show empty state when no circles exist', () => {
            visitDashboard();
            cy.contains('No circles yet').should('be.visible');
        });
    });

    // ── Create Circle Flow ────────────────────────────────────────────────────
    describe('Create Circle Flow', () => {
        it('should navigate to create circle page from dashboard', () => {
            visitDashboard();
            cy.contains('Create New Circle').click();
            cy.url().should('include', '/circles/create');
        });

        it('should successfully create a circle via API', () => {
            const circleName = `Test Circle ${ts}`;
            cy.request({
                method: 'POST',
                url: 'http://localhost:8080/api/circles',
                headers: { Authorization: `Bearer ${authToken}` },
                body: {
                    name: circleName,
                    description: 'Automated test circle for Cypress E2E testing',
                    isPublic: true,
                    lat: 12.9698,
                    lon: 77.7499,
                },
                failOnStatusCode: false,
            }).then((res) => {
                expect(res.status).to.be.oneOf([200, 201]);
                const circleId = (res.body.data || res.body).id;
                cy.log(`✅ Circle created: ${circleId}`);
                expect(circleId).to.be.ok;
            });
        });

        it('should show created circle in dashboard', () => {
            const circleName = `Test Circle ${ts}`;
            visitDashboard();
            // After API creation, dashboard should show the circle
            cy.contains(circleName, { timeout: 10000 }).should('be.visible');
        });
    });

    // ── Circle Discovery ──────────────────────────────────────────────────────
    describe('Circle Discovery', () => {
        it('should navigate to discovery page', () => {
            visitDashboard();
            cy.contains('Discover Circles Nearby').click();
            cy.url().should('include', '/circles/discover');
        });
    });

    // ── Tab Switching ─────────────────────────────────────────────────────────
    describe('Tab Switching', () => {
        it('should switch between Circles and Huddles tabs', () => {
            visitDashboard();
            // My Circles tab is active by default
            cy.contains('My Circles').should('be.visible');
            // Switch to Upcoming Huddles
            cy.contains('Upcoming Huddles').click();
            cy.contains('Upcoming Huddles').should('be.visible');
            cy.contains('Connect with backend huddle service').should('be.visible');
            // Switch back to My Circles
            cy.contains('My Circles').click();
            // Verify My Circles tab content is present
            cy.contains('Create New Circle').should('be.visible');
        });
    });

    // ── Settings / Logout ─────────────────────────────────────────────────────
    describe('Settings', () => {
        it('should display Log Out button on settings page', () => {
            seedAuth();
            cy.visit('/settings');
            cy.contains('Log Out', { timeout: 10000 }).should('be.visible');
        });
    });
});
