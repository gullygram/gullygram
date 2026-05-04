import React, { useState } from 'react';
import { useRazorpay } from '../hooks/useRazorpay';
import { useAuthStore } from '../store/authStore';
import '../styles/subscription.css';

interface Plan {
  id: string;
  name: string;
  price: number;       // in paise
  displayPrice: string;
  period: string;
  features: string[];
  popular?: boolean;
}

const PLANS: Plan[] = [
  {
    id: 'PRO_MONTHLY',
    name: 'Pro Monthly',
    price: 9900,         // ₹99
    displayPrice: '₹99',
    period: '/month',
    features: [
      'Unlimited Circle memberships',
      'Priority in local feeds',
      'Verified Pro badge',
      'Advanced Radar filters',
      'Ad-free experience',
    ],
  },
  {
    id: 'PRO_YEARLY',
    name: 'Pro Yearly',
    price: 79900,        // ₹799
    displayPrice: '₹799',
    period: '/year',
    popular: true,
    features: [
      'Everything in Monthly',
      '33% savings vs monthly',
      'Priority support',
      'Exclusive yearly member events',
      'Early access to new features',
    ],
  },
];

interface SubscriptionModalProps {
  isOpen: boolean;
  onClose: () => void;
}

const SubscriptionModal: React.FC<SubscriptionModalProps> = ({ isOpen, onClose }) => {
  const { initiatePayment } = useRazorpay();
  const alias = useAuthStore((s) => s.alias);
  const [loading, setLoading] = useState<string | null>(null);

  if (!isOpen) return null;

  const handlePay = async (plan: Plan) => {
    setLoading(plan.id);
    await initiatePayment({
      plan: plan.id,
      amount: plan.price,
      userName: alias ?? undefined,
      onSuccess: () => {
        setLoading(null);
        onClose();
      },
      onFailure: () => setLoading(null),
    });
  };

  return (
    <div className="subscription-overlay" onClick={onClose} id="subscription-modal-overlay">
      <div
        className="subscription-modal"
        onClick={(e) => e.stopPropagation()}
        id="subscription-modal"
      >
        {/* Header */}
        <div className="subscription-header">
          <div className="subscription-logo">⚡ GullyGram Pro</div>
          <p className="subscription-subtitle">
            Unlock the full power of your local circle
          </p>
          <button className="subscription-close" onClick={onClose} id="subscription-close-btn">
            ✕
          </button>
        </div>

        {/* Plans */}
        <div className="plans-grid">
          {PLANS.map((plan) => (
            <div
              key={plan.id}
              className={`plan-card ${plan.popular ? 'plan-card--popular' : ''}`}
              id={`plan-card-${plan.id.toLowerCase()}`}
            >
              {plan.popular && <div className="plan-badge">🔥 Best Value</div>}
              <h3 className="plan-name">{plan.name}</h3>
              <div className="plan-price">
                <span className="plan-price-amount">{plan.displayPrice}</span>
                <span className="plan-price-period">{plan.period}</span>
              </div>
              <ul className="plan-features">
                {plan.features.map((f) => (
                  <li key={f} className="plan-feature-item">
                    <span className="plan-feature-check">✓</span>
                    {f}
                  </li>
                ))}
              </ul>
              <button
                className={`plan-cta ${plan.popular ? 'plan-cta--popular' : ''}`}
                onClick={() => handlePay(plan)}
                disabled={loading !== null}
                id={`pay-btn-${plan.id.toLowerCase()}`}
              >
                {loading === plan.id ? (
                  <span className="plan-cta-loading">Processing…</span>
                ) : (
                  `Get ${plan.name}`
                )}
              </button>
            </div>
          ))}
        </div>

        <p className="subscription-footnote">
          🔒 Secure payments via Razorpay · Cancel anytime
        </p>
      </div>
    </div>
  );
};

export default SubscriptionModal;
