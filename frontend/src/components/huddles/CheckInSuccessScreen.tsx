import React from 'react';
import { CheckInResponse } from '../../services/checkinService';

interface Props {
  result: CheckInResponse;
  huddleTitle: string;
  circleName: string;
  onClose: () => void;
}

const ordinal = (n: number) => {
  const s = ['th', 'st', 'nd', 'rd'];
  const v = n % 100;
  return n + (s[(v - 20) % 10] || s[v] || s[0]);
};

export const CheckInSuccessScreen: React.FC<Props> = ({
  result, huddleTitle, circleName, onClose,
}) => {
  return (
    <div style={{
      position: 'fixed', inset: 0, zIndex: 1000,
      background: '#12111a',
      display: 'flex', flexDirection: 'column', alignItems: 'center', justifyContent: 'center',
      fontFamily: "'DM Sans', sans-serif",
      padding: '0 24px',
    }}>
      {/* Success ring */}
      <div style={{
        width: 110, height: 110, borderRadius: '50%',
        background: 'linear-gradient(135deg, rgba(39,174,96,0.15), rgba(39,174,96,0.05))',
        border: '2px solid rgba(39,174,96,0.4)',
        display: 'flex', alignItems: 'center', justifyContent: 'center',
        marginBottom: 24,
        animation: 'ringPop 0.5s cubic-bezier(.22,1,.36,1) both',
      }}>
        <span style={{ fontSize: 48 }}>✅</span>
      </div>

      <div style={{
        fontFamily: "'Bebas Neue', sans-serif",
        fontSize: 40, color: '#fff', lineHeight: 1, marginBottom: 8, textAlign: 'center',
      }}>You're in!</div>

      <div style={{
        color: 'rgba(255,255,255,0.4)', fontSize: 14, fontWeight: 500,
        marginBottom: 32, textAlign: 'center',
      }}>
        {circleName} · {huddleTitle}
      </div>

      {/* Two stat pills */}
      <div style={{
        display: 'flex', gap: 10, marginBottom: 40,
      }}>
        <div style={{
          background: 'rgba(255,255,255,0.04)',
          border: '1px solid rgba(255,255,255,0.08)',
          borderRadius: 14, padding: '12px 18px', textAlign: 'center',
        }}>
          <div style={{
            fontFamily: "'Bebas Neue', sans-serif",
            fontSize: 26, color: '#fc4c02', lineHeight: 1,
          }}>🏆 {ordinal(result.arrivalPosition)}</div>
          <div style={{
            color: 'rgba(255,255,255,0.3)', fontSize: 10,
            fontWeight: 700, textTransform: 'uppercase', letterSpacing: 1, marginTop: 4,
          }}>To arrive</div>
        </div>
        <div style={{
          background: 'rgba(255,255,255,0.04)',
          border: '1px solid rgba(255,255,255,0.08)',
          borderRadius: 14, padding: '12px 18px', textAlign: 'center',
        }}>
          <div style={{
            fontFamily: "'Bebas Neue', sans-serif",
            fontSize: 26, color: '#27ae60', lineHeight: 1,
          }}>👥 {result.totalCheckedIn}</div>
          <div style={{
            color: 'rgba(255,255,255,0.3)', fontSize: 10,
            fontWeight: 700, textTransform: 'uppercase', letterSpacing: 1, marginTop: 4,
          }}>Checked in</div>
        </div>
      </div>

      <button onClick={onClose} style={{
        width: '100%', maxWidth: 320,
        background: 'linear-gradient(135deg, #e85d00, #fc4c02)',
        border: 'none', borderRadius: 16,
        color: '#fff', fontFamily: "'DM Sans', sans-serif",
        fontSize: 15, fontWeight: 700, padding: 17, cursor: 'pointer',
        boxShadow: '0 8px 28px rgba(252,76,2,0.35)',
      }}>
        Done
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
