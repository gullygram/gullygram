/// <reference types="cypress" />
export {};
// huddle_hosted_by_badge.cy.ts
// A2 smoke: when a circle huddle is created with a separate `hostUserId`,
// the feed card shows a "Hosted by <alias>" chip and the huddle detail
// surfaces the host name. Mirrors the auth + seed pattern used by
// huddle_after_action_report.cy.ts.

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
        method: 'POST',
        url: `${API}/auth/signup`,
        body: {
            email: `host_${suffix}_${ts}@test.com`,
            password: 'password123',
            alias: `Host${suffix}${ts}`,
            realName: `Host ${suffix}`,
        },
        failOnStatusCode: false,
    }).then((res) => {
        expect(res.status, `signup ${suffix}: ${JSON.stringify(res.body)}`).to.be.oneOf([200, 201]);
        const d = res.body.data || res.body;
        return { token: d.accessToken || d.token, userId: d.userId, alias: `Host${suffix}${ts}` };
    });

const auth = (token: string) => ({ Authorization: `Bearer ${token}` });

/**
 * Returns an onBeforeLoad callback that seeds auth + location in the target
 * window BEFORE the SPA bootstraps. Setting these via cy.window().then(...)
 * after the fact writes to whatever Cypress origin happens to be active and
 * the app's hydration runs before the write lands → redirect to /login.
 */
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

describe('A2 — Hosted-by badge on huddle card', () => {
    let creatorToken = '', creatorId = '', creatorAlias = '';
    let hostToken = '', hostId = '', hostAlias = '';
    let circleId = '', huddleId = '';

    before(() => {
        // 1. Sign up two users
        signup('creator').then((c) => { creatorToken = c.token; creatorId = c.userId; creatorAlias = c.alias; });
        signup('host').then((h) => { hostToken = h.token; hostId = h.userId; hostAlias = h.alias; });

        // 2. Creator creates a circle (auto-becomes OWNER)
        cy.then(() => cy.request({
            method: 'POST', url: `${API}/circles`, headers: auth(creatorToken),
            body: {
                name: `Hosted By Circle ${ts}`,
                description: 'Co-host model smoke',
                isPublic: true,
                lat: 12.9698, lon: 77.7499,
            },
            failOnStatusCode: false,
        }).then((res) => {
            expect(res.status, `create circle: ${JSON.stringify(res.body)}`).to.be.oneOf([200, 201]);
            circleId = res.body.id;
        }));

        // 3. Host joins the circle so they're a valid hostUserId
        cy.then(() => cy.request({
            method: 'POST', url: `${API}/circles/${circleId}/join`, headers: auth(hostToken),
            failOnStatusCode: false,
        }).then((res) => { expect(res.status, `host joins circle: ${JSON.stringify(res.body)}`).to.eq(200); }));

        // 4. Creator creates a circle huddle with `host` user assigned.
        // Start time = tomorrow so the feed's "upcoming" filter surfaces it.
        const tomorrow = new Date();
        tomorrow.setDate(tomorrow.getDate() + 1);
        tomorrow.setHours(7, 0, 0, 0);
        const tomorrowPlus2h = new Date(tomorrow);
        tomorrowPlus2h.setHours(9, 0, 0, 0);
        const fmt = (d: Date) => d.toISOString().slice(0, 19); // strip ms + Z
        cy.then(() => cy.request({
            method: 'POST', url: `${API}/huddles`, headers: auth(creatorToken),
            body: {
                title: `Hosted Run ${ts}`,
                description: 'Saturday weekly',
                lat: 12.9698, lon: 77.7499, locationName: 'Whitefield, Bangalore',
                startTime: fmt(tomorrow), endTime: fmt(tomorrowPlus2h),
                maxParticipants: 10, genderFilter: 'EVERYONE',
                circleId,
                hostUserId: hostId,
            },
            failOnStatusCode: false,
        }).then((res) => {
            expect(res.status, `create huddle w/ host: ${JSON.stringify(res.body)}`).to.be.oneOf([200, 201]);
            huddleId = res.body.id;
            expect(res.body.hostId, 'hostId echoed in response').to.eq(hostId);
        }));
    });

    /**
     * The app's axios response interceptor wipes localStorage + redirects to /login
     * on ANY 401/403 from a non-auth endpoint. Heartbeat / FCM-token / WS-info calls
     * fired on mount can race ahead with stub responses on a test bench, so stub them
     * out before each visit to keep the seeded auth alive.
     */
    const stubChattyEndpoints = () => {
        cy.intercept('POST', '/api/me/heartbeat', { statusCode: 200, body: { status: 'ok' } }).as('heartbeat');
        cy.intercept('POST', '/api/me/location', { statusCode: 200, body: { status: 'ok' } }).as('location');
        cy.intercept('POST', '/api/me/fcm-token', { statusCode: 200, body: { status: 'ok' } }).as('fcm');
        cy.intercept('GET', '/api/notifications**', { statusCode: 200, body: { content: [], totalElements: 0 } }).as('notifs');
    };

    it('Huddle detail page renders the hosted huddle title (auth seeded pre-bootstrap)', () => {
        // Sanity: before() must have populated huddleId — guards against silent-pass regression.
        expect(huddleId, 'huddleId from before() hook').to.be.a('string').and.have.length.greaterThan(8);
        expect(creatorToken, 'creatorToken from before()').to.be.a('string').and.have.length.greaterThan(8);

        stubChattyEndpoints();
        cy.visit(`/huddles/${huddleId}`, {
            onBeforeLoad: seedBeforeLoad(creatorToken, creatorId, creatorAlias),
        });
        cy.contains(`Hosted Run ${ts}`, { timeout: 20000 }).should('be.visible');
    });

    it('Feed card shows "Hosted by <alias>" chip when host differs from creator', () => {
        stubChattyEndpoints();
        cy.visit('/', {
            onBeforeLoad: seedBeforeLoad(creatorToken, creatorId, creatorAlias),
        });
        // Feed.tsx:84 uppercases the title at render time; match accordingly.
        cy.contains(`HOSTED RUN ${ts}`, { timeout: 20000 }).should('be.visible');
        cy.contains(`Hosted by ${hostAlias}`, { timeout: 5000 }).should('be.visible');
    });
});
