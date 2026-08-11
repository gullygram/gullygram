import { api } from './api';

export interface PaymentOrderResponse {
  orderId: string;
  amount: number;
  currency: string;
  keyId: string;
  plan: string;
}

export interface PaymentVerifyRequest {
  razorpayOrderId: string;
  razorpayPaymentId: string;
  razorpaySignature: string;
}

export const paymentService = {
  /** Creates a Razorpay order on the backend and returns checkout data */
  createOrder: async (amount: number, plan: string): Promise<PaymentOrderResponse> => {
    const { data } = await api.post('/payments/create-order', { amount, plan });
    return data.data;
  },

  /** Sends the three Razorpay tokens to the backend for HMAC verification */
  verifyPayment: async (payload: PaymentVerifyRequest): Promise<boolean> => {
    const { data } = await api.post('/payments/verify', payload);
    return data.data?.verified === true;
  },

  /** Fetches the user's payment history */
  getHistory: async () => {
    const { data } = await api.get('/payments/history');
    return data.data;
  },
};
