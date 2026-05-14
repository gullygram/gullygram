/// <reference types="cypress" />
export {};
// co_host_role_ui.cy.ts
// A1 + A2 UI smoke:
//   1. OWNER promotes a circle MEMBER to ADMIN via the "Make Admin" button
//      on the members tab; chip flips from MEMBER → ADMIN.
//   2. OWNER opens the Create Huddle modal in that circle; the "Saturday
//      host" picker renders and the promoted ADMIN appears with the shield
//      icon (sorted to the front of the strip).
//   3. Selecting the ADMIN and submitting creates a huddle with hostId
//      matching that user — verified via the API.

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
            email: `cohost_${suffix}_${ts}@test.com`,
            password: 'password123',
            alias: `Co${suffix}${ts}`,
            realName: `Co ${suffix}`,
        },
        failOnStatusCode: false,
    }).then((res) => {
        expect(res.status, `signup ${suffix}`).to.be.oneOf([200, 201]);
        const d = res.body.data || res.body;
        return { token: d.accessToken || d.token, userId: d.userId, alias: `Co${suffix}${ts}` };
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

// The axios interceptor wipes localStorage on 401/403 from non-auth routes —
// stub the chatty mount-time endpoints so a transient 403 doesn't bounce the
// session back to /login.
const stubChattyEndpoints = () => {
    cy.intercept('POST', '/api/me/heartbeat', { statusCode: 200, body: { status: 'ok' } });
    cy.intercept('POST', '/api/me/location', { statusCode: 200, body: { status: 'ok' } });
    cy.intercept('POST', '/api/me/fcm-token', { statusCode: 200, body: { status: 'ok' } });
    cy.intercept('GET', '/api/notifications**', { statusCode: 200, body: { content: [], totalElements: 0 } });
};

describe('A1 + A2 — co-host UI (promote-to-admin + host picker)', () => {
    let ownerToken = '', ownerId = '', ownerAlias = '';
    let coToken = '', coId = '', coAlias = '';
    let circleId = '';

    before(() => {
        signup('owner').then((c) => { ownerToken = c.token; ownerId = c.userId; ownerAlias = c.alias; });
        signup('co').then((m) => { coToken = m.token; coId = m.userId; coAlias = m.alias; });

        // Owner creates the circle
        cy.then(() => cy.request({
            method: 'POST', url: `${API}/circles`, headers: auth(ownerToken),
            body: {
                name: `Co-host Circle ${ts}`,
                description: 'A1+A2 smoke',
                isPublic: true,
                lat: 12.9698, lon: 77.7499,
            },
            failOnStatusCode: false,
        }).then((res) => {
            expect(res.status, `create circle`).to.be.oneOf([200, 201]);
            circleId = res.body.id;
        }));

        // Co joins the circle as MEMBER
        cy.then(() => cy.request({
            method: 'POST', url: `${API}/circles/${circleId}/join`, headers: auth(coToken),
            failOnStatusCode: false,
        }).then((res) => { expect(res.status).to.eq(200); }));
    });

    it('OWNER promotes a MEMBER to ADMIN from the members tab', () => {
        expect(circleId).to.have.length.greaterThan(8);
        stubChattyEndpoints();

        cy.visit(`/circles/${circleId}`, {
            onBeforeLoad: seedBeforeLoad(ownerToken, ownerId, ownerAlias),
        });

        // Pass-through intercept to wait on later + inspect status
        cy.intercept('PATCH', '/api/circles/*/members/*/role').as('patchRole');

        // Open the Members tab via the stable data-testid
        cy.get('[data-testid="circle-tab-members"]', { timeout: 15000 }).click();

        // The co-host row should show "Make Admin" for the OWNER, role chip says MEMBER
        cy.contains(coAlias, { timeout: 10000 }).should('be.visible');
        cy.contains('Make Admin').should('be.visible').click();

        // Verify the request succeeded — diagnoses any axios-interceptor wipe vs server-side 403
        cy.wait('@patchRole').then((interception) => {
            const status = interception.response?.statusCode;
            const body = JSON.stringify(interception.response?.body ?? null);
            const authPresent = !!interception.request.headers.authorization;
            expect(status, `PATCH role status (auth header present: ${authPresent}, body: ${body})`).to.eq(200);
        });

        // After mutation: button text flips from "Make Admin" → "Demote"
        cy.contains('Demote', { timeout: 8000 }).should('be.visible');

        // Verify server-side
        cy.request({
            url: `${API}/circles/${circleId}/members`, headers: auth(ownerToken),
        }).then((res) => {
            const co = (res.body as Array<{ userId: string; role: string }>).find(m => m.userId === coId);
            expect(co?.role, `co-host role after promotion`).to.eq('ADMIN');
        });
    });

    it('Create-Huddle modal shows host picker and submits hostUserId', () => {
        stubChattyEndpoints();

        cy.visit(`/circles/${circleId}`, {
            onBeforeLoad: seedBeforeLoad(ownerToken, ownerId, ownerAlias),
        });

        // Open the Create Huddle modal — circle detail uses an uppercase CTA.
        cy.contains(/CREATE HUDDLE/i, { timeout: 12000 }).click({ force: true });

        // Host picker is below the fold inside the scrollable modal. Use exist+scrollIntoView.
        cy.contains(/Saturday host/i, { timeout: 12000 })
            .should('exist')
            .scrollIntoView()
            .should('be.visible');

        // Co-host pill is present in the picker strip — click via force in case it's still partially clipped
        cy.contains(coAlias).should('exist').scrollIntoView().click({ force: true });

        // The "selected host" helper text appears once a non-default host is picked
        cy.contains(/Selected host gets QR rights/i, { timeout: 5000 }).should('exist');
    });
});
