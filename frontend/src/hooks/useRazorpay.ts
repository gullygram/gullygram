import { useCallback } from 'react';
import { paymentService } from '../services/paymentService';
import { toast } from 'react-hot-toast';

// Extend Window to include Razorpay checkout script
declare global {
  interface Window {
    Razorpay: new (options: RazorpayOptions) => RazorpayInstance;
  }
}

interface RazorpayOptions {
  key: string;
  amount: number;
  currency: string;
  name: string;
  description: string;
  order_id: string;
  handler: (response: RazorpaySuccessResponse) => void;
  prefill?: { name?: string; email?: string; contact?: string };
  theme?: { color?: string };
  modal?: { ondismiss?: () => void };
}

interface RazorpaySuccessResponse {
  razorpay_order_id: string;
  razorpay_payment_id: string;
  razorpay_signature: string;
}

interface RazorpayInstance {
  open: () => void;
}

/** Dynamically loads the Razorpay checkout.js script */
function loadRazorpayScript(): Promise<boolean> {
  return new Promise((resolve) => {
    if (window.Razorpay) return resolve(true);
    const script = document.createElement('script');
    script.src = 'https://checkout.razorpay.com/v1/checkout.js';
    script.onload = () => resolve(true);
    script.onerror = () => resolve(false);
    document.body.appendChild(script);
  });
}

interface UseRazorpayOptions {
  plan: string;
  amount: number; // in paise — e.g. ₹99 → 9900
  userName?: string;
  userEmail?: string;
  userPhone?: string;
  onSuccess?: (paymentId: string) => void;
  onFailure?: () => void;
}

/**
 * useRazorpay — hook that handles the full payment flow:
 * 1. Creates a server-side order
 * 2. Opens Razorpay checkout popup
 * 3. Verifies the payment signature server-side
 * 4. Calls onSuccess / onFailure callbacks
 */
export function useRazorpay() {
  const initiatePayment = useCallback(async (opts: UseRazorpayOptions) => {
    const scriptLoaded = await loadRazorpayScript();
    if (!scriptLoaded) {
      toast.error('Could not load payment gateway. Please check your connection.');
      return;
    }

    let orderData;
    try {
      orderData = await paymentService.createOrder(opts.amount, opts.plan);
    } catch {
      toast.error('Failed to create payment order. Please try again.');
      opts.onFailure?.();
      return;
    }

    const razorpayOptions: RazorpayOptions = {
      key: orderData.keyId,
      amount: orderData.amount,
      currency: orderData.currency,
      name: 'GullyGram',
      description: opts.plan.replace(/_/g, ' '),
      order_id: orderData.orderId,
      prefill: {
        name: opts.userName,
        email: opts.userEmail,
        contact: opts.userPhone,
      },
      theme: { color: '#6366F1' }, // GullyGram indigo
      modal: {
        ondismiss: () => {
          toast('Payment cancelled.', { icon: '❌' });
          opts.onFailure?.();
        },
      },
      handler: async (response: RazorpaySuccessResponse) => {
        try {
          const verified = await paymentService.verifyPayment({
            razorpayOrderId: response.razorpay_order_id,
            razorpayPaymentId: response.razorpay_payment_id,
            razorpaySignature: response.razorpay_signature,
          });

          if (verified) {
            toast.success('Payment successful! Welcome to GullyGram Pro 🎉');
            opts.onSuccess?.(response.razorpay_payment_id);
          } else {
            toast.error('Payment verification failed. Contact support.');
            opts.onFailure?.();
          }
        } catch {
          toast.error('Could not verify payment. Please contact support.');
          opts.onFailure?.();
        }
      },
    };

    const rzp = new window.Razorpay(razorpayOptions);
    rzp.open();
  }, []);

  return { initiatePayment };
}
