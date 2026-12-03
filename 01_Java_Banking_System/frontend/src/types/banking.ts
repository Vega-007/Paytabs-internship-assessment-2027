export type UserRole = 'SUPER_ADMIN' | 'CUSTOMER';

export interface UserProfile {
  username: string;
  fullName: string;
  role: UserRole;
  maskedCardNumber: string | null;
  cardStatus: string | null;
}

export interface LoginResponse {
  token: string;
  tokenType: string;
  expiresInSeconds: number;
  user: UserProfile;
}

export interface TransactionView {
  transactionId: string;
  cardNumber: string;
  maskedCardNumber: string;
  type: 'withdraw' | 'topup' | string;
  amount: number;
  status: 'SUCCESS' | 'FAILED' | string;
  timestamp: string;
  responseCode: string;
  message: string;
}

export interface AdminDashboardData {
  totalTransactions: number;
  successfulTransactions: number;
  failedTransactions: number;
  totalSuccessfulAmount: number;
  totalWithdrawAmount: number;
  totalTopupAmount: number;
  successRate: number;
  recentTransactions: TransactionView[];
  statusBreakdown: Record<string, number>;
  typeBreakdown: Record<string, number>;
}

export interface CustomerBalance {
  cardHolder: string;
  maskedCardNumber: string;
  balance: number;
  status: 'ACTIVE' | 'BLOCKED' | string;
}

export interface TransactionResponse {
  status: 'SUCCESS' | 'FAILED' | string;
  respCode: string;
  balance?: number;
  message: string;
  transactionId?: string;
}

export interface TopUpPayload {
  amount: number;
  pin: string;
  cardNumber?: string;
}
