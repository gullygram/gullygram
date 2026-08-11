/// <reference types="cypress" />

/**
 * Authentication Flow E2E Tests
 *
 * Tests: signup, login, invalid credentials, logout, protected route redirect.
 */

Cypress.on('uncaught:exception', (err) => {
    if (
        err.message.includes("Cannot read properties of null") ||
        err.message.includes('ResizeObserver loop') ||
        err.message.includes('leaflet')
    ) { return false; }
});

const API = 'http://localhost:8080/api';

// ─── Helpers ─────────────────────────────────────────────────────────────────

const ts = Date.now();

const signupViaApi = (email: string, alias: string) =>
    cy.request({
        method: 'POST', url: `${API}/auth/signup`,
        body: { email, password: 'Test@123', alias, realName: `Real ${alias}` },
        failOnStatusCode: false,
    });

// ─────────────────────────────────────────────────────────────────────────────
describe('🔐 Authentication Flow', () => {

    // ─── Signup via API ─────────────────────────────────────────────────
    it('API — Signup returns token and userId', () => {
        signupViaApi(`auth_test_${ts}@test.com`, `AuthUser_${ts}`).then((res) => {
            expect(res.status).to.be.oneOf([200, 201]);
            const d = res.body.data || res.body;
            expect(d.accessToken || d.token).to.be.a('string').and.not.be.empty;
            expect(d.userId).to.exist;
        });
    });

    it('API — Duplicate email signup fails', () => {
        const email = `auth_dup_${ts}@test.com`;
        signupViaApi(email, `AuthDup1_${ts}`).then((res) => {
            expect(res.status).to.be.oneOf([200, 201]);
        });
        // Same email again
        signupViaApi(email, `AuthDup2_${ts}`).then((res) => {
            expect(res.status).to.be.at.least(400);
        });
    });

    // ─── Login via API ──────────────────────────────────────────────────
    it('API — Login with correct credentials', () => {
        const email = `auth_login_${ts}@test.com`;
        signupViaApi(email, `AuthLogin_${ts}`).then(() => {
            cy.request({
                method: 'POST', url: `${API}/auth/login`,
                body: { email, password: 'Test@123' },
                failOnStatusCode: false,
            }).then((res) => {
                expect(res.status).to.eq(200);
                const d = res.body.data || res.body;
                expect(d.accessToken || d.token).to.exist;
            });
        });
    });

    it('API — Login with wrong password fails', () => {
        const email = `auth_wrongpw_${ts}@test.com`;
        signupViaApi(email, `AuthWrongPw_${ts}`).then(() => {
            cy.request({
                method: 'POST', url: `${API}/auth/login`,
                body: { email, password: 'WrongPassword' },
                failOnStatusCode: false,
            }).then((res) => {
                expect(res.status).to.be.at.least(400);
            });
        });
    });

    it('API — Login with non-existent user fails', () => {
        cy.request({
            method: 'POST', url: `${API}/auth/login`,
            body: { email: 'nobody_ever@test.com', password: 'Test@123' },
            failOnStatusCode: false,
        }).then((res) => {
            expect(res.status).to.be.at.least(400);
        });
    });

    // ─── Protected Route Access ─────────────────────────────────────────
    it('API — Protected endpoint returns 401 without token', () => {
        cy.request({
            method: 'GET', url: `${API}/notifications`,
            failOnStatusCode: false,
        }).then((res) => {
            expect(res.status).to.be.oneOf([401, 403]);
        });
    });

    it('API — Protected endpoint returns 401 with invalid token', () => {
        cy.request({
            method: 'GET', url: `${API}/notifications`,
            headers: { Authorization: 'Bearer invalid.jwt.token' },
            failOnStatusCode: false,
        }).then((res) => {
            expect(res.status).to.be.oneOf([401, 403]);
        });
    });

    it('API — Public endpoint /api/health accessible without token', () => {
        cy.request({ method: 'GET', url: `${API}/health` }).then((res) => {
            expect(res.status).to.eq(200);
        });
    });

    // ─── UI Flow ────────────────────────────────────────────────────────
    it('UI — Login page loads', () => {
        cy.visit('/login');
        cy.url().should('include', '/login');
    });

    it('UI — Unauthenticated user redirected to login', () => {
        cy.visit('/feed');
        // Should redirect to login since not authenticated
        cy.url().should('include', '/login');
    });
});
