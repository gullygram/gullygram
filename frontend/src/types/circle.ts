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
    communityInviteUrl?: string; // only present after first RSVP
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
}

export interface CircleWithMembers extends Circle {
    memberCount?: number;
    members?: CircleMember[];
    userRole?: CircleRole;
}
