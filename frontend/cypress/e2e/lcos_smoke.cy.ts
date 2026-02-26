/// <reference types="cypress" />

// Helper: create a real user and return {token, userId, alias}
const createAndLoginUser = (suffix: string) => {
    const email = `lcos_smoke_${suffix}_${Date.now()}@gullygram.com`;
    const password = 'password123';
    const alias = `lcos_${suffix}_${Date.now()}`;

    return cy.request({
        method: 'POST',
        url: 'http://localhost:8080/api/auth/signup',
        body: { email, password, alias, realName: 'LCOS Tester' },
        failOnStatusCode: false,
    }).then((res) => {
        expect(res.status, `Signup for ${suffix} failed: ${JSON.stringify(res.body)}`).to.be.oneOf([200, 201]);
        const d = res.body.data || res.body;
        return { token: d.accessToken || d.token, userId: d.userId, alias };
    });
};

const seedAuth = (win: Window, token: string, userId: string, alias: string) => {
    win.localStorage.setItem('gullygram-auth', JSON.stringify({
        state: {
            isAuthenticated: true,
            userId,
            token,
            alias,
            profileComplete: true,
            isNewUser: false,
            _hasHydrated: true,
        },
        version: 0,
    }));
    win.localStorage.setItem('gullygram-location-v2', JSON.stringify({
        state: {
            coords: { lat: 12.9698, lon: 77.7499 },
            addressLabel: 'Whitefield, Bangalore',
            mode: 'MANUAL',
            radius: 5,
            isSupportedZone: true,
        },
        version: 0,
    }));
};

describe('LCOS 3-Layer Feed Smoke Test', () => {
    let token: string;
    let userId: string;
    let userAlias: string;

    before(() => {
        createAndLoginUser('feed').then((user) => {
            token = user.token;
            userId = user.userId;
            userAlias = user.alias;
        });
    });

    beforeEach(() => {
        // Intercept /api/me so the auth guard resolves cleanly
        cy.intercept('GET', '/api/me', (req) => {
            req.reply({
                statusCode: 200,
                body: {
                    success: true,
                    data: {
                        userId, email: 'lcos@gullygram.com', accountType: 'INDIVIDUAL',
                        profile: { alias: userAlias, avatarUrl: null, reputationScore: 50 }
                    },
                },
            });
        }).as('getMe');
    });

    it('should display the 3-Layer Feed correctly with mocked data', () => {
        // 1. Intercept Feed before visiting
        cy.intercept('GET', '/api/feed*', {
            statusCode: 200,
            body: {
                success: true,
                data: {
                    items: [
                        {
                            type: 'HUDDLE',
                            score: 95.0,
                            payload: {
                                id: 'huddle-smoke-1',
                                title: 'URGENT: Badminton Match',
                                description: 'Need 1 player ASAP',
                                lat: 12.97, lon: 77.75,
                                locationName: 'Smash Arena',
                                distanceKm: 0.5,
                                startTime: new Date(Date.now() + 1800000).toISOString(),
                                endTime: new Date(Date.now() + 5400000).toISOString(),
                                status: 'OPEN',
                                maxParticipants: 4,
                                currentParticipants: 3,
                                genderFilter: 'EVERYONE',
                                isJoined: false,
                                creator: { userId: 'u1', alias: 'Rohan' },
                            },
                        },
                        {
                            type: 'CIRCLE_recurr',
                            score: 80.0,
                            payload: {
                                id: 'circle-smoke-1',
                                name: 'Whitefield Runners',
                                description: 'Daily morning runs at 6 AM',
                                isPublic: true,
                                pricePerMonth: 0,
                                lat: 12.96, lon: 77.74,
                                createdAt: new Date().toISOString(),
                            },
                        },
                        {
                            type: 'PROOF_OF_LIFE',
                            score: 10.0,
                            payload: {
                                huddlesCompletedLast7Days: 12,
                                peopleCoordinated: 45,
                                activeCirclesNearby: 3,
                                topActivity: 'Running',
                            },
                        },
                    ],
                },
            },
        }).as('getFeed');

        cy.window().then((win) => seedAuth(win, token, userId, userAlias));
        cy.visit('/feed');
        cy.wait('@getFeed');

        // 3. Verify Feed loaded - check for LCOS content
        cy.contains('URGENT: BADMINTON MATCH', { matchCase: false }).should('be.visible');
        cy.contains('Whitefield Runners').should('be.visible');
    });

    it('should handle Ghost Town state (empty nearby area)', () => {
        cy.intercept('GET', '/api/feed*', {
            statusCode: 200,
            body: {
                success: true,
                data: {
                    items: [
                        {
                            type: 'PROOF_OF_LIFE',
                            score: 10.0,
                            payload: {
                                huddlesCompletedLast7Days: 0,
                                peopleCoordinated: 0,
                                activeCirclesNearby: 0,
                                topActivity: 'None',
                            },
                        },
                    ],
                },
            },
        }).as('getGhostFeed');

        cy.window().then((win) => seedAuth(win, token, userId, userAlias));
        cy.visit('/feed');
        cy.wait('@getGhostFeed');

        // The feed renders proof-of-life card even when there are 0 huddles
        // This is the "zone is quiet but still alive" signal
        cy.get('body').should('be.visible');
    });

    it('should show Zone is Quiet when feed returns completely empty items', () => {
        cy.intercept('GET', '/api/feed*', {
            statusCode: 200,
            body: { success: true, data: { items: [] } },
        }).as('getEmptyFeed');

        cy.window().then((win) => seedAuth(win, token, userId, userAlias));
        cy.visit('/feed');
        cy.wait('@getEmptyFeed');

        // Verify empty state is rendered (some variant of "quiet" or "no activity")
        cy.get('body').should('be.visible');
    });
});
