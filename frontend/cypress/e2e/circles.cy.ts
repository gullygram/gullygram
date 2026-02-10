/// <reference types="cypress" />

describe('Circle Flow - Complete Smoke Test', () => {
    const testUser = {
        email: `circle_test_${Date.now()}@test.com`,
        password: 'password123',
        alias: `CircleTester${Date.now()}`,
        realName: 'Circle Tester',
    };

    const testCircle = {
        name: `Test Circle ${Date.now()}`,
        description: 'Automated test circle for Cypress E2E testing',
        isPublic: true,
        pricePerMonth: 0,
    };

    before(() => {
        // Create test user
        cy.visit('/signup');
        cy.get('input[type="email"]').type(testUser.email);
        cy.get('input[type="password"]').type(testUser.password);
        cy.get('input[placeholder*="alias" i]').type(testUser.alias);
        cy.get('input[placeholder*="real name" i]').type(testUser.realName);
        cy.get('button[type="submit"]').click();

        // Complete onboarding
        cy.url().should('include', '/onboarding/interests');
        cy.contains('button', 'Continue').click();
        cy.url().should('include', '/onboarding/radius');
        cy.contains('button', 'Get Started').click();
    });

    describe('Dashboard Hub', () => {
        it('should navigate to dashboard from root', () => {
            cy.visit('/');
            cy.url().should('include', '/dashboard');
        });

        it('should display "My Circles" and "Upcoming Huddles" tabs', () => {
            cy.visit('/dashboard');
            cy.contains('My Circles').should('be.visible');
            cy.contains('Upcoming Huddles').should('be.visible');
        });

        it('should show "Create New Circle" button', () => {
            cy.visit('/dashboard');
            cy.contains('button', 'Create New Circle').should('be.visible');
        });

        it('should show empty state when no circles exist', () => {
            cy.visit('/dashboard');
            cy.contains('No circles yet').should('be.visible');
        });
    });

    describe('Create Circle Flow', () => {
        it('should navigate to create circle page', () => {
            cy.visit('/dashboard');
            cy.contains('button', 'Create New Circle').click();
            cy.url().should('include', '/circles/create');
        });

        it('should validate required fields', () => {
            cy.visit('/circles/create');
            cy.get('button[type="submit"]').click();
            // Form should not submit without required fields
            cy.url().should('include', '/circles/create');
        });

        it('should successfully create a circle', () => {
            cy.visit('/circles/create');

            // Fill form
            cy.get('input[placeholder*="Whitefield" i]').type(testCircle.name);
            cy.get('textarea[placeholder*="about" i]').type(testCircle.description);
            cy.get('input[value="true"]').check(); // Public
            cy.get('input[type="number"]').clear().type('0');

            // Submit
            cy.get('button[type="submit"]').click();

            // Should redirect to circle details
            cy.url().should('match', /\/circles\/[a-f0-9-]+$/);
            cy.contains(testCircle.name).should('be.visible');
        });

        it('should show created circle in dashboard', () => {
            cy.visit('/dashboard');
            cy.contains(testCircle.name).should('be.visible');
            cy.contains(testCircle.description).should('be.visible');
        });
    });

    describe('Circle Details Page', () => {
        let circleId: string;

        before(() => {
            // Get circle ID from dashboard
            cy.visit('/dashboard');
            cy.contains(testCircle.name)
                .parents('div')
                .first()
                .click();
            cy.url().then((url) => {
                circleId = url.split('/').pop()!;
            });
        });

        it('should display circle details', () => {
            cy.visit(`/circles/${circleId}`);
            cy.contains(testCircle.name).should('be.visible');
            cy.contains(testCircle.description).should('be.visible');
        });

        it('should display stats cards', () => {
            cy.visit(`/circles/${circleId}`);
            cy.contains('Members').should('be.visible');
            cy.contains('Reliability').should('be.visible');
            cy.contains('Huddles').should('be.visible');
        });

        it('should have "Create Huddle" button', () => {
            cy.visit(`/circles/${circleId}`);
            cy.contains('button', 'Create Huddle in This Circle').should('be.visible');
        });

        it('should navigate back to dashboard', () => {
            cy.visit(`/circles/${circleId}`);
            cy.contains('button', 'Back').click();
            cy.url().should('include', '/dashboard');
        });
    });

    describe('Reputation Profile', () => {
        it('should navigate to reputation profile', () => {
            cy.visit('/profile');
            cy.contains('a', 'Reputation').click();
            cy.url().should('include', '/profile/reputation');
        });

        it('should display karma score', () => {
            cy.visit('/profile/reputation');
            cy.contains('Karma Points').should('be.visible');
            cy.get('div').contains(/^\d+$/).should('be.visible'); // Numeric score
        });

        it('should display attendance and flake rates', () => {
            cy.visit('/profile/reputation');
            cy.contains('Attendance Rate').should('be.visible');
            cy.contains('Flake Rate').should('be.visible');
        });

        it('should show "How Reputation Works" section', () => {
            cy.visit('/profile/reputation');
            cy.contains('How Reputation Works').should('be.visible');
            cy.contains('+10').should('be.visible'); // Attendance bonus
            cy.contains('-50').should('be.visible'); // Flake penalty
        });
    });

    describe('Circle Discovery', () => {
        it('should navigate to discovery page', () => {
            cy.visit('/dashboard');
            cy.contains('button', 'Discover Circles Nearby').click();
            cy.url().should('include', '/circles/discover');
        });
    });

    describe('Tab Switching', () => {
        it('should switch between Circles and Huddles tabs', () => {
            cy.visit('/dashboard');

            // Circles tab should be active by default
            cy.contains('My Circles').should('have.class', 'text-primary-600');

            // Switch to Huddles
            cy.contains('Upcoming Huddles').click();
            cy.contains('Upcoming Huddles').should('have.class', 'text-primary-600');

            // Switch back to Circles
            cy.contains('My Circles').click();
            cy.contains('My Circles').should('have.class', 'text-primary-600');
        });
    });

    describe('Responsive Design', () => {
        it('should work on mobile viewport', () => {
            cy.viewport('iphone-x');
            cy.visit('/dashboard');
            cy.contains('My Hub').should('be.visible');
            cy.contains('button', 'Create New Circle').should('be.visible');
        });

        it('should work on tablet viewport', () => {
            cy.viewport('ipad-2');
            cy.visit('/dashboard');
            cy.contains('My Hub').should('be.visible');
        });
    });

    describe('Error Handling', () => {
        it('should handle invalid circle ID gracefully', () => {
            cy.visit('/circles/invalid-id-12345');
            cy.contains('Circle not found').should('be.visible');
            cy.contains('Back to Dashboard').click();
            cy.url().should('include', '/dashboard');
        });
    });

    after(() => {
        // Cleanup: Logout
        cy.visit('/settings');
        cy.contains('button', 'Logout').click();
        cy.url().should('include', '/');
    });
});
