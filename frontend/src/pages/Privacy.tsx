import React from 'react';
import { ArrowLeft, Shield, Lock, Eye, FileText, Globe } from 'lucide-react';
import { useNavigate } from 'react-router-dom';
import { useThemeStore } from '@/store/themeStore';

export const Privacy: React.FC = () => {
    const navigate = useNavigate();
    const { theme } = useThemeStore();
    const isDark = theme === 'dark';

    const sectionStyle = {
        borderBottom: `1px solid ${isDark ? 'rgba(255,255,255,0.05)' : 'rgba(0,0,0,0.05)'}`,
        paddingBottom: '2rem',
        marginBottom: '2rem'
    };

    return (
        <div className="min-h-screen font-sans pb-20" style={{ backgroundColor: 'var(--bg-base)', color: 'var(--text-primary)' }}>
            {/* Header */}
            <div className="sticky top-0 z-20 p-4 border-b theme-border backdrop-blur-md" style={{ backgroundColor: 'var(--nav-bg)' }}>
                <div className="max-w-2xl mx-auto flex items-center gap-4">
                    <button onClick={() => navigate(-1)} className="p-2 -ml-2 rounded-full theme-hover">
                        <ArrowLeft size={20} />
                    </button>
                    <h1 className="text-xl font-bold">Privacy Policy</h1>
                </div>
            </div>

            <div className="max-w-2xl mx-auto px-6 py-10">
                {/* Hero Icon */}
                <div className="flex flex-col items-center justify-center mb-12 text-center">
                    <div className="w-20 h-20 rounded-3xl flex items-center justify-center mb-4"
                        style={{ backgroundColor: 'rgba(139, 92, 246, 0.1)', color: 'var(--accent)' }}>
                        <Shield size={40} />
                    </div>
                    <h2 className="text-2xl font-black mb-2">Your Privacy at GullyGram</h2>
                    <p className="text-sm theme-text-sec">Last Updated: March 2026</p>
                </div>

                {/* Content */}
                <div className="space-y-12">
                    <section style={sectionStyle}>
                        <div className="flex items-center gap-3 mb-4">
                            <Eye size={22} style={{ color: 'var(--accent)' }} />
                            <h3 className="text-lg font-bold">1. Information We Collect</h3>
                        </div>
                        <p className="text-sm leading-relaxed theme-text-sec mb-4">
                            GullyGram is a location-based social companion. To provide our "Radar" features, we collect:
                        </p>
                        <ul className="list-disc list-inside text-sm space-y-2 theme-text-sec pl-2">
                            <li><strong>Precise Location:</strong> Used to show you circles and huddles nearby. We do not store your historical location path.</li>
                            <li><strong>Profile Data:</strong> Your username, bio, and interests that you choose to share.</li>
                            <li><strong>Device Information:</strong> Device model and OS for push notifications and crash reporting.</li>
                        </ul>
                    </section>

                    <section style={sectionStyle}>
                        <div className="flex items-center gap-3 mb-4">
                            <Lock size={22} style={{ color: '#10B981' }} />
                            <h3 className="text-lg font-bold">2. How We Use Data</h3>
                        </div>
                        <p className="text-sm leading-relaxed theme-text-sec">
                            We use your data strictly to enable live interactions. Your location is only used to compute "Distance Away" for other users—we never show your exact GPS coordinates on a public map to anyone else. We do not sell your data to third-party advertisers.
                        </p>
                    </section>

                    <section style={sectionStyle}>
                        <div className="flex items-center gap-3 mb-4">
                            <Globe size={22} style={{ color: '#3B82F6' }} />
                            <h3 className="text-lg font-bold">3. Data Sharing</h3>
                        </div>
                        <p className="text-sm leading-relaxed theme-text-sec">
                            Your content (posts/huddles) is visible to users within your radar range. If you join a private circle, your name is only visible to other members of that circle.
                        </p>
                    </section>

                    <section className="bg-yellow-500/5 rounded-2xl p-6 border border-yellow-500/10">
                        <div className="flex items-center gap-3 mb-3">
                            <FileText size={22} className="text-yellow-500" />
                            <h3 className="text-lg font-bold text-yellow-500">4. Policy for Google Play</h3>
                        </div>
                        <p className="text-xs leading-relaxed text-yellow-500/80">
                            By using GullyGram, you consent to our use of background location if enabled, used strictly for real-time local discovery. You can revoke this permission at any time via Android System Settings. If you have questions about your data, contact: privacy@gullygram.com
                        </p>
                    </section>

                    <section style={sectionStyle}>
                        <div className="flex items-center gap-3 mb-4">
                            <Lock size={22} style={{ color: '#3B82F6' }} />
                            <h3 className="text-lg font-bold">5. Account Deletion</h3>
                        </div>
                        <p className="text-sm leading-relaxed theme-text-sec">
                            You can permanently delete your account and personal data at any time from within the app: go to <strong>Settings → Delete Account</strong>. This removes your login, profile, and personal information immediately and cannot be undone. If you'd rather not use the app to do this, email privacy@gullygram.com and we'll delete it for you.
                        </p>
                    </section>

                    <section style={sectionStyle}>
                        <div className="flex items-center gap-3 mb-4">
                            <Shield size={22} className="text-red-500" />
                            <h3 className="text-lg font-bold text-red-500">Child Safety Standards (CSAE Policy)</h3>
                        </div>
                        <p className="text-sm leading-relaxed theme-text-sec">
                            GullyGram has a strict, zero-tolerance policy against Child Sexual Abuse and Exploitation (CSAE). GullyGram is committed to child safety, and any users found sharing Child Sexual Abuse Material (CSAM), promoting CSAE, or engaging in predatory behavior will be immediately and permanently banned from the GullyGram platform. All violations will be strictly reported to the relevant national authorities and law enforcement.
                        </p>
                    </section>
                </div>
            </div>
        </div>
    );
};
