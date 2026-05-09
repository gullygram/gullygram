import React from 'react';
import { CheckInResponse } from '../../services/checkinService';

interface Props {
  result: CheckInResponse;
  huddleTitle: string;
  circleName: string;
  onGeneratePost: () => void;
  onClose: () => void;
}

const ordinal = (n: number) => {
  const s = ['th', 'st', 'nd', 'rd'];
  const v = n % 100;
  return n + (s[(v - 20) % 10] || s[v] || s[0]);
};

export const CheckInSuccessScreen: React.FC<Props> = ({
  result, huddleTitle, circleName, onGeneratePost, onClose,
}) => {
  const checkedInTime = new Date(result.checkedInAt).toLocaleTimeString('en-IN', {
    hour: '2-digit', minute: '2-digit', hour12: true,
  });

  return (
    <div style={{
      position: 'fixed', inset: 0, zIndex: 1000,
      background: '#12111a',
      display: 'flex', flexDirection: 'column', alignItems: 'center',
      fontFamily: "'DM Sans', sans-serif",
      overflowY: 'auto',
      padding: '0 20px 40px',
    }}>
      {/* Success ring */}
      <div style={{
        width: 110, height: 110, borderRadius: '50%',
        background: 'linear-gradient(135deg, rgba(39,174,96,0.15), rgba(39,174,96,0.05))',
        border: '2px solid rgba(39,174,96,0.4)',
        display: 'flex', alignItems: 'center', justifyContent: 'center',
        marginTop: 64, marginBottom: 20,
        animation: 'ringPop 0.5s cubic-bezier(.22,1,.36,1) both',
      }}>
        <span style={{ fontSize: 48 }}>✅</span>
      </div>

      <div style={{
        fontFamily: "'Bebas Neue', sans-serif",
        fontSize: 38, color: '#fff', lineHeight: 1, marginBottom: 6, textAlign: 'center',
      }}>CHECKED IN</div>

      <div style={{
        color: 'rgba(255,255,255,0.4)', fontSize: 13, fontWeight: 500,
        marginBottom: 28, textAlign: 'center',
      }}>
        {circleName} · {huddleTitle}
      </div>

      {/* Stats grid */}
      <div style={{
        display: 'grid', gridTemplateColumns: '1fr 1fr',
        gap: 10, width: '100%', marginBottom: 20,
      }}>
        {[
          { val: ordinal(result.arrivalPosition), lbl: 'To Arrive' },
          { val: String(result.totalCheckedIn), lbl: 'Warriors Today' },
          { val: checkedInTime, lbl: 'Checked In At' },
          { val: `${result.streakDays} Day`, lbl: 'Streak' },
        ].map(({ val, lbl }) => (
          <div key={lbl} style={{
            background: 'rgba(255,255,255,0.04)',
            border: '1px solid rgba(255,255,255,0.07)',
            borderRadius: 14, padding: 14, textAlign: 'center',
          }}>
            <div style={{
              fontFamily: "'Bebas Neue', sans-serif",
              fontSize: 28, color: '#fff', lineHeight: 1,
            }}>{val}</div>
            <div style={{
              color: 'rgba(255,255,255,0.3)', fontSize: 9,
              fontWeight: 700, textTransform: 'uppercase', letterSpacing: 1, marginTop: 4,
            }}>{lbl}</div>
          </div>
        ))}
      </div>

      {/* Streak pill */}
      <div style={{
        display: 'flex', alignItems: 'center', gap: 8,
        background: 'rgba(252,76,2,0.08)',
        border: '1px solid rgba(252,76,2,0.18)',
        borderRadius: 20, padding: '10px 18px',
        marginBottom: 24, width: '100%', justifyContent: 'center',
      }}>
        <span style={{ fontSize: 20 }}>🔥</span>
        <span style={{ color: 'rgba(255,255,255,0.75)', fontSize: 13, fontWeight: 600 }}>
          Circle streak: <span style={{ color: '#fc4c02', fontWeight: 800 }}>{result.streakDays} Day</span> — show up tomorrow!
        </span>
      </div>

      {/* Generate evidence post */}
      <button onClick={onGeneratePost} style={{
        width: '100%',
        background: 'linear-gradient(135deg, #e85d00, #fc4c02)',
        border: 'none', borderRadius: 16,
        color: '#fff', fontFamily: "'DM Sans', sans-serif",
        fontSize: 15, fontWeight: 700, padding: 17, cursor: 'pointer',
        boxShadow: '0 8px 28px rgba(252,76,2,0.35)',
        display: 'flex', alignItems: 'center', justifyContent: 'center', gap: 8,
        marginBottom: 10,
      }}>
        🏆 &nbsp; Generate Evidence Post
      </button>

      <button onClick={onClose} style={{
        width: '100%', background: 'transparent', border: 'none',
        color: 'rgba(255,255,255,0.25)', fontFamily: "'DM Sans', sans-serif",
        fontSize: 13, fontWeight: 600, padding: 10, cursor: 'pointer',
      }}>
        Maybe later
      </button>

      <style>{`
        @keyframes ringPop {
          from { transform: scale(0.5); opacity: 0; }
          to   { transform: scale(1);   opacity: 1; }
        }
      `}</style>
    </div>
  );
};
