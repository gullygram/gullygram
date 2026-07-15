import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { ArrowLeft, LogOut, Trash2, User, Bell, Shield, HelpCircle, ChevronRight, LayoutDashboard, Sun, Moon } from 'lucide-react';
import { useAuthStore } from '@/store/authStore';
import { useThemeStore } from '@/store/themeStore';
import { Button } from '@/components/ui/Button';
import notificationService from '@/services/notificationService';
import { profileService } from '@/services/profileService';

export const Settings: React.FC = () => {
    const navigate = useNavigate();
    const { logout, alias, fcmToken } = useAuthStore();
    const { theme, toggleTheme } = useThemeStore();
    const [showLogoutConfirm, setShowLogoutConfirm] = useState(false);
    const [isLoggingOut, setIsLoggingOut] = useState(false);
    const [showDeleteConfirm, setShowDeleteConfirm] = useState(false);
    const [deleteTyped, setDeleteTyped] = useState('');
    const [isDeleting, setIsDeleting] = useState(false);
    const [deleteError, setDeleteError] = useState<string | null>(null);
    const isDark = theme === 'dark';

    const handleLogout = async () => {
        setIsLoggingOut(true);
        try {
            if (fcmToken) {
                console.info('Unregistering FCM token before logout...');
                await notificationService.unregisterFcmToken(fcmToken);
            }
        } catch (e) {
            console.error('Failed to unregister FCM token during logout', e);
        } finally {
            logout();
            navigate('/');
        }
    };

    const handleDeleteAccount = async () => {
        setIsDeleting(true);
        setDeleteError(null);
        try {
            if (fcmToken) {
                await notificationService.unregisterFcmToken(fcmToken).catch(() => {});
            }
            await profileService.deleteAccount();
            logout();
            navigate('/');
        } catch (e) {
            console.error('Failed to delete account', e);
            setDeleteError('Something went wrong. Please try again.');
            setIsDeleting(false);
        }
    };

    const settingsOptions = [
        { icon: LayoutDashboard, label: 'Dashboard', description: 'View your circles and huddles', onClick: () => navigate('/dashboard') },
        { icon: User, label: 'Account', description: 'Manage your account settings', onClick: () => navigate('/profile') },
        { icon: Bell, label: 'Notifications', description: 'Configure notifications', onClick: () => navigate('/notifications') },
        { icon: Shield, label: 'Privacy', description: 'Privacy and security settings', onClick: () => navigate('/privacy') },
        { icon: HelpCircle, label: 'Help & Support', description: 'Get help and contact support', onClick: () => navigate('/support') },
    ];

    return (
        <div className="min-h-screen theme-bg">
            {/* Header */}
            <div
                className="border-b sticky top-0 z-10 theme-surface theme-border"
                style={{ borderColor: 'var(--border-subtle)' }}
            >
                <div className="max-w-2xl mx-auto px-4 pb-4 flex items-center gap-4" style={{ paddingTop: 'calc(var(--safe-area-top, 0px) + 1rem)' }}>
                    <button
                        onClick={() => navigate('/profile')}
                        className="p-2 rounded-full transition-colors theme-hover"
                        style={{ color: 'var(--text-secondary)' }}
                    >
                        <ArrowLeft size={24} />
                    </button>
                    <h1 className="text-xl font-bold theme-text">Settings</h1>
                </div>
            </div>

            {/* Settings Content */}
            <div className="max-w-2xl mx-auto px-4 py-6">
                {/* User Info */}
                <div
                    className="rounded-xl p-4 mb-6 flex items-center gap-4 theme-surface theme-shadow"
                    style={{ border: '1px solid var(--border-subtle)' }}
                >
                    <div className="w-14 h-14 rounded-full bg-gradient-to-br from-purple-400 to-blue-400 flex items-center justify-center text-white text-xl font-bold">
                        {alias?.[0]?.toUpperCase() || 'U'}
                    </div>
                    <div>
                        <p className="font-bold theme-text">@{alias || 'username'}</p>
                        <p className="text-sm theme-text-sec">Manage your account</p>
                    </div>
                </div>

                {/* ─── APPEARANCE SECTION ─── */}
                <div
                    className="rounded-xl mb-6 theme-surface theme-shadow overflow-hidden"
                    style={{ border: '1px solid var(--border-subtle)' }}
                >
                    <div
                        className="px-4 py-3"
                        style={{ borderBottom: '1px solid var(--divider)' }}
                    >
                        <p className="text-xs font-semibold uppercase tracking-widest theme-text-mut">Appearance</p>
                    </div>
                    <div className="px-4 py-4 flex items-center justify-between">
                        <div className="flex items-center gap-3">
                            <div
                                className="w-10 h-10 rounded-full flex items-center justify-center"
                                style={{ backgroundColor: isDark ? 'rgba(139,92,246,0.15)' : '#EFF6FF' }}
                            >
                                {isDark ? (
                                    <Moon className="w-5 h-5" style={{ color: '#8B5CF6' }} />
                                ) : (
                                    <Sun className="w-5 h-5" style={{ color: '#3B82F6' }} />
                                )}
                            </div>
                            <div>
                                <p className="font-semibold theme-text">
                                    {isDark ? 'Dark Mode' : 'Light Mode'}
                                </p>
                                <p className="text-sm theme-text-sec">
                                    {isDark ? 'Tactical dark aesthetic' : 'Clean blue & white'}
                                </p>
                            </div>
                        </div>

                        {/* Toggle Switch */}
                        <button
                            onClick={toggleTheme}
                            className="relative w-14 h-7 rounded-full transition-all duration-300 flex-shrink-0"
                            style={{
                                backgroundColor: isDark ? '#8B5CF6' : '#3B82F6',
                            }}
                            aria-label="Toggle theme"
                        >
                            <span
                                className="absolute top-0.5 w-6 h-6 rounded-full bg-white shadow-md transition-all duration-300 flex items-center justify-center"
                                style={{
                                    left: isDark ? 'calc(100% - 26px)' : '2px',
                                    boxShadow: '0 1px 4px rgba(0,0,0,0.3)',
                                }}
                            >
                                {isDark ? (
                                    <Moon size={12} className="text-purple-600" />
                                ) : (
                                    <Sun size={12} className="text-blue-500" />
                                )}
                            </span>
                        </button>
                    </div>
                </div>

                {/* Settings Options */}
                <div
                    className="rounded-xl mb-6 theme-surface theme-shadow divide-y overflow-hidden"
                    style={{ border: '1px solid var(--border-subtle)', borderColor: 'var(--border-subtle)' }}
                >
                    {settingsOptions.map((option, index) => (
                        <button
                            key={index}
                            onClick={option.onClick}
                            className="w-full px-4 py-4 flex items-center justify-between transition-colors theme-hover"
                        >
                            <div className="flex items-center gap-3">
                                <div
                                    className="w-10 h-10 rounded-full flex items-center justify-center"
                                    style={{ backgroundColor: isDark ? 'rgba(139,92,246,0.15)' : '#EFF6FF' }}
                                >
                                    <option.icon
                                        className="w-5 h-5"
                                        style={{ color: 'var(--accent)' }}
                                    />
                                </div>
                                <div className="text-left">
                                    <p className="font-semibold theme-text">{option.label}</p>
                                    <p className="text-sm theme-text-sec">{option.description}</p>
                                </div>
                            </div>
                            <ChevronRight className="w-5 h-5 theme-text-mut" />
                        </button>
                    ))}
                </div>

                {/* Logout Button */}
                <div
                    className="rounded-xl theme-surface theme-shadow p-4 mb-6"
                    style={{ border: '1px solid var(--border-subtle)' }}
                >
                    <button
                        onClick={() => setShowLogoutConfirm(true)}
                        className="w-full flex items-center gap-3 px-4 py-3 text-red-500 hover:bg-red-500/10 rounded-lg transition-colors"
                    >
                        <LogOut className="w-5 h-5" />
                        <span className="font-semibold">Log Out</span>
                    </button>
                </div>

                {/* Delete Account */}
                <div
                    className="rounded-xl theme-surface theme-shadow p-4"
                    style={{ border: '1px solid var(--border-subtle)' }}
                >
                    <button
                        onClick={() => {
                            setDeleteTyped('');
                            setDeleteError(null);
                            setShowDeleteConfirm(true);
                        }}
                        className="w-full flex items-center gap-3 px-4 py-3 text-red-500 hover:bg-red-500/10 rounded-lg transition-colors"
                    >
                        <Trash2 className="w-5 h-5" />
                        <span className="font-semibold">Delete Account</span>
                    </button>
                </div>

                {/* App Version */}
                <p className="text-center theme-text-mut text-sm mt-8">
                    GullyGram v1.0.0 • LCOS Edition
                </p>
            </div>

            {/* Logout Confirmation Modal */}
            {showLogoutConfirm && (
                <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 animate-fade-in">
                    <div
                        className="rounded-xl w-full max-w-sm p-6 text-center theme-surface theme-shadow"
                        style={{ border: '1px solid var(--border-subtle)' }}
                    >
                        <div className="w-16 h-16 rounded-full bg-red-500/10 flex items-center justify-center mx-auto mb-4">
                            <LogOut className="w-8 h-8 text-red-500" />
                        </div>
                        <h2 className="text-xl font-bold theme-text mb-2">Log Out?</h2>
                        <p className="theme-text-sec mb-6">Are you sure you want to log out of your account?</p>
                        <div className="flex gap-3">
                            <Button
                                variant="secondary"
                                className="flex-1"
                                onClick={() => setShowLogoutConfirm(false)}
                            >
                                Cancel
                            </Button>
                            <Button
                                variant="primary"
                                className="flex-1 !bg-red-600 hover:!bg-red-700"
                                onClick={handleLogout}
                                disabled={isLoggingOut}
                            >
                                {isLoggingOut ? 'Logging out...' : 'Log Out'}
                            </Button>
                        </div>
                    </div>
                </div>
            )}

            {/* Delete Account Confirmation Modal */}
            {showDeleteConfirm && (
                <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 animate-fade-in">
                    <div
                        className="rounded-xl w-full max-w-sm p-6 text-center theme-surface theme-shadow"
                        style={{ border: '1px solid var(--border-subtle)' }}
                    >
                        <div className="w-16 h-16 rounded-full bg-red-500/10 flex items-center justify-center mx-auto mb-4">
                            <Trash2 className="w-8 h-8 text-red-500" />
                        </div>
                        <h2 className="text-xl font-bold theme-text mb-2">Delete Account?</h2>
                        <p className="theme-text-sec mb-4">
                            This permanently deletes your account. Your login, profile, and personal
                            information will be removed and cannot be recovered.
                        </p>
                        <p className="text-sm theme-text-sec mb-2">
                            Type <span className="font-bold theme-text">DELETE</span> to confirm.
                        </p>
                        <input
                            type="text"
                            value={deleteTyped}
                            onChange={(e) => setDeleteTyped(e.target.value)}
                            className="w-full mb-4 px-3 py-2 rounded-lg text-center theme-text"
                            style={{ border: '1px solid var(--border-subtle)', backgroundColor: 'var(--bg-base)' }}
                            placeholder="DELETE"
                            autoCapitalize="characters"
                            autoCorrect="off"
                        />
                        {deleteError && (
                            <p className="text-sm text-red-500 mb-4">{deleteError}</p>
                        )}
                        <div className="flex gap-3">
                            <Button
                                variant="secondary"
                                className="flex-1"
                                onClick={() => setShowDeleteConfirm(false)}
                                disabled={isDeleting}
                            >
                                Cancel
                            </Button>
                            <Button
                                variant="primary"
                                className="flex-1 !bg-red-600 hover:!bg-red-700"
                                onClick={handleDeleteAccount}
                                disabled={isDeleting || deleteTyped !== 'DELETE'}
                            >
                                {isDeleting ? 'Deleting...' : 'Delete Account'}
                            </Button>
                        </div>
                    </div>
                </div>
            )}
        </div>
    );
};
