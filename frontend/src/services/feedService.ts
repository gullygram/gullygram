import { api } from './api';
import { ApiResponse } from '@/types';

// --- DTOs Matching Backend ---

// LEGACY: Used by PostCard, Events, Profile, etc.
export interface FeedPost {
    id: string;
    text: string;
    type: 'GENERAL' | 'LOCAL_NEWS' | 'MARKETING' | 'EVENT_PROMO' | 'MARKETPLACE';
    author: {
        userId: string;
        alias: string;
        avatarUrl?: string;
        realName?: string;
        realAvatarUrl?: string;
        isFriend?: boolean;
        trustLevel?: number;
    };
    latitude: number;
    longitude: number;
    visibilityRadiusKm: number;
    distance?: number;
    likeCount: number;
    commentCount: number;
    likedByCurrentUser: boolean;
    interests: Array<{ id: number; name: string }>;
    createdAt: string;
    mediaUrls?: string[];
    visibility: 'PUBLIC' | 'FRIENDS_ONLY';
}

export interface Huddle {
    id: string;
    title: string;
    description: string;
    lat: number;
    lon: number;
    locationName: string;
    distanceKm: number;
    startTime: string; // ISO
    endTime: string;
    status: 'OPEN' | 'FULL' | 'CANCELLED' | 'COMPLETED';
    maxParticipants: number;
    currentParticipants: number;
    genderFilter: 'EVERYONE' | 'WOMEN_ONLY' | 'MEN_ONLY';
    isJoined: boolean;
    creator: {
        userId: string;
        alias: string;
        avatarUrl?: string; // Optional
    };
    photoUrl?: string;
    circleId?: string;
    circleName?: string;
    hostId?: string | null;
    hostAlias?: string | null;
}

export interface Circle {
    id: string;
    name: string;
    description: string;
    isPublic: boolean;
    bannerUrl?: string;
    pricePerMonth: number;
    lat: number;
    lon: number;
    createdAt: string;
}

export interface ProofStats {
    huddlesCompletedLast7Days: number;
    peopleCoordinated: number;
    activeCirclesNearby: number;
    topActivity: string;
}

export type FeedItemType = 'HUDDLE' | 'CIRCLE_recurr' | 'PROOF_OF_LIFE';

export interface FeedItem {
    type: FeedItemType;
    score: number;
    payload: Huddle | Circle | ProofStats;
}

export interface FeedResponse {
    items: FeedItem[];
    // Pagination fields might be removed or simplified in new backend, checking Response...
    // The new backend FeedResponse has `List<FeedItemDto> items`. Pagination is done via slice?
    // Actually FeedResponse.java from step 253/260 showed it has `items`.
    // Let's assume standard interaction for now, but simple list for MVP LCOS.
}

export interface FeedParams {
    lat: number;
    lon: number;
    radiusKm: number;
    interestBoost?: boolean;
    page?: number;
    size?: number;
}

export const feedService = {
    async getFeed(params: FeedParams): Promise<FeedResponse> {
        const response = await api.get<ApiResponse<FeedResponse>>('/feed', { params });
        return response.data.data;
    },
};
