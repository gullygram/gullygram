import React from 'react';
import { Navigate, useLocation } from 'react-router-dom';
import { useAuthStore } from '@/store/authStore';

interface ProtectedRouteProps {
    children: React.ReactNode;
}

export const ProtectedRoute: React.FC<ProtectedRouteProps> = ({ children }) => {
    const { isAuthenticated } = useAuthStore();
    const location = useLocation();

    if (!isAuthenticated) {
        // Stash the attempted path so the user lands back here after auth.
        localStorage.setItem('postAuthRedirect', location.pathname + location.search);

        // Huddle/circle deep links are almost always WhatsApp share-link recipients —
        // send them straight to phone signup (no email/password wall). Everyone else
        // goes to the email login screen.
        const isShareSurface =
            location.pathname.startsWith('/huddles/') || location.pathname.startsWith('/circles/');
        return <Navigate to={isShareSurface ? '/signup/phone' : '/login'} replace />;
    }

    return <>{children}</>;
};
