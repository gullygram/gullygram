import { api } from './api';
import type {
    Academy,
    AcademyKpis,
    AcademyStudent,
    Coach,
    CreateAcademyRequest,
    SkillProfile,
    UpdateSkillRequest,
} from '@/types/academy';
import type { Circle, CreateCircleRequest } from '@/types/circle';

export const academyService = {
    async create(data: CreateAcademyRequest): Promise<Academy> {
        const res = await api.post('/academies', data);
        return res.data;
    },

    async getMine(): Promise<Academy[]> {
        const res = await api.get('/academies/my');
        return res.data;
    },

    async getById(id: string): Promise<Academy> {
        const res = await api.get(`/academies/${id}`);
        return res.data;
    },

    async updateBankDetails(id: string, data: { bankAccountHolder?: string; bankAccountNumber?: string; bankIfsc?: string; upiId?: string }): Promise<Academy> {
        const res = await api.put(`/academies/${id}/bank-details`, data);
        return res.data;
    },

    async getKpis(id: string): Promise<AcademyKpis> {
        const res = await api.get(`/academies/${id}/kpis`);
        return res.data;
    },

    async getBatches(id: string): Promise<Circle[]> {
        const res = await api.get(`/academies/${id}/batches`);
        return res.data;
    },

    async createBatch(id: string, data: CreateCircleRequest): Promise<Circle> {
        const res = await api.post(`/academies/${id}/batches`, data);
        return res.data;
    },

    async getCoaches(id: string): Promise<Coach[]> {
        const res = await api.get(`/academies/${id}/coaches`);
        return res.data;
    },

    async addCoach(id: string, email: string): Promise<Coach> {
        const res = await api.post(`/academies/${id}/coaches`, { email });
        return res.data;
    },

    async getStudents(id: string): Promise<AcademyStudent[]> {
        const res = await api.get(`/academies/${id}/students`);
        return res.data;
    },

    // ── Skill tracking (scoped to a batch/circle) ──
    async getSkillProfile(circleId: string, studentId: string): Promise<SkillProfile> {
        const res = await api.get(`/circles/${circleId}/students/${studentId}/skills`);
        return res.data;
    },

    async updateSkills(
        circleId: string,
        studentId: string,
        data: UpdateSkillRequest
    ): Promise<SkillProfile> {
        const res = await api.put(`/circles/${circleId}/students/${studentId}/skills`, data);
        return res.data;
    },
};
