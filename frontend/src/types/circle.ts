export interface Circle {
    id: string;
    name: string;
    description: string;
    isPublic: boolean;
    bannerUrl?: string;
    pricePerMonth: number;
    lat: number;
    lon: number;
    geohash?: string;
    createdBy: string;
    createdAt: string;
    updatedAt: string;
    memberCount?: number;
    isMember?: boolean;
    userRole?: string; // 'OWNER' | 'ADMIN' | 'MEMBER'
    communityInviteUrl?: string; // only present after first RSVP + entitled status

    // Paid-circle fields
    paid?: boolean;
    coachWhatsappNumber?: string;
    trialSessionsAllowed?: number;
    subscriptionStatus?: SubscriptionStatus; // requesting user's status, null if not a member
    trialSessionsUsed?: number;
    subscriptionExpiresAt?: string;
}

export interface CircleMember {
    id: string;
    circleId: string;
    userId: string;
    role: CircleRole;
    subscriptionStatus: SubscriptionStatus;
    joinedAt: string;
    updatedAt: string;
}

export enum CircleRole {
    OWNER = 'OWNER',
    ADMIN = 'ADMIN',
    MEMBER = 'MEMBER',
}

export enum SubscriptionStatus {
    FREE = 'FREE',
    TRIAL = 'TRIAL',
    TRIAL_EXPIRED = 'TRIAL_EXPIRED',
    ACTIVE = 'ACTIVE',
    EXPIRED = 'EXPIRED',
}

export interface CreateCircleRequest {
    name: string;
    description: string;
    isPublic: boolean;
    pricePerMonth?: number;
    lat: number;
    lon: number;
    coachWhatsappNumber?: string;
    trialSessionsAllowed?: number;
    coachBankAccountHolder?: string;
    coachBankAccountNumber?: string;
    coachBankIfsc?: string;
    communityInviteUrl?: string;
    /** When set, the batch is created under this academy (bank inherited). */
    academyId?: string;
    /** Optional program grouping within the academy. */
    programId?: string;
    /** Who the batch is for: KIDS | ADULTS | ALL. Defaults to KIDS. */
    audience?: string;
}

export interface CircleWithMembers extends Circle {
    memberCount?: number;
    members?: CircleMember[];
    userRole?: CircleRole;
}
