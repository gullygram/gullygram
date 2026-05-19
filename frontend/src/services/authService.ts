import { api } from './api';
import {
    SignupRequest,
    LoginRequest,
    LoginOtpVerifyRequest,
    OtpRequest,
    OtpVerifyRequest,
    ForgotPasswordRequest,
    ResetPasswordRequest,
    AuthResponse,
    ApiResponse,
} from '@/types';

export const authService = {
    async signup(data: SignupRequest): Promise<AuthResponse> {
        const response = await api.post<ApiResponse<AuthResponse>>('/auth/signup', data);
        return response.data.data;
    },

    async login(data: LoginRequest): Promise<AuthResponse> {
        const response = await api.post<ApiResponse<AuthResponse>>('/auth/login', data);
        return response.data.data;
    },

    async verifyLoginOtp(data: LoginOtpVerifyRequest): Promise<AuthResponse> {
        const response = await api.post<ApiResponse<AuthResponse>>('/auth/login/verify-otp', data);
        return response.data.data;
    },

    async loginWithFirebaseToken(idToken: string): Promise<AuthResponse> {
        const response = await api.post<ApiResponse<AuthResponse>>('/auth/firebase/phone', { idToken });
        return response.data.data;
    },

    async signupWithFirebaseToken(idToken: string, alias: string, realName?: string): Promise<AuthResponse> {
        const response = await api.post<ApiResponse<AuthResponse>>('/auth/firebase/phone/signup', {
            idToken,
            alias,
            realName,
        });
        return response.data.data;
    },

    async loginWithGoogle(idToken: string): Promise<AuthResponse> {
        const response = await api.post<ApiResponse<AuthResponse>>('/auth/firebase/google', { idToken });
        return response.data.data;
    },

    async requestOtp(data: OtpRequest): Promise<{ message: string }> {
        const response = await api.post<ApiResponse<void>>('/auth/otp/request', data);
        return { message: response.data.message };
    },

    async verifyOtp(data: OtpVerifyRequest): Promise<AuthResponse> {
        const response = await api.post<ApiResponse<AuthResponse>>('/auth/otp/verify', data);
        return response.data.data;
    },

    async verifyEmail(token: string): Promise<{ message: string }> {
        const response = await api.get<ApiResponse<void>>(`/auth/verify-email?token=${encodeURIComponent(token)}`);
        return { message: response.data.message };
    },

    async resendVerification(email: string): Promise<{ message: string }> {
        const response = await api.post<ApiResponse<void>>('/auth/resend-verification', { email });
        return { message: response.data.message };
    },

    async requestPasswordReset(data: ForgotPasswordRequest): Promise<{ message: string }> {
        const response = await api.post<ApiResponse<void>>('/auth/forgot-password', data);
        return { message: response.data.message };
    },

    async resetPassword(data: ResetPasswordRequest): Promise<{ message: string }> {
        const response = await api.post<ApiResponse<void>>('/auth/reset-password', data);
        return { message: response.data.message };
    },
};
