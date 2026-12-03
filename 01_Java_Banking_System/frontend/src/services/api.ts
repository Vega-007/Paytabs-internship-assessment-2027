import axios from 'axios';
import type {
  AdminDashboardData,
  CustomerBalance,
  LoginResponse,
  TopUpPayload,
  TransactionResponse,
  TransactionView,
  UserProfile,
} from '../types/banking';

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080';
const TOKEN_STORAGE_KEY = 'paytabs_auth_token';

export const tokenStorage = {
  get: (): string | null => sessionStorage.getItem(TOKEN_STORAGE_KEY),
  set: (token: string): void => sessionStorage.setItem(TOKEN_STORAGE_KEY, token),
  clear: (): void => sessionStorage.removeItem(TOKEN_STORAGE_KEY),
};

export const apiClient = axios.create({
  baseURL: API_BASE_URL,
  headers: {
    'Content-Type': 'application/json',
  },
  timeout: 10000,
});

apiClient.interceptors.request.use((config) => {
  const token = tokenStorage.get();
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

let unauthorizedHandler: (() => void) | null = null;

export function registerUnauthorizedHandler(handler: () => void) {
  unauthorizedHandler = handler;
}

apiClient.interceptors.response.use(
  (response) => response,
  (error) => {
    const status = error?.response?.status;
    const requestUrl: string = error?.config?.url || '';
    const isAuthLogin = requestUrl.includes('/api/auth/login');
    const isTopUpPinCheck = requestUrl.includes('/api/customer/topup') || requestUrl.includes('/transaction');

    if (status === 401 && !isAuthLogin && !isTopUpPinCheck) {
      tokenStorage.clear();
      if (unauthorizedHandler) {
        unauthorizedHandler();
      }
    }
    return Promise.reject(error);
  }
);

export const authApi = {
  login: async (username: string, password: string): Promise<LoginResponse> => {
    const { data } = await apiClient.post<LoginResponse>('/api/auth/login', { username, password });
    return data;
  },
  logout: async (): Promise<void> => {
    await apiClient.post('/api/auth/logout');
  },
  me: async (): Promise<UserProfile> => {
    const { data } = await apiClient.get<UserProfile>('/api/auth/me');
    return data;
  },
};

export const adminApi = {
  getDashboard: async (): Promise<AdminDashboardData> => {
    const { data } = await apiClient.get<AdminDashboardData>('/api/admin/dashboard');
    return data;
  },
  getTransactions: async (params?: {
    cardNumber?: string;
    status?: string;
    type?: string;
  }): Promise<TransactionView[]> => {
    const { data } = await apiClient.get<TransactionView[]>('/api/admin/transactions', { params });
    return data;
  },
};

export const customerApi = {
  getBalance: async (): Promise<CustomerBalance> => {
    const { data } = await apiClient.get<CustomerBalance>('/api/customer/balance');
    return data;
  },
  getTransactions: async (): Promise<TransactionView[]> => {
    const { data } = await apiClient.get<TransactionView[]>('/api/customer/transactions');
    return data;
  },
  getProfile: async (): Promise<UserProfile> => {
    const { data } = await apiClient.get<UserProfile>('/api/customer/profile');
    return data;
  },
  topUp: async (payload: TopUpPayload): Promise<TransactionResponse> => {
    const { data } = await apiClient.post<TransactionResponse>('/api/customer/topup', payload);
    return data;
  },
};
