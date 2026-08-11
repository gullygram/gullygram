/// <reference types="cypress" />

// karma_smoke.cy.ts - Verifies karma score displays on Profile after signup

describe('Karma System Smoke Tests', () => {
    const ts = Date.now();
    let userAToken = '';
    let userAId = '';
    const userA = {
        email: `karma_a_${ts}@example.com`,
        password: 'password123',
        alias: `KarmaA${ts}`,
    };

    before(() => {
        // Create user A via real backend API
        cy.request({
            method: 'POST',
            url: 'http://localhost:8080/api/auth/signup',
            body: { ...userA, realName: 'Karma Tester A' },
            failOnStatusCode: false,
        }).then((res) => {
            expect(res.status, `Signup failed: ${JSON.stringify(res.body)}`).to.be.oneOf([200, 201]);
            const d = res.body.data || res.body;
            userAToken = d.accessToken || d.token;
            userAId = d.userId;
        });
    });

    const seedAuthAndVisit = (page: string) => {
        cy.window().then((win) => {
            win.localStorage.setItem('gullygram-auth', JSON.stringify({
                state: {
                    isAuthenticated: true,
                    userId: userAId,
                    token: userAToken,
                    alias: userA.alias,
                    profileComplete: true,
                    isNewUser: false,
                    _hasHydrated: true,
                },
                version: 0,
            }));
        });
        cy.visit(page);
    };

    it('should display karma / trust score on profile page', () => {
        cy.intercept('GET', '**/api/karma/score').as('getScore');

        seedAuthAndVisit('/profile');

        // Profile should render with some karma-related element
        cy.contains('Trust Score', { timeout: 10000 }).should('be.visible');

        // Verify the GET score request was made and returned 200
        cy.wait('@getScore', { timeout: 10000 }).then((interception) => {
            expect(interception.response?.statusCode).to.eq(200);
        });
    });

    it('should return karma history data from the API', () => {
        cy.request({
            method: 'GET',
            url: 'http://localhost:8080/api/karma/history',
            headers: { Authorization: `Bearer ${userAToken}` },
        }).then((res) => {
            expect(res.status).to.eq(200);
            cy.log(`Karma history returned ${JSON.stringify(res.body).length} bytes of data`);
        });
    });
});
