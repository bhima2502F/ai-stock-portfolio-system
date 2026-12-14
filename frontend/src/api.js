const API_BASE = import.meta.env.VITE_API_URL || "/api";

async function request(path, options = {}, token = null) {
  const headers = {
    "Content-Type": "application/json",
    ...(options.headers || {}),
  };
  if (token) {
    headers.Authorization = `Bearer ${token}`;
  }

  const res = await fetch(`${API_BASE}${path}`, {
    ...options,
    headers,
  });

  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    throw new Error(data.error || `Request failed (${res.status})`);
  }
  return data;
}

export const api = {
  login: (email, password) =>
    request("/auth/login", { method: "POST", body: JSON.stringify({ email, password }) }),

  sendOtp: (email) =>
    request("/auth/send-otp", { method: "POST", body: JSON.stringify({ email }) }),

  register: (payload) =>
    request("/auth/register", { method: "POST", body: JSON.stringify(payload) }),

  sendResetOtp: (email) =>
    request("/auth/forgot-password/send-otp", { method: "POST", body: JSON.stringify({ email }) }),

  resetPassword: (payload) =>
    request("/auth/forgot-password/reset", { method: "POST", body: JSON.stringify(payload) }),

  getMe: (token) => request("/auth/me", {}, token),

  getPortfolios: (token) => request("/portfolios", {}, token),

  createPortfolio: (token, payload) =>
    request("/portfolios", { method: "POST", body: JSON.stringify(payload) }, token),

  getPortfolioAnalytics: (token, portfolioId) =>
    request(`/portfolios/${portfolioId}/analytics`, {}, token),

  executeTrade: (token, portfolioId, payload) =>
    request(`/portfolios/${portfolioId}/trade`, { method: "POST", body: JSON.stringify(payload) }, token),

  getTransactions: (token, portfolioId) =>
    request(`/transactions${portfolioId ? `?portfolioId=${portfolioId}` : ""}`, {}, token),

  getRecommendations: (riskProfile = "ALL", market = "ALL", limit = 12) =>
    request(`/stocks/recommendations?riskProfile=${riskProfile}&market=${market}&limit=${limit}`),

  analyzeStock: (symbol) => request(`/stocks/${encodeURIComponent(symbol)}/analysis`),
};
