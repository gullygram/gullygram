import React from 'react';
import { useQuery } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import { ArrowLeft, Plus, Building2, ChevronRight } from 'lucide-react';
import { academyService } from '@/services/academyService';

export const AcademyHub: React.FC = () => {
    const navigate = useNavigate();

    const { data: academies, isLoading } = useQuery({
        queryKey: ['myAcademies'],
        queryFn: () => academyService.getMine(),
    });

    return (
        <div className="min-h-screen pb-24" style={{ backgroundColor: 'var(--bg-base)' }}>
            <div className="max-w-2xl mx-auto px-4 pt-6">
                <div className="flex items-center gap-3 mb-6">
                    <button onClick={() => navigate('/dashboard')} aria-label="Back">
                        <ArrowLeft size={22} style={{ color: 'var(--text-secondary)' }} />
                    </button>
                    <h1 className="text-xl font-black" style={{ color: 'var(--text-primary)' }}>
                        My Academies
                    </h1>
                    <button
                        onClick={() => navigate('/academy/register')}
                        className="ml-auto flex items-center gap-1.5 px-3 py-2 rounded-xl text-sm font-bold"
                        style={{ background: 'var(--accent)', color: '#fff' }}
                    >
                        <Plus size={16} /> Register
                    </button>
                </div>

                {isLoading && (
                    <p style={{ color: 'var(--text-muted)' }}>Loading…</p>
                )}

                {!isLoading && (!academies || academies.length === 0) && (
                    <div
                        className="rounded-2xl p-8 text-center"
                        style={{ background: 'var(--bg-card)', border: '1px solid var(--border-subtle)' }}
                    >
                        <Building2 size={36} style={{ color: 'var(--accent)', margin: '0 auto 12px' }} />
                        <p className="font-bold mb-1" style={{ color: 'var(--text-primary)' }}>
                            Run your coaching as an academy
                        </p>
                        <p className="text-sm mb-5" style={{ color: 'var(--text-muted)' }}>
                            Manage many batches and coaches, track every student's fees and skill level in one place.
                        </p>
                        <button
                            onClick={() => navigate('/academy/register')}
                            className="px-5 py-3 rounded-xl font-bold text-sm"
                            style={{ background: 'var(--accent)', color: '#fff' }}
                        >
                            Register your academy
                        </button>
                    </div>
                )}

                <div className="space-y-3">
                    {academies?.map((a) => (
                        <button
                            key={a.id}
                            onClick={() => navigate(`/academy/${a.id}`)}
                            className="w-full flex items-center gap-3 rounded-2xl p-4 text-left"
                            style={{ background: 'var(--bg-card)', border: '1px solid var(--border-subtle)' }}
                        >
                            <div
                                className="w-11 h-11 rounded-xl grid place-items-center text-lg font-black shrink-0"
                                style={{ background: 'linear-gradient(135deg,#8b5cf6,#6d28d9)', color: '#fff' }}
                            >
                                {a.name.charAt(0)}
                            </div>
                            <div className="flex-1 min-w-0">
                                <div className="font-bold truncate" style={{ color: 'var(--text-primary)' }}>
                                    {a.name}
                                </div>
                                <div className="text-xs" style={{ color: 'var(--text-muted)' }}>
                                    {a.category || 'Academy'} · {a.myRole}
                                </div>
                            </div>
                            <ChevronRight size={18} style={{ color: 'var(--text-muted)' }} />
                        </button>
                    ))}
                </div>
            </div>
        </div>
    );
};
