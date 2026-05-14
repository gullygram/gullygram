/// <reference types="cypress" />
export {};
// streak_chip.cy.ts
// D1 smoke: after a fresh signup, the streak counter is 0 (chip hidden,
// "Start your streak" placeholder shown). After RSVPing a huddle, the
// streak ticks to 1 and the chip becomes visible on both /profile and
// /dashboard. End-to-end exercises HuddleService.joinHuddle → StreakService.tick.

Cypress.on('uncaught:exception', (err) => {
    if (
        err.message.includes("Cannot read properties of null (reading 'document')") ||
        err.message.includes('ResizeObserver loop') ||
        err.message.includes('leaflet')
    ) { return false; }
});

const API = 'http://localhost:8080/api';
const ts = Date.now();

const signup = (suffix: string) =>
    cy.request({
        method: 'POST', url: `${API}/auth/signup`,
        body: {
            email: `streak_${suffix}_${ts}@test.com`,
            password: 'password123',
            alias: `Strk${suffix}${ts}`,
            realName: `Streak ${suffix}`,
        },
        failOnStatusCode: false,
    }).then((res) => {
        expect(res.status, `signup ${suffix}`).to.be.oneOf([200, 201]);
        const d = res.body.data || res.body;
        return { token: d.accessToken || d.token, userId: d.userId, alias: `Strk${suffix}${ts}` };
    });

const auth = (token: string) => ({ Authorization: `Bearer ${token}` });

const seedBeforeLoad = (token: string, userId: string, alias: string) =>
    (win: Cypress.AUTWindow) => {
        win.localStorage.setItem('gullygram-auth', JSON.stringify({
            state: {
                isAuthenticated: true, userId, token, alias,
                profileComplete: true, isNewUser: false, _hasHydrated: true,
            },
            version: 0,
        }));
        win.localStorage.setItem('gullygram-location-v2', JSON.stringify({
            state: {
                coords: { lat: 12.9698, lon: 77.7499 },
                addressLabel: 'Whitefield, Bangalore',
                mode: 'MANUAL', radius: 5, isSupportedZone: true,
            },
            version: 0,
        }));
    };

// Axios interceptor wipes auth on 401/403 from non-auth routes. Stub
// the chatty mount-time endpoints so a transient 403 doesn't bounce
// the session back to /login. We deliberately do NOT stub /api/me so
// the streak value comes from the real DB.
const stubChattyEndpoints = () => {
    cy.intercept('POST', '/api/me/heartbeat', { statusCode: 200, body: { status: 'ok' } });
    cy.intercept('POST', '/api/me/location', { statusCode: 200, body: { status: 'ok' } });
    cy.intercept('POST', '/api/me/fcm-token', { statusCode: 200, body: { status: 'ok' } });
    cy.intercept('GET', '/api/notifications**', { statusCode: 200, body: { content: [], totalElements: 0 } });
};

describe('D1 — daily streak chip', () => {
    let runnerToken = '', runnerId = '', runnerAlias = '';
    let creatorToken = '';
    let huddleId = '';

    before(() => {
        // Two users: one creator (will host the huddle), one runner (the streak subject)
        signup('runner').then((r) => { runnerToken = r.token; runnerId = r.userId; runnerAlias = r.alias; });
        signup('creator').then((c) => { creatorToken = c.token; });

        // Creator schedules a huddle tomorrow morning that the runner can RSVP to.
        cy.then(() => {
            const tomorrow = new Date();
            tomorrow.setDate(tomorrow.getDate() + 1);
            tomorrow.setHours(7, 0, 0, 0);
            const end = new Date(tomorrow);
            end.setHours(9, 0, 0, 0);
            const fmt = (d: Date) => d.toISOString().slice(0, 19);

            return cy.request({
                method: 'POST', url: `${API}/huddles`, headers: auth(creatorToken),
                body: {
                    title: `Streak Smoke ${ts}`,
                    description: 'd1 streak chip smoke',
                    lat: 12.9698, lon: 77.7499, locationName: 'Whitefield, Bangalore',
                    startTime: fmt(tomorrow), endTime: fmt(end),
                    maxParticipants: 10, genderFilter: 'EVERYONE',
                },
                failOnStatusCode: false,
            }).then((res) => {
                expect(res.status, `create huddle: ${JSON.stringify(res.body)}`).to.be.oneOf([200, 201]);
                huddleId = res.body.id;
            });
        });
    });

    it('fresh user sees the "Start your streak" placeholder', () => {
        expect(runnerToken, 'runner token from before()').to.have.length.greaterThan(8);
        stubChattyEndpoints();

        cy.visit('/profile', {
            onBeforeLoad: seedBeforeLoad(runnerToken, runnerId, runnerAlias),
        });
        // Profile renders the placeholder when streakCount is 0/null.
        cy.contains(/Start your streak/i, { timeout: 15000 }).should('be.visible');
    });

    it('RSVP ticks streak to 1 and chip becomes visible on /profile', () => {
        // RSVP via the API (uses the real HuddleService.joinHuddle path,
        // which fires streakService.tick).
        cy.request({
            method: 'POST', url: `${API}/huddles/${huddleId}/join`,
            headers: auth(runnerToken),
            failOnStatusCode: false,
        }).then((res) => { expect(res.status, `join: ${JSON.stringify(res.body)}`).to.eq(200); });

        // Verify directly via API that the streak is now 1.
        cy.request({
            method: 'GET', url: `${API}/me`, headers: auth(runnerToken),
        }).then((res) => {
            const profile = res.body.data ?? res.body;
            expect(profile.streakCount, `streakCount after RSVP`).to.eq(1);
        });

        // Now render the profile and assert the chip is visible with "1 day streak"
        stubChattyEndpoints();
        cy.visit('/profile', {
            onBeforeLoad: seedBeforeLoad(runnerToken, runnerId, runnerAlias),
        });
        cy.contains(/1\s*day\s*streak/i, { timeout: 15000 }).should('be.visible');
        cy.contains(/Start your streak/i).should('not.exist');
    });

    it('Dashboard also surfaces the streak chip', () => {
        stubChattyEndpoints();
        cy.visit('/dashboard', {
            onBeforeLoad: seedBeforeLoad(runnerToken, runnerId, runnerAlias),
        });
        cy.contains(/day\s*streak/i, { timeout: 15000 }).should('be.visible');
    });
});
