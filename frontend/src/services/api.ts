import axios, { AxiosError, InternalAxiosRequestConfig } from 'axios';
import { ApiError } from '@/types';

// Use environment variable for production, proxy path for development
const API_BASE_URL = import.meta.env.VITE_API_URL || '/api';

export const api = axios.create({
    baseURL: API_BASE_URL,
    headers: {
        'Content-Type': 'application/json',
    },
});

// Request interceptor to add JWT token
api.interceptors.request.use(
    (config: InternalAxiosRequestConfig) => {
        const authData = localStorage.getItem('gullygram-auth');
        if (authData) {
            const { state } = JSON.parse(authData);
            if (state?.token) {
                config.headers.Authorization = `Bearer ${state.token}`;
            }
        }
        return config;
    },
    (error) => {
        return Promise.reject(error);
    }
);

// Response interceptor for error handling
api.interceptors.response.use(
    (response) => response,
    (error: AxiosError<ApiError>) => {
        const originalRequest = error.config;
        const isAuthRoute = originalRequest?.url?.includes('/auth/');
        const status = error.response?.status;

        if ((status === 401 || status === 403) && !isAuthRoute) {
            let hadToken = false;
            try {
                hadToken = !!JSON.parse(localStorage.getItem('gullygram-auth') || '{}')?.state?.token;
            } catch { /* malformed — treat as no token */ }

            // A 403 while holding a valid token is a business-rule denial (e.g. "not a
            // circle member"), NOT a session failure — let the calling page handle it.
            const isBusinessForbidden = status === 403 && hadToken;

            if (!isBusinessForbidden) {
                localStorage.removeItem('gullygram-auth');
                const path = window.location.pathname;
                const authPages = ['/login', '/signup', '/signup/phone', '/login/phone', '/'];
                if (!authPages.includes(path)) {
                    // Unauthenticated visitor on a huddle/circle deep link is almost always
                    // a WhatsApp share-link recipient — send them to phone signup.
                    const isShareSurface = path.startsWith('/huddles/') || path.startsWith('/circles/');
                    if (isShareSurface && !hadToken) {
                        localStorage.setItem('postAuthRedirect', path + window.location.search);
                        window.location.href = '/signup/phone';
                    } else {
                        window.location.href = '/login';
                    }
                }
            }
        }

        const apiError: ApiError = {
            message: error.response?.data?.message || error.message || 'An error occurred',
            status: error.response?.status || 500,
            errors: error.response?.data?.errors,
        };
        return Promise.reject(apiError);
    }
);
