/// <reference types="cypress" />
export {};
// log_run_modal.cy.ts
// C3 smoke: on a huddle the user has joined and which has already started,
// the "Log Your Run" CTA opens a modal. Submitting valid distance + duration
// (no Strava link → MANUAL source) closes the modal with a success toast.
// Validation errors stay in the modal and don't submit.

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
            email: `run_${suffix}_${ts}@test.com`,
            password: 'password123',
            alias: `Run${suffix}${ts}`,
            realName: `Run ${suffix}`,
        },
        failOnStatusCode: false,
    }).then((res) => {
        expect(res.status, `signup ${suffix}`).to.be.oneOf([200, 201]);
        const d = res.body.data || res.body;
        return { token: d.accessToken || d.token, userId: d.userId, alias: `Run${suffix}${ts}` };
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

const stubChattyEndpoints = () => {
    cy.intercept('POST', '/api/me/heartbeat', { statusCode: 200, body: { status: 'ok' } });
    cy.intercept('POST', '/api/me/location', { statusCode: 200, body: { status: 'ok' } });
    cy.intercept('POST', '/api/me/fcm-token', { statusCode: 200, body: { status: 'ok' } });
    cy.intercept('GET', '/api/notifications**', { statusCode: 200, body: { content: [], totalElements: 0 } });
};

describe('C3 — Log Your Run modal', () => {
    let runnerToken = '', runnerId = '', runnerAlias = '';
    let huddleId = '';

    before(() => {
        signup('runner').then((r) => { runnerToken = r.token; runnerId = r.userId; runnerAlias = r.alias; });

        // Create a huddle that's "started now" — the server allows startTime up to
        // 1 minute in the past (clock-drift grace in HuddleService), and we want
        // canLogRun=hasStarted=true on the detail page. Auto-joins the creator.
        //
        // CAVEAT: server compares against LocalDateTime.now() (no timezone), so
        // we must send LOCAL time, not UTC — toISOString() is UTC and would put
        // the start time hours off in a non-UTC timezone.
        cy.then(() => {
            const start = new Date(Date.now() - 30 * 1000); // 30s ago, within grace
            const end = new Date(Date.now() + 90 * 60 * 1000);
            const pad = (n: number) => String(n).padStart(2, '0');
            const fmt = (d: Date) =>
                `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T` +
                `${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`;

            return cy.request({
                method: 'POST', url: `${API}/huddles`, headers: auth(runnerToken),
                body: {
                    title: `Log Run Smoke ${ts}`,
                    description: 'c3 manual run smoke',
                    lat: 12.9698, lon: 77.7499, locationName: 'Whitefield, Bangalore',
                    startTime: fmt(start), endTime: fmt(end),
                    maxParticipants: 10, genderFilter: 'EVERYONE',
                },
                failOnStatusCode: false,
            }).then((res) => {
                expect(res.status, `create huddle: ${JSON.stringify(res.body)}`).to.be.oneOf([200, 201]);
                huddleId = res.body.id;
            });
        });
    });

    it('happy path — manual distance + duration → MANUAL source, modal closes', () => {
        expect(huddleId).to.have.length.greaterThan(8);
        stubChattyEndpoints();

        // Capture the POST so we can verify the payload + response shape
        cy.intercept('POST', `/api/huddles/*/run`).as('submitRun');

        cy.visit(`/huddles/${huddleId}`, {
            onBeforeLoad: seedBeforeLoad(runnerToken, runnerId, runnerAlias),
        });

        cy.contains(/Log Your Run/i, { timeout: 15000 }).click();

        // Modal is open
        cy.contains('Log your run', { timeout: 5000 }).should('be.visible');

        // 5.0 km @ 25:00 (5:00 /km pace expected from the server)
        cy.contains(/^Distance/i).parent().find('input[type="number"]').type('5.0');
        cy.contains(/^Duration/i).parent().find('input[type="number"]').first().type('25');
        // Leave Strava URL blank → MANUAL source

        cy.contains(/🔥\s*Log Run/i).click();

        cy.wait('@submitRun').then((interception) => {
            expect(interception.response?.statusCode, 'POST /run status').to.eq(200);
            const body: any = interception.response?.body;
            expect(body.source, 'source enum').to.eq('MANUAL');
            expect(Number(body.distanceKm)).to.eq(5);
            expect(body.durationSeconds).to.eq(1500); // 25 * 60
            expect(body.paceSecondsPerKm).to.eq(300); // 1500 / 5
            expect(body.stravaUrl, 'no Strava url for MANUAL').to.be.oneOf([null, undefined]);
        });

        // Modal dismisses after success
        cy.contains('Log your run').should('not.exist');
    });

    it('client-side validation rejects invalid Strava URL before hitting the API', () => {
        // This time the run-submit POST should NEVER fire (client gate stops it)
        let postFired = false;
        cy.intercept('POST', `/api/huddles/*/run`, (req) => {
            postFired = true;
            req.continue();
        });

        stubChattyEndpoints();
        cy.visit(`/huddles/${huddleId}`, {
            onBeforeLoad: seedBeforeLoad(runnerToken, runnerId, runnerAlias),
        });

        cy.contains(/Log Your Run/i, { timeout: 15000 }).click();
        cy.contains('Log your run', { timeout: 5000 }).should('be.visible');

        // Garbage URL + valid distance/duration
        cy.contains(/^Strava URL/i).parent().find('input').type('https://example.com/run/42');
        cy.contains(/^Distance/i).parent().find('input[type="number"]').type('5.0');
        cy.contains(/^Duration/i).parent().find('input[type="number"]').first().type('25');

        cy.contains(/🔥\s*Log Run/i).click();

        // Inline form error renders, the modal stays open, the POST was not sent
        cy.contains(/Strava URL must look like/i).should('be.visible');
        cy.contains('Log your run').should('be.visible'); // modal still open
        cy.wrap(null).then(() => {
            expect(postFired, 'POST should not have fired').to.eq(false);
        });
    });
});
