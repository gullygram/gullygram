import { api } from './api';

export interface Facility {
    id: string; name: string; type?: string;
    openTime: string; closeTime: string; slotMinutes: number;
}
export interface Slot { start: string; end: string; booked: boolean; }
export interface Availability { date: string; slots: Slot[]; }
export interface Booking { id: string; facilityId: string; startTime: string; endTime: string; huddleId?: string | null; status: string; }

export const facilityService = {
    async list(circleId: string): Promise<Facility[]> {
        return (await api.get(`/circles/${circleId}/facilities`)).data;
    },
    async create(circleId: string, data: { name: string; type?: string; openTime?: string; closeTime?: string; slotMinutes?: number }): Promise<Facility> {
        return (await api.post(`/circles/${circleId}/facilities`, data)).data;
    },
    async availability(facilityId: string, date: string): Promise<Availability> {
        return (await api.get(`/facilities/${facilityId}/availability`, { params: { date } })).data;
    },
    async book(facilityId: string, data: { startTime: string; endTime: string; asSession?: boolean; title?: string }): Promise<Booking> {
        return (await api.post(`/facilities/${facilityId}/bookings`, data)).data;
    },
    async cancel(bookingId: string): Promise<void> {
        await api.delete(`/facilities/bookings/${bookingId}`);
    },
};
