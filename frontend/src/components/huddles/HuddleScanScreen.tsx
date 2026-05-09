import React, { useEffect, useState } from 'react';
import { Capacitor } from '@capacitor/core';
import { checkinService, CheckInResponse } from '../../services/checkinService';

// Native scanner — only imported on native platforms to avoid web crash
const isNative = Capacitor.isNativePlatform();

interface Props {
  huddleId: string;
  huddleTitle: string;
  circleName: string;
  locationName: string;
  onSuccess: (result: CheckInResponse) => void;
  onClose: () => void;
}

export const HuddleScanScreen: React.FC<Props> = ({
  huddleId, huddleTitle, circleName, locationName, onSuccess, onClose,
}) => {
  const [scanning, setScanning] = useState(false);
  const [error, setError] = useState('');
  const [webToken, setWebToken] = useState('');

  useEffect(() => {
    return () => {
      if (isNative) {
        import('@capacitor-mlkit/barcode-scanning').then(({ BarcodeScanner }) => {
          BarcodeScanner.stopScan().catch(() => {});
        });
      }
    };
  }, []);

  const startScan = async () => {
    setError('');
    try {
      if (!isNative) {
        // Web fallback: submit token typed manually
        if (!webToken.trim()) { setError('Enter the token shown on the owner\'s screen.'); return; }
        setScanning(true);
        const result = await checkinService.checkIn(huddleId, webToken.trim());
        setScanning(false);
        onSuccess(result);
        return;
      }

      const { BarcodeScanner } = await import('@capacitor-mlkit/barcode-scanning');
      const { camera } = await BarcodeScanner.checkPermissions();
      if (camera !== 'granted') {
        const { camera: granted } = await BarcodeScanner.requestPermissions();
        if (granted !== 'granted') {
          setError('Camera permission is required to scan the QR code.');
          return;
        }
      }

      setScanning(true);
      const { barcodes } = await BarcodeScanner.scan();
      setScanning(false);

      if (!barcodes.length || !barcodes[0].rawValue) {
        setError('No QR code detected. Try again.');
        return;
      }

      const result = await checkinService.checkIn(huddleId, barcodes[0].rawValue);
      onSuccess(result);
    } catch (e: any) {
      setScanning(false);
      const msg = e?.response?.data?.message ?? e?.message ?? 'Something went wrong';
      setError(msg);
    }
  };

  return (
    <div style={{
      position: 'fixed', inset: 0, zIndex: 1000,
      background: '#12111a',
      display: 'flex', flexDirection: 'column',
      fontFamily: "'DM Sans', sans-serif",
    }}>
      {/* Top bar */}
      <div style={{
        display: 'flex', alignItems: 'center', justifyContent: 'space-between',
        padding: '52px 20px 12px',
      }}>
        <button onClick={onClose} style={{
          width: 36, height: 36, borderRadius: '50%',
          background: 'rgba(255,255,255,0.08)', border: 'none',
          color: '#fff', fontSize: 18, cursor: 'pointer',
          display: 'flex', alignItems: 'center', justifyContent: 'center',
        }}>←</button>
        <span style={{ color: '#fff', fontWeight: 700, fontSize: 16 }}>Scan to Check In</span>
        <div style={{ width: 36 }} />
      </div>

      {/* Scanner viewport */}
      <div style={{
        margin: '12px 20px 20px',
        borderRadius: 20, overflow: 'hidden',
        height: 260, position: 'relative',
        background: '#000',
        display: 'flex', alignItems: 'center', justifyContent: 'center',
      }}>
        {/* Scan frame corners */}
        {['tl','tr','bl','br'].map(pos => (
          <div key={pos} style={{
            position: 'absolute',
            width: 28, height: 28,
            top: pos.startsWith('t') ? 40 : undefined,
            bottom: pos.startsWith('b') ? 40 : undefined,
            left: pos.endsWith('l') ? 'calc(50% - 70px)' : undefined,
            right: pos.endsWith('r') ? 'calc(50% - 70px)' : undefined,
            borderColor: '#fc4c02',
            borderStyle: 'solid',
            borderWidth: pos === 'tl' ? '3px 0 0 3px' : pos === 'tr' ? '3px 3px 0 0' : pos === 'bl' ? '0 0 3px 3px' : '0 3px 3px 0',
            borderRadius: pos === 'tl' ? '4px 0 0 0' : pos === 'tr' ? '0 4px 0 0' : pos === 'bl' ? '0 0 0 4px' : '0 0 4px 0',
          }} />
        ))}

        {/* Scan line animation */}
        {scanning && (
          <div style={{
            position: 'absolute',
            left: 'calc(50% - 70px)', right: 'calc(50% - 70px)',
            height: 2,
            background: 'linear-gradient(90deg, transparent, #fc4c02, transparent)',
            animation: 'scanMove 2s ease-in-out infinite',
          }} />
        )}

        <div style={{
          color: 'rgba(255,255,255,0.4)',
          fontSize: 13, fontWeight: 600, textAlign: 'center',
          padding: '0 40px',
        }}>
          {scanning ? '🔍 Scanning...' : 'Tap the button below to open camera'}
        </div>

        <div style={{
          position: 'absolute', bottom: 14, left: 0, right: 0,
          textAlign: 'center',
          color: 'rgba(255,255,255,0.35)', fontSize: 11, fontWeight: 600,
        }}>
          Point at the owner's QR code
        </div>
      </div>

      {/* Huddle info */}
      <div style={{
        margin: '0 20px 16px',
        background: 'rgba(255,255,255,0.04)',
        border: '1px solid rgba(255,255,255,0.08)',
        borderRadius: 16, padding: 16,
        display: 'flex', alignItems: 'center', gap: 14,
      }}>
        <div style={{
          width: 44, height: 44, borderRadius: 12,
          background: 'linear-gradient(135deg, #e85d00, #fc4c02)',
          display: 'flex', alignItems: 'center', justifyContent: 'center',
          fontSize: 20, flexShrink: 0,
        }}>🏃</div>
        <div>
          <div style={{ color: '#fff', fontWeight: 700, fontSize: 14 }}>{huddleTitle}</div>
          <div style={{ color: 'rgba(255,255,255,0.35)', fontSize: 11, marginTop: 2 }}>
            {circleName} · {locationName}
          </div>
        </div>
      </div>

      {/* Web fallback: manual token input */}
      {!isNative && (
        <div style={{ margin: '0 20px 12px' }}>
          <input
            value={webToken}
            onChange={e => setWebToken(e.target.value)}
            placeholder="Paste or type the QR token here"
            style={{
              width: '100%', padding: '14px 16px',
              borderRadius: 14, border: '1px solid rgba(255,255,255,0.12)',
              background: 'rgba(255,255,255,0.06)',
              color: '#fff', fontFamily: "'DM Sans', sans-serif",
              fontSize: 13, fontWeight: 500, outline: 'none',
            }}
          />
          <div style={{ color: 'rgba(255,255,255,0.25)', fontSize: 11, marginTop: 6, textAlign: 'center' }}>
            Web mode — on Android you'll use the camera
          </div>
        </div>
      )}

      {error && (
        <div style={{
          margin: '0 20px 12px',
          background: 'rgba(239,68,68,0.1)',
          border: '1px solid rgba(239,68,68,0.25)',
          borderRadius: 12, padding: '12px 16px',
          color: '#ef4444', fontSize: 13, fontWeight: 600, textAlign: 'center',
        }}>{error}</div>
      )}

      <button onClick={startScan} disabled={scanning} style={{
        margin: '0 20px',
        background: scanning
          ? 'rgba(252,76,2,0.4)'
          : 'linear-gradient(135deg, #e85d00, #fc4c02)',
        border: 'none', borderRadius: 16,
        color: '#fff', fontFamily: "'DM Sans', sans-serif",
        fontSize: 15, fontWeight: 700, padding: 17, cursor: scanning ? 'not-allowed' : 'pointer',
        boxShadow: '0 8px 28px rgba(252,76,2,0.35)',
        display: 'flex', alignItems: 'center', justifyContent: 'center', gap: 8,
      }}>
        {isNative ? '📷' : '✅'} &nbsp; {scanning ? 'Checking in...' : isNative ? 'Open Camera to Scan' : 'Check In'}
      </button>

      <style>{`
        @keyframes scanMove {
          0% { top: 40px; }
          50% { top: calc(100% - 44px); }
          100% { top: 40px; }
        }
      `}</style>
    </div>
  );
};
