export interface Academy {
    id: string;
    name: string;
    description?: string;
    category?: string;
    bannerUrl?: string;
    lat?: number;
    lon?: number;
    ownerId: string;
    defaultWhatsappNumber?: string;
    hasBankAccount: boolean;
    upiId?: string;
    myRole?: 'OWNER' | 'MANAGER' | 'COACH' | null;
    createdAt: string;
}

export interface CreateAcademyRequest {
    name: string;
    description?: string;
    category?: string;
    bannerUrl?: string;
    lat?: number;
    lon?: number;
    bankAccountHolder?: string;
    bankAccountNumber?: string;
    bankIfsc?: string;
    defaultWhatsappNumber?: string;
}

export interface AcademyKpis {
    activeMembers: number;
    monthlyRevenue: number | null; // null when the caller isn't the owner (revenue is owner-only)
    batchCount: number;
    programCount: number;
    coachCount: number;
}

export interface Coach {
    userId: string;
    alias?: string;
    realName?: string;
    role: string;
}

export interface AcademyStudent {
    userId: string;
    alias?: string;
    realName?: string;
    batchId: string;
    batchName: string;
    feeStatus?: string; // FREE | TRIAL | TRIAL_EXPIRED | ACTIVE | EXPIRED
    streak: number;
    stage?: string;
}

export interface SkillBar {
    skillName: string;
    level: number;
    progressPct: number;
}

export interface SkillProfile {
    userId: string;
    alias?: string;
    realName?: string;
    currentStage?: string;
    skills: SkillBar[];
}

export interface UpdateSkillRequest {
    currentStage?: string;
    skills: SkillBar[];
}
