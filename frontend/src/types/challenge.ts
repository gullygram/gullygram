export interface ChallengeStanding {
    rank: number;
    userId: string;
    alias?: string;
    realName?: string;
    value: number;
    winner: boolean;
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
