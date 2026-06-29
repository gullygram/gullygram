import React, { Suspense, useEffect } from 'react';
import { api } from '@/services/api';
import { BrowserRouter, Routes, Route, Navigate, useNavigate, useParams } from 'react-router-dom';
import { QueryClient, QueryClientProvider, useQuery } from '@tanstack/react-query';
import { ProtectedRoute } from '@/components/ProtectedRoute';
import { useAuthStore } from '@/store/authStore';
import { useThemeStore } from '@/store/themeStore';
import { Capacitor } from '@capacitor/core';
import { StatusBar, Style } from '@capacitor/status-bar';
import { App as CapacitorApp } from '@capacitor/app';
import { SplashScreen } from '@capacitor/splash-screen';

// Lazy load pages
const Landing = React.lazy(() => import('@/pages/Landing').then(module => ({ default: module.Landing })));
const Signup = React.lazy(() => import('@/pages/Signup').then(module => ({ default: module.Signup })));
const Login = React.lazy(() => import('@/pages/Login').then(module => ({ default: module.Login })));
const CheckEmail = React.lazy(() => import('@/pages/CheckEmail').then(module => ({ default: module.CheckEmail })));
const VerifyEmail = React.lazy(() => import('@/pages/VerifyEmail').then(module => ({ default: module.VerifyEmail })));
const InterestSelection = React.lazy(() => import('@/pages/InterestSelection').then(module => ({ default: module.InterestSelection })));
const RadiusSelection = React.lazy(() => import('@/pages/RadiusSelection').then(module => ({ default: module.RadiusSelection })));
const Profile = React.lazy(() => import('@/pages/Profile').then(module => ({ default: module.Profile })));
const Settings = React.lazy(() => import('@/pages/Settings').then(module => ({ default: module.Settings })));
const Feed = React.lazy(() => import('@/pages/Feed').then(module => ({ default: module.Feed })));
const PostDetail = React.lazy(() => import('@/pages/PostDetail').then(module => ({ default: module.PostDetail })));
const Discover = React.lazy(() => import('@/pages/Discover').then(module => ({ default: module.Discover })));
const Search = React.lazy(() => import('@/pages/Search')); // Default export
const UserProfile = React.lazy(() => import('@/pages/UserProfile').then(module => ({ default: module.UserProfile })));
// Messages/Chat/NewChat: archived 2026-05-18 — DM surface removed in favor of WhatsApp share flows.
// Backend (Conversation/Message + WebSocket) stays live; revive these imports + routes to bring back.
const Notifications = React.lazy(() => import('@/pages/Notifications')); // Default export
const LaunchDashboard = React.lazy(() => import('@/pages/LaunchDashboard').then(module => ({ default: module.LaunchDashboard })));
const DashboardHub = React.lazy(() => import('@/pages/DashboardHub').then(module => ({ default: module.DashboardHub })));
const CircleDetails = React.lazy(() => import('@/pages/CircleDetails').then(module => ({ default: module.CircleDetails })));
const CreateCircle = React.lazy(() => import('@/pages/CreateCircle').then(module => ({ default: module.CreateCircle })));
const AcademyHub = React.lazy(() => import('@/pages/AcademyHub').then(module => ({ default: module.AcademyHub })));
const AcademyRegister = React.lazy(() => import('@/pages/AcademyRegister').then(module => ({ default: module.AcademyRegister })));
const AcademyDashboard = React.lazy(() => import('@/pages/AcademyDashboard').then(module => ({ default: module.AcademyDashboard })));
const StudentSkills = React.lazy(() => import('@/pages/StudentSkills').then(module => ({ default: module.StudentSkills })));
const MyKids = React.lazy(() => import('@/pages/MyKids').then(module => ({ default: module.MyKids })));
const MyKidDetail = React.lazy(() => import('@/pages/MyKidDetail').then(module => ({ default: module.MyKidDetail })));
const CoachToday = React.lazy(() => import('@/pages/CoachToday').then(module => ({ default: module.CoachToday })));
const MySociety = React.lazy(() => import('@/pages/MySociety').then(module => ({ default: module.MySociety })));
const CreateSociety = React.lazy(() => import('@/pages/CreateSociety').then(module => ({ default: module.CreateSociety })));
const ReputationProfile = React.lazy(() => import('@/pages/ReputationProfile').then(module => ({ default: module.ReputationProfile })));
const DiscoverCircles = React.lazy(() => import('@/pages/DiscoverCircles').then(module => ({ default: module.DiscoverCircles })));
const HuddleDetail = React.lazy(() => import('@/pages/HuddleDetail').then(module => ({ default: module.HuddleDetail })));
const HuddleReport = React.lazy(() => import('@/pages/HuddleReport').then(module => ({ default: module.HuddleReport })));
const Privacy = React.lazy(() => import('@/pages/Privacy').then(module => ({ default: module.Privacy })));
const HelpSupport = React.lazy(() => import('@/pages/HelpSupport').then(module => ({ default: module.HelpSupport })));
const ForgotPassword = React.lazy(() => import('@/pages/ForgotPassword').then(module => ({ default: module.ForgotPassword })));
const ResetPassword = React.lazy(() => import('@/pages/ResetPassword').then(module => ({ default: module.ResetPassword })));
const PhoneLogin = React.lazy(() => import('@/pages/PhoneLogin').then(module => ({ default: module.PhoneLogin })));
const PhoneSignup = React.lazy(() => import('@/pages/PhoneSignup').then(module => ({ default: module.PhoneSignup })));

import { MainLayout } from '@/components/MainLayout';

const queryClient = new QueryClient({
    defaultOptions: {
        queries: {
            refetchOnWindowFocus: false,
            retry: 1,
        },
    },
});

// Single source of truth for where to land after auth. If ProtectedRoute (or the
// api interceptor) stashed a deep link in `postAuthRedirect`, honor it; otherwise
// fall back. Used by the /signup, /signup/phone and /login route guards so the
// guard and the page never disagree on the destination.
const PostAuthRedirect: React.FC<{ fallback: string }> = ({ fallback }) => {
    // Capture the destination once in a pure initializer (safe under StrictMode's
    // double-render), then clear the stash in an effect so it isn't reused.
    const [dest] = React.useState(() => localStorage.getItem('postAuthRedirect') || fallback);
    useEffect(() => { localStorage.removeItem('postAuthRedirect'); }, []);
    return <Navigate to={dest} replace />;
};

const HuddleShortLink = () => { const { id } = useParams(); return <Navigate to={`/huddles/${id}`} replace />; };
const CircleShortLink = () => { const { id } = useParams(); return <Navigate to={`/circles/${id}`} replace />; };

// Authenticated landing: a resident of a society lands on their "My Society" home;
// everyone else falls back to the feed.
const AuthedHome: React.FC = () => {
    const { data, isLoading, isError } = useQuery({
        queryKey: ['mySocieties'],
        queryFn: () => import('@/services/societyService').then(m => m.societyService.mine()),
        staleTime: 5 * 60 * 1000,
    });
    if (isLoading) return null;
    if (!isError && data && data.length > 0) return <Navigate to={`/my-society/${data[0].id}`} replace />;
    return <Navigate to="/feed" replace />;
};

const AppRoutes: React.FC = () => {
    const { isAuthenticated, _hasHydrated, isNewUser } = useAuthStore();
    const { theme } = useThemeStore();
    const navigate = useNavigate();

    // ─── Native App Polish (Capacitor) ───
    useEffect(() => {
        if (!Capacitor.isNativePlatform()) return;

        // 1. Configure Status Bar
        const setupStatusBar = async () => {
            try {
                const isDark = theme === 'dark';
                await StatusBar.setOverlaysWebView({ overlay: true });
                await StatusBar.setStyle({ style: isDark ? Style.Dark : Style.Light });
                await StatusBar.setBackgroundColor({ color: isDark ? '#0a0a12' : '#EFF4FF' });

                setTimeout(() => {
                    const probe = document.createElement('div');
                    probe.style.cssText = 'position:fixed;top:0;left:0;width:1px;height:env(safe-area-inset-top,0px);pointer-events:none;visibility:hidden;';
                    document.body.appendChild(probe);
                    const h = probe.getBoundingClientRect().height;
                    document.body.removeChild(probe);
                    if (h > 0) {
                        document.documentElement.style.setProperty('--safe-area-top', `${h}px`);
                    }
                }, 50);

                await SplashScreen.hide();
            } catch (e) {
                console.error('StatusBar/SplashScreen config error:', e);
            }
        };
        setupStatusBar();
    }, [theme]);

    // Heartbeat: update lastActiveAt every 60s while authenticated
    useEffect(() => {
        if (!isAuthenticated) return;
        const sendHeartbeat = () => api.post('/me/heartbeat').catch(() => {});
        sendHeartbeat();
        const interval = setInterval(sendHeartbeat, 60000);
        return () => clearInterval(interval);
    }, [isAuthenticated]);

    useEffect(() => {
        if (!Capacitor.isNativePlatform()) return;

        // 2. Hardware Back Button Handling
        const backButtonListener = CapacitorApp.addListener('backButton', () => {
            // Check if there is history in the React Router stack
            if (window.history.state && window.history.state.idx > 0) {
                navigate(-1);
            } else {
                CapacitorApp.exitApp();
            }
        });

        return () => {
            backButtonListener.then(listener => listener.remove());
        };
    }, [navigate]);

    // Wait for hydration before rendering routes to prevent flash
    if (!_hasHydrated) {
        return (
            <div className="min-h-screen bg-gradient-to-br from-primary-600 to-primary-800 flex items-center justify-center">
                <div className="animate-pulse text-white text-xl">Loading...</div>
            </div>
        );
    }

    return (
        <Suspense fallback={
            <div className="min-h-screen bg-gray-50 flex items-center justify-center">
                <div className="animate-pulse text-primary-600 text-xl font-semibold">Loading...</div>
            </div>
        }>
            <Routes>
                {/* Public Routes */}
                <Route
                    path="/"
                    element={isAuthenticated ? <AuthedHome /> : <Landing />}
                />
                <Route
                    path="/signup"
                    element={
                        isAuthenticated ? (
                            <PostAuthRedirect fallback={isNewUser ? '/onboarding/interests' : '/profile'} />
                        ) : (
                            <Signup />
                        )
                    }
                />
                <Route
                    path="/signup/phone"
                    element={
                        isAuthenticated ? (
                            <PostAuthRedirect fallback={isNewUser ? '/onboarding/interests' : '/profile'} />
                        ) : (
                            <PhoneSignup />
                        )
                    }
                />
                <Route
                    path="/login"
                    element={
                        isAuthenticated ? (
                            <PostAuthRedirect fallback={isNewUser ? '/onboarding/interests' : '/profile'} />
                        ) : (
                            <Login />
                        )
                    }
                />
                <Route path="/verify-email" element={<VerifyEmail />} />
                <Route path="/forgot-password" element={<ForgotPassword />} />
                <Route path="/reset-password" element={<ResetPassword />} />
                <Route path="/login/phone" element={<PhoneLogin />} />
                <Route
                    path="/check-email"
                    element={
                        isAuthenticated ? <CheckEmail /> : <Navigate to="/signup" replace />
                    }
                />

                {/* Protected Onboarding Routes - No BottomNav */}
                <Route
                    path="/onboarding/interests"
                    element={
                        <ProtectedRoute>
                            <InterestSelection />
                        </ProtectedRoute>
                    }
                />
                <Route
                    path="/onboarding/radius"
                    element={
                        <ProtectedRoute>
                            <RadiusSelection />
                        </ProtectedRoute>
                    }
                />
                <Route
                    path="/society/new"
                    element={
                        <ProtectedRoute>
                            <CreateSociety />
                        </ProtectedRoute>
                    }
                />

                {/* Main App Layout with BottomNav */}
                <Route element={<MainLayout />}>
                    <Route
                        path="/feed"
                        element={
                            <ProtectedRoute>
                                <Feed />
                            </ProtectedRoute>
                        }
                    />
                    <Route
                        path="/post/:id"
                        element={
                            <ProtectedRoute>
                                <PostDetail />
                            </ProtectedRoute>
                        }
                    />
                    <Route
                        path="/discover"
                        element={
                            <ProtectedRoute>
                                <Discover />
                            </ProtectedRoute>
                        }
                    />
                    <Route
                        path="/huddles"
                        element={
                            <ProtectedRoute>
                                <Feed />
                            </ProtectedRoute>
                        }
                    />
                    {/* Public huddle card — share-link recipients view + re-share
                        without signing up. Actions inside (Join, Leave, etc.) check
                        isAuthenticated themselves and route to /signup as needed. */}
                    <Route path="/huddles/:id" element={<HuddleDetail />} />
                    <Route
                        path="/huddles/:id/report"
                        element={
                            <ProtectedRoute>
                                <HuddleReport />
                            </ProtectedRoute>
                        }
                    />
                    <Route
                        path="/search"
                        element={
                            <ProtectedRoute>
                                <Search />
                            </ProtectedRoute>
                        }
                    />
                    <Route
                        path="/launch"
                        element={
                            <ProtectedRoute>
                                <LaunchDashboard />
                            </ProtectedRoute>
                        }
                    />
                    <Route
                        path="/dashboard"
                        element={
                            <ProtectedRoute>
                                <DashboardHub />
                            </ProtectedRoute>
                        }
                    />
                    <Route path="/academy" element={<ProtectedRoute><AcademyHub /></ProtectedRoute>} />
                    <Route path="/academy/register" element={<ProtectedRoute><AcademyRegister /></ProtectedRoute>} />
                    <Route path="/academy/:id" element={<ProtectedRoute><AcademyDashboard /></ProtectedRoute>} />
                    <Route path="/academy/:id/skills/:circleId/:studentId" element={<ProtectedRoute><StudentSkills /></ProtectedRoute>} />
                    <Route path="/my-kids" element={<ProtectedRoute><MyKids /></ProtectedRoute>} />
                    <Route path="/my-kids/:childId" element={<ProtectedRoute><MyKidDetail /></ProtectedRoute>} />
                    <Route path="/coach/today" element={<ProtectedRoute><CoachToday /></ProtectedRoute>} />
                    <Route path="/my-society/:id" element={<ProtectedRoute><MySociety /></ProtectedRoute>} />
                    <Route
                        path="/circles/create"
                        element={
                            <ProtectedRoute>
                                <CreateCircle />
                            </ProtectedRoute>
                        }
                    />
                    <Route
                        path="/circles/discover"
                        element={
                            <ProtectedRoute>
                                <DiscoverCircles />
                            </ProtectedRoute>
                        }
                    />
                    {/* Public circle card — same reasoning as /huddles/:id above. */}
                    <Route path="/circles/:id" element={<CircleDetails />} />
                    <Route
                        path="/profile/reputation"
                        element={
                            <ProtectedRoute>
                                <ReputationProfile />
                            </ProtectedRoute>
                        }
                    />
                    <Route
                        path="/user/:userId"
                        element={
                            <ProtectedRoute>
                                <UserProfile />
                            </ProtectedRoute>
                        }
                    />
                    <Route
                        path="/profile"
                        element={
                            <ProtectedRoute>
                                <Profile />
                            </ProtectedRoute>
                        }
                    />
                    <Route
                        path="/settings"
                        element={
                            <ProtectedRoute>
                                <Settings />
                            </ProtectedRoute>
                        }
                    />
                    <Route
                        path="/privacy"
                        element={
                            <ProtectedRoute>
                                <Privacy />
                            </ProtectedRoute>
                        }
                    />
                    <Route
                        path="/support"
                        element={
                            <ProtectedRoute>
                                <HelpSupport />
                            </ProtectedRoute>
                        }
                    />
                    {/* /messages, /messages/:conversationId, /messages/new/:userId — archived 2026-05-18.
                        Chat surface removed in favor of WhatsApp. Re-add these <Route>s plus the lazy imports
                        at the top of this file to restore. Backend conversation/message endpoints still live. */}
                    <Route
                        path="/notifications"
                        element={
                            <ProtectedRoute>
                                <Notifications />
                            </ProtectedRoute>
                        }
                    />
                </Route>

                {/* Short-link fallback — browser lands on /h/:id when _redirects 301 chain resolves client-side */}
                <Route path="/h/:id" element={<HuddleShortLink />} />
                <Route path="/c/:id" element={<CircleShortLink />} />

                {/* Catch all - redirect to home */}
                <Route path="*" element={<Navigate to="/" replace />} />
            </Routes>
        </Suspense>
    );
};

import { ToastContainer } from '@/components/Toast';
import { NotificationListener } from '@/components/NotificationListener';
import { PushNotificationListener } from '@/components/PushNotificationListener';
import { WebSocketListener } from '@/components/WebSocketListener';

// Applies stored theme on mount and whenever theme changes
const ThemeBootstrap: React.FC = () => {
    const { theme } = useThemeStore();
    useEffect(() => {
        document.documentElement.setAttribute('data-theme', theme);
    }, [theme]);
    return null;
};

function App() {
    return (
        <QueryClientProvider client={queryClient}>
            <BrowserRouter>
                <ThemeBootstrap />
                <WebSocketListener />
                <NotificationListener />
                <PushNotificationListener />
                <ToastContainer />
                <AppRoutes />
            </BrowserRouter>
        </QueryClientProvider>
    );
}

export default App;
