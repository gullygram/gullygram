import React from 'react';
import { useNavigate } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { Home, Newspaper, Building2 } from 'lucide-react';
import { societyService } from '@/services/societyService';

/**
 * Segmented switch between a resident's society home and the community feed.
 * For users with no society, it becomes an "Add your society" call-to-action.
 */
export const HomeSwitch: React.FC<{ current: 'society' | 'feed' }> = ({ current }) => {
    const navigate = useNavigate();
    const { data: societies = [], isLoading } = useQuery({
        queryKey: ['mySocieties'],
        queryFn: () => societyService.mine(),
        staleTime: 5 * 60 * 1000,
    });
    if (isLoading) return null;
    if (societies.length === 0) {
        return (
            <button onClick={() => navigate('/society/new')}
                className="w-full flex items-center justify-center gap-2 py-2.5 rounded-xl text-sm font-bold"
                style={{ background: 'var(--bg-input)', border: '1px dashed var(--border-accent)', color: 'var(--accent)' }}>
                <Building2 size={15} /> Add your society
            </button>
        );
    }
    const societyId = societies[0].id;

    const Pill: React.FC<{ on: boolean; icon: React.ReactNode; label: string; onClick: () => void }> = ({ on, icon, label, onClick }) => (
        <button onClick={onClick}
            className="flex-1 flex items-center justify-center gap-1.5 py-2 rounded-lg text-xs font-bold transition-all"
            style={on
                ? { background: 'var(--accent)', color: '#04111f' }
                : { background: 'transparent', color: 'var(--text-muted)' }}>
            {icon} {label}
        </button>
    );

    return (
        <div className="flex gap-1 p-1 rounded-xl" style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)' }}>
            <Pill on={current === 'society'} icon={<Home size={14} />} label="My Society" onClick={() => navigate(`/my-society/${societyId}`)} />
            <Pill on={current === 'feed'} icon={<Newspaper size={14} />} label="Feed" onClick={() => navigate('/feed')} />
        </div>
    );
};
