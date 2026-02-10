import { api } from './api';
import type { Circle, CreateCircleRequest } from '@/types/circle';

export const circleService = {
    // Get all circles current user belongs to
    async getMyCircles(): Promise<Circle[]> {
        const response = await api.get('/circles/my');
        return response.data;
    },

    // Get circle details by ID
    async getCircleById(id: string): Promise<Circle> {
        const response = await api.get(`/circles/${id}`);
        return response.data;
    },

    // Create a new circle
    async createCircle(data: CreateCircleRequest): Promise<Circle> {
        const response = await api.post('/circles', data);
        return response.data;
    },

    // Join an existing circle
    async joinCircle(id: string): Promise<void> {
        await api.post(`/circles/${id}/join`);
    },

    // Discover circles nearby
    async getCirclesNearby(
        lat: number,
        lon: number,
        radiusKm: number = 10
    ): Promise<Circle[]> {
        const response = await api.get('/circles/nearby', {
            params: { lat, lon, radiusKm },
        });
        return response.data;
    },
};
