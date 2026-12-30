import { createQueryCache } from '@buildestate/contracts';
import type { AppointmentPage, PropertyDTO } from '@buildestate/contracts';
import axios from 'axios';

// API Base URL - uses env variable or falls back to localhost
const API_BASE_URL = import.meta.env.VITE_API_BASE_URL
  ? `${import.meta.env.VITE_API_BASE_URL}/api`
  : 'http://localhost:4000/api';

// Create axios instance
export const queryCache = createQueryCache();

const apiClient = axios.create({
  baseURL: API_BASE_URL,
  withCredentials: true, // sends httpOnly user_refresh cookie on every request
});

// ── Request interceptor: attach auth token ──────────────────
apiClient.interceptors.request.use(
  (config) => {
    if (config.method && config.method !== 'get') queryCache.clear();
    const token = localStorage.getItem('buildestate_token');
    if (token) config.headers.Authorization = `Bearer ${token}`;
    return config;
  },
  (error) => Promise.reject(error)
);

// ── Silent refresh on 401 ───────────────────────────────────
let _refreshPromise: Promise<unknown> | null = null;

const attemptRefresh = () => {
  if (!_refreshPromise) {
    _refreshPromise = axios
      .post(`${API_BASE_URL}/users/refresh`, {}, { withCredentials: true })
      .finally(() => { _refreshPromise = null; });
  }
  return _refreshPromise;
};

const clearSession = () => {
  queryCache.clear();
  localStorage.removeItem('buildestate_token');
  localStorage.removeItem('buildestate_user');
  window.dispatchEvent(new Event('buildestate:session'));
};

apiClient.interceptors.response.use(
  (response) => response,
  async (error) => {
    const original = error.config as typeof error.config & { _retried?: boolean };
    const url: string = original?.url ?? '';

    // Don't try to refresh on auth endpoints themselves
    const isAuthEndpoint = url.includes('/users/refresh') || url.includes('/users/login') || url.includes('/users/logout');

    if (error.response?.status === 401 && original && !original._retried && !isAuthEndpoint) {
      original._retried = true;
      try {
        const { data } = await attemptRefresh() as { data: { token: string; success: boolean } };
        if (data.success && data.token) {
          localStorage.setItem('buildestate_token', data.token);
          window.dispatchEvent(new Event('buildestate:session'));
          original.headers.Authorization = `Bearer ${data.token}`;
          return apiClient(original);
        }
      } catch {
        clearSession();
        return Promise.reject(error);
      }
    }

    if (error.response?.status === 401 && !isAuthEndpoint) {
      clearSession();
    }

    return Promise.reject(error);
  }
);

// ═══════════════════════════════════════════════════════════
// API Endpoints — aligned with backend routes
// ═══════════════════════════════════════════════════════════

window.addEventListener('storage', () => queryCache.clear());

// User Authentication
// Backend register expects { name, email, password }
// We transform fullName → name here so the UI can keep using fullName
export const userAPI = {
  register: (data: { fullName: string; email: string; phone: string; password: string }) =>
    apiClient.post('/users/register', {
      name: data.fullName,
      email: data.email,
      password: data.password,
    }),

  login: (data: { email: string; password: string; rememberMe?: boolean }) =>
    apiClient.post('/users/login', data),

  forgotPassword: (email: string) =>
    apiClient.post('/users/forgot', { email }),

  resetPassword: (token: string, password: string) =>
    apiClient.post(`/users/reset/${token}`, { password }),

  verifyEmail: (token: string) =>
    queryCache.get(`verify:${token}`, () => apiClient.get(`/users/verify/${token}`)),

  resendVerification: (email: string) => apiClient.post('/users/resend-verification', { email }),

  getProfile: () =>
    apiClient.get('/users/me'),

  updateProfile: (data: { name?: string; currentPassword?: string; newPassword?: string }) =>
    apiClient.put('/users/me', data),

  refresh: () => apiClient.post('/users/refresh', {}),
  logout: () => apiClient.post('/users/logout', {}),
};

// Properties (CRUD — admin-managed listings)
export const propertiesAPI = {
  getAll: (params: Record<string, string | number | undefined> = {}, signal?: AbortSignal) =>
    queryCache.get(JSON.stringify(['/products/list', params]), () => apiClient.get('/products/list', { params }), signal),

  getById: (id: string) =>
    queryCache.get(`/products/single/${id}`, () => apiClient.get(`/products/single/${id}`)),
};

// User-submitted property listings (require auth)
export const userListingsAPI = {
  create: (formData: FormData) =>
    apiClient.post('/user/properties', formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    }),

  getMyListings: (params: { page?: number; limit?: number } = {}, signal?: AbortSignal) =>
    apiClient.get('/user/properties', { params, signal }),

  getById: (id: string) => apiClient.get<{ success: boolean; property: PropertyDTO }>(`/user/properties/${id}`),

  update: (id: string, formData: FormData) =>
    apiClient.put(`/user/properties/${id}`, formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    }),

  delete: (id: string, expectedVersion?: number) =>
    apiClient.delete(`/user/properties/${id}`, { data: { expectedVersion } }),
};

// Appointments (supports guest + auth bookings)
export const appointmentsAPI = {
  schedule: (data: {
    propertyId: string;
    date: string;
    time: string;
    name: string;
    email: string;
    phone: string;
    message?: string;
  }) =>
    apiClient.post(localStorage.getItem('buildestate_token') ? '/appointments/schedule/auth' : '/appointments/schedule', data),

  getByUser: (params: { page?: number; limit?: number; status?: string } = {}) =>
    apiClient.get<AppointmentPage>('/appointments/user', { params }),

  // backend reads req.body.reason
  cancel: (id: string, reason?: string, expectedVersion?: number) =>
    apiClient.put(`/appointments/cancel/${id}`, { reason, expectedVersion }),
};

// Contact Form
export const contactAPI = {
  // propertyId is optional: set it to send an enquiry about one listing.
  submit: (data: { name: string; email: string; phone?: string; message: string; propertyId?: string }) =>
    apiClient.post('/forms/submit', data),
  mine: (params: { page?: number; limit?: number } = {}) => apiClient.get('/forms/mine', { params }),
};

// Saved (favourite) properties — signed-in users only
export const favouritesAPI = {
  list: () => apiClient.get<{ success: boolean; properties: PropertyDTO[] }>('/favourites'),
  add: (propertyId: string) => apiClient.put(`/favourites/${propertyId}`),
  remove: (propertyId: string) => apiClient.delete(`/favourites/${propertyId}`),
};

export default apiClient;

