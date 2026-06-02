export interface ChallengeStanding {
    rank: number;
    userId: string;
    alias?: string;
    realName?: string;
    value: number;
    winner: boolean;
    flagged: boolean;
}

export interface FlaggedRun {
    logId: string;
    userId: string;
    alias?: string;
    realName?: string;
    distanceKm: number;
    reason?: string;
}

export interface LogRunRequest {
    distanceKm: number;
    durationSeconds?: number;
}

export interface Challenge {
    id: string;
    title: string;
    description?: string;
    metric: string;
    reward?: string;
    status: string; // ACTIVE | CLOSED
    startDate: string;
    endDate: string;
    daysLeft: number;
    goalValue?: number | null;
    collectiveGoal?: number | null;
    myValue: number;
    myRank?: number | null;
    myPct?: number | null;
    clubTotal: number;
    clubPct?: number | null;
    standings: ChallengeStanding[];
    flaggedRuns?: FlaggedRun[];
}

export interface CreateChallengeRequest {
    title: string;
    description?: string;
    metric?: string;
    goalValue?: number | null;
    collectiveGoal?: number | null;
    startDate: string; // YYYY-MM-DD
    endDate: string;
    reward?: string;
}
