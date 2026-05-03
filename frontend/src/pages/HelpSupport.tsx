import React from 'react';
import { ArrowLeft, Mail, MessageCircle, HelpCircle } from 'lucide-react';
import { useNavigate } from 'react-router-dom';

export const HelpSupport: React.FC = () => {
    const navigate = useNavigate();

    return (
        <div className="min-h-screen font-sans pb-20" style={{ backgroundColor: 'var(--bg-base)', color: 'var(--text-primary)' }}>
            {/* Header */}
            <div className="sticky top-0 z-20 p-4 border-b theme-border backdrop-blur-md" style={{ backgroundColor: 'var(--nav-bg)' }}>
                <div className="max-w-2xl mx-auto flex items-center gap-4">
                    <button onClick={() => navigate(-1)} className="p-2 -ml-2 rounded-full theme-hover">
                        <ArrowLeft size={20} />
                    </button>
                    <h1 className="text-xl font-bold">Help & Support</h1>
                </div>
            </div>

            <div className="max-w-2xl mx-auto px-6 py-10">
                <div className="flex flex-col items-center justify-center mb-12 text-center">
                    <div className="w-20 h-20 rounded-3xl flex items-center justify-center mb-4"
                        style={{ backgroundColor: 'rgba(59, 130, 246, 0.1)', color: '#3B82F6' }}>
                        <HelpCircle size={40} />
                    </div>
                    <h2 className="text-2xl font-black mb-2">How can we help?</h2>
                    <p className="text-sm theme-text-sec">We're here to assist you.</p>
                </div>

                <div className="space-y-6">
                    <div className="theme-surface rounded-xl p-4 theme-shadow" style={{ border: '1px solid var(--border-subtle)' }}>
                        <div className="flex items-center gap-3 mb-2">
                            <Mail size={22} className="text-blue-500" />
                            <h3 className="font-bold">Email Support</h3>
                        </div>
                        <p className="text-sm theme-text-sec mb-2">Send us an email and we'll get back to you within 24 hours.</p>
                        <a href="mailto:support@gullygram.com" className="text-sm font-bold text-blue-500">support@gullygram.com</a>
                    </div>
                    
                    <div className="theme-surface rounded-xl p-4 theme-shadow" style={{ border: '1px solid var(--border-subtle)' }}>
                        <div className="flex items-center gap-3 mb-2">
                            <MessageCircle size={22} className="text-green-500" />
                            <h3 className="font-bold">FAQ</h3>
                        </div>
                        <p className="text-sm theme-text-sec mb-2">Check our frequently asked questions for quick answers.</p>
                        <button className="text-sm font-bold text-green-500">View FAQs</button>
                    </div>
                </div>
            </div>
        </div>
    );
};
