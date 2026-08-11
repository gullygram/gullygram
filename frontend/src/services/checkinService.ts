import { api } from './api';

export interface QRResponse {
  token: string;
  expiresAt: string;
  checkedInCount: number;
  totalParticipants: number;
}

export interface CheckInResponse {
  arrivalPosition: number;
  totalCheckedIn: number;
  checkedInAt: string;
  streakDays: number;
}

export const checkinService = {
  generateQR: async (huddleId: string, force = false): Promise<QRResponse> => {
    const res = await api.post(`/huddles/${huddleId}/qr/generate`, null, {
      params: force ? { force: true } : undefined,
    });
    return res.data;
  },

  getCheckinStatus: async (huddleId: string): Promise<QRResponse> => {
    const res = await api.get(`/huddles/${huddleId}/qr/status`);
    return res.data;
  },

  checkIn: async (huddleId: string, token: string): Promise<CheckInResponse> => {
    const res = await api.post(`/huddles/${huddleId}/checkin`, null, { params: { token } });
    return res.data;
  },
};
