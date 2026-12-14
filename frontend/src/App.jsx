import React, { useEffect, useMemo, useState } from "react";
import {
  Activity,
  ArrowDownRight,
  ArrowUpRight,
  BarChart3,
  BrainCircuit,
  Briefcase,
  Eye,
  EyeOff,
  History,
  LogOut,
  Plus,
  RefreshCw,
  Search,
  ShieldCheck,
  Sparkles,
  TrendingUp,
  User,
  Wallet,
} from "lucide-react";
import { api } from "./api.js";
import PriceSparkline from "./components/PriceSparkline.jsx";
import TradeModal from "./components/TradeModal.jsx";

const SIGNAL_STYLES = {
  STRONG_BUY: "bg-emerald-500/15 text-emerald-300 border-emerald-500/30",
  BUY: "bg-teal-500/15 text-teal-300 border-teal-500/30",
  HOLD: "bg-amber-500/15 text-amber-300 border-amber-500/30",
  SELL: "bg-rose-500/15 text-rose-300 border-rose-500/30",
};

const fmtMoney = (n) =>
  `$${Number(n || 0).toLocaleString("en-US", { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;

export default function App() {
  const [token, setToken] = useState(() => localStorage.getItem("qp_token") || "");
  const [user, setUser] = useState(null);
  const [authMode, setAuthMode] = useState("login");
  const [authForm, setAuthForm] = useState(() => {
    const prefillEmail = sessionStorage.getItem("qp_prefill_email") || "";
    if (prefillEmail) sessionStorage.removeItem("qp_prefill_email");
    return { fullName: "", email: prefillEmail, password: "", otp: "", riskTolerance: "MODERATE" };
  });
  const [authError, setAuthError] = useState("");
  const [authSuccess, setAuthSuccess] = useState(() => {
    const msg = sessionStorage.getItem("qp_auth_success") || "";
    if (msg) sessionStorage.removeItem("qp_auth_success");
    return msg;
  });
  const [showPassword, setShowPassword] = useState(false);
  const [authLoading, setAuthLoading] = useState(false);
  const [otpSending, setOtpSending] = useState(false);
  const [otpSent, setOtpSent] = useState(false);
  const [otpPreview, setOtpPreview] = useState("");
  const [otpCooldown, setOtpCooldown] = useState(0);

  const [activeTab, setActiveTab] = useState("overview");
  const [portfolios, setPortfolios] = useState([]);
  const [selectedPortfolioId, setSelectedPortfolioId] = useState(null);
  const [analytics, setAnalytics] = useState(null);
  const [transactions, setTransactions] = useState([]);
  const [recommendations, setRecommendations] = useState([]);

  const [marketFilter, setMarketFilter] = useState("ALL");
  const [riskFilter, setRiskFilter] = useState("ALL");
  const [searchQuery, setSearchQuery] = useState("");
  const [selectedStock, setSelectedStock] = useState(null);
  const [tradeModalState, setTradeModalState] = useState(null);
  const [newPortfolioName, setNewPortfolioName] = useState("");
  const [showNewPortfolio, setShowNewPortfolio] = useState(false);
  const [busy, setBusy] = useState(false);
  const [bannerError, setBannerError] = useState("");

  useEffect(() => {
    loadRecommendations();
  }, [marketFilter, riskFilter]);

  useEffect(() => {
    if (!token) return;
    bootstrapUserSession(token);
  }, [token]);

  useEffect(() => {
    if (!token || !selectedPortfolioId) return;
    loadPortfolioDetails(token, selectedPortfolioId);
  }, [token, selectedPortfolioId]);

  useEffect(() => {
    if (otpCooldown <= 0) return;
    const timer = setTimeout(() => setOtpCooldown((c) => c - 1), 1000);
    return () => clearTimeout(timer);
  }, [otpCooldown]);

  async function loadRecommendations() {
    try {
      const data = await api.getRecommendations(riskFilter, marketFilter, 15);
      setRecommendations(data);
      if (data.length > 0 && !selectedStock) {
        setSelectedStock(data[0]);
      }
    } catch (err) {
      setBannerError(err.message);
    }
  }

  async function bootstrapUserSession(jwt) {
    setBusy(true);
    setBannerError("");
    try {
      const [me, list] = await Promise.all([api.getMe(jwt), api.getPortfolios(jwt)]);
      setUser(me);
      setPortfolios(list);
      if (list.length > 0) {
        setSelectedPortfolioId((prev) => (list.some((p) => p.id === prev) ? prev : list[0].id));
      }
    } catch {
      handleLogout();
    } finally {
      setBusy(false);
    }
  }

  async function loadPortfolioDetails(jwt, portfolioId) {
    setBusy(true);
    try {
      const [an, txs, me] = await Promise.all([
        api.getPortfolioAnalytics(jwt, portfolioId),
        api.getTransactions(jwt, portfolioId),
        api.getMe(jwt),
      ]);
      setAnalytics(an);
      setTransactions(txs);
      setUser(me);
    } catch (err) {
      setBannerError(err.message);
    } finally {
      setBusy(false);
    }
  }

  async function handleSendOtp() {
    const cleanEmail = authForm.email.trim();
    if (!cleanEmail) {
      setAuthError("Enter your email address first to receive a 4-digit OTP");
      return;
    }
    setAuthError("");
    setAuthSuccess("");
    setOtpSending(true);
    try {
      const res =
        authMode === "forgot"
          ? await api.sendResetOtp(cleanEmail)
          : await api.sendOtp(cleanEmail);
      setOtpSent(true);
      setOtpPreview(res.devOtp || "");
      setOtpCooldown(30);
    } catch (err) {
      setAuthError(err.message);
    } finally {
      setOtpSending(false);
    }
  }

  function switchAuthMode(nextMode, keepEmail = false) {
    setAuthMode(nextMode);
    setAuthError("");
    if (nextMode !== "login") setAuthSuccess("");
    setShowPassword(false);
    setOtpSent(false);
    setOtpPreview("");
    setOtpCooldown(0);
    setAuthForm((prev) => ({
      fullName: "",
      email: keepEmail ? prev.email : "",
      password: "",
      otp: "",
      riskTolerance: "MODERATE",
    }));
  }

  async function handleAuthSubmit(e) {
    e.preventDefault();
    setAuthError("");
    setAuthSuccess("");
    setAuthLoading(true);
    try {
      if (authMode === "login") {
        const res = await api.login(authForm.email, authForm.password);
        localStorage.setItem("qp_token", res.token);
        setToken(res.token);
        setUser(res.user);
      } else if (authMode === "register") {
        await api.register(authForm);
        sessionStorage.setItem(
          "qp_auth_success",
          "Registration successful! Please sign in with your new account."
        );
        sessionStorage.setItem("qp_prefill_email", authForm.email.trim());
        setAuthSuccess("Registration successful! Refreshing to Sign In...");
        setAuthForm({ fullName: "", email: authForm.email.trim(), password: "", otp: "", riskTolerance: "MODERATE" });
        setOtpSent(false);
        setOtpPreview("");
        setOtpCooldown(0);
        setTimeout(() => {
          window.location.reload();
        }, 1000);
      } else {
        await api.resetPassword({
          email: authForm.email.trim(),
          otp: authForm.otp,
          newPassword: authForm.password,
        });
        sessionStorage.setItem(
          "qp_auth_success",
          "Password reset successful! Please sign in with your new password."
        );
        sessionStorage.setItem("qp_prefill_email", authForm.email.trim());
        setAuthSuccess("Password reset successful! Refreshing to Sign In...");
        setAuthForm({ fullName: "", email: authForm.email.trim(), password: "", otp: "", riskTolerance: "MODERATE" });
        setOtpSent(false);
        setOtpPreview("");
        setOtpCooldown(0);
        setTimeout(() => {
          window.location.reload();
        }, 1000);
      }
    } catch (err) {
      setAuthError(err.message);
    } finally {
      setAuthLoading(false);
    }
  }

  async function handleDemoLogin() {
    setAuthError("");
    setAuthLoading(true);
    try {
      const res = await api.login("demo@bhima.ai", "Demo@1234");
      localStorage.setItem("qp_token", res.token);
      setToken(res.token);
      setUser(res.user);
    } catch (err) {
      setAuthError(err.message);
    } finally {
      setAuthLoading(false);
    }
  }

  function handleLogout() {
    localStorage.removeItem("qp_token");
    setToken("");
    setUser(null);
    setPortfolios([]);
    setSelectedPortfolioId(null);
    setAnalytics(null);
    setTransactions([]);
    setAuthForm({ fullName: "", email: "", password: "", otp: "", riskTolerance: "MODERATE" });
    setAuthError("");
    setAuthSuccess("");
    setShowPassword(false);
    setOtpSent(false);
    setOtpPreview("");
    setOtpCooldown(0);
  }

  async function handleCreatePortfolio(e) {
    e.preventDefault();
    if (!newPortfolioName.trim()) return;
    try {
      const created = await api.createPortfolio(token, {
        name: newPortfolioName,
        targetRisk: user?.riskTolerance || "MODERATE",
      });
      const updated = [...portfolios, created];
      setPortfolios(updated);
      setSelectedPortfolioId(created.id);
      setNewPortfolioName("");
      setShowNewPortfolio(false);
    } catch (err) {
      setBannerError(err.message);
    }
  }

  async function handleExecuteTrade(tradePayload) {
    const updatedAnalytics = await api.executeTrade(token, selectedPortfolioId, tradePayload);
    setAnalytics(updatedAnalytics);
    const [txs, me] = await Promise.all([api.getTransactions(token, selectedPortfolioId), api.getMe(token)]);
    setTransactions(txs);
    setUser(me);
  }

  const filteredRecommendations = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    if (!q) return recommendations;
    return recommendations.filter(
      (s) =>
        s.symbol.toLowerCase().includes(q) ||
        s.companyName.toLowerCase().includes(q) ||
        s.sector.toLowerCase().includes(q)
    );
  }, [recommendations, searchQuery]);

  const ownedQuantityMap = useMemo(() => {
    const map = {};
    (analytics?.holdingAnalytics || []).forEach((h) => {
      map[h.symbol] = h.quantity;
    });
    return map;
  }, [analytics]);

  if (!token || !user) {
    const isOtpMode = authMode === "register" || authMode === "forgot";
    return (
      <div className="flex min-h-screen items-center justify-center bg-slate-950 px-4 py-12">
        <div className="grid w-full max-w-4xl gap-8 rounded-3xl border border-slate-800 bg-slate-900/80 p-8 shadow-2xl md:grid-cols-2">
          <div className="flex flex-col justify-between space-y-6">
            <div>
              <div className="inline-flex items-center gap-2 rounded-full border border-indigo-500/30 bg-indigo-500/10 px-3 py-1 text-xs font-semibold text-indigo-300">
                <BrainCircuit className="h-4 w-4" />
                Java Spring Boot + Python ML + React + MySQL
              </div>
              <h1 className="mt-4 text-3xl font-bold tracking-tight text-white">QuantPulse AI</h1>
              <p className="mt-2 text-sm leading-relaxed text-slate-400">
                AI-based stock recommendations, technical indicator forecasting, risk-adjusted portfolio analytics, and paper trade execution.
              </p>
            </div>
            <div className="space-y-3 rounded-2xl border border-slate-800 bg-slate-950/70 p-4 text-xs text-slate-300">
              <div className="flex items-center gap-2 font-medium text-emerald-400">
                <Sparkles className="h-4 w-4" /> Random Forest Return & Confidence Scoring
              </div>
              <div className="flex items-center gap-2 font-medium text-sky-400">
                <BarChart3 className="h-4 w-4" /> Sector Diversification & Sharpe Ratio Analytics
              </div>
              <div className="flex items-center gap-2 font-medium text-amber-400">
                <ShieldCheck className="h-4 w-4" /> Full Portfolio, Holdings & Transaction Ledger
              </div>
            </div>
          </div>

          <div className="rounded-2xl border border-slate-800 bg-slate-950 p-6">
            {authMode === "forgot" ? (
              <div className="mb-5 flex items-center justify-between">
                <div>
                  <h2 className="text-base font-semibold text-white">Reset Password</h2>
                  <p className="text-xs text-slate-400">Verify your email with a 4-digit OTP</p>
                </div>
                <button
                  type="button"
                  onClick={() => switchAuthMode("login", true)}
                  className="text-xs font-medium text-indigo-400 hover:text-indigo-300"
                >
                  Back to Sign In
                </button>
              </div>
            ) : (
              <div className="mb-5 flex gap-2 rounded-xl bg-slate-900 p-1">
                <button
                  type="button"
                  onClick={() => switchAuthMode("login", true)}
                  className={`flex-1 rounded-lg py-2 text-sm font-medium transition ${
                    authMode === "login" ? "bg-indigo-500 text-white" : "text-slate-400 hover:text-white"
                  }`}
                >
                  Sign In
                </button>
                <button
                  type="button"
                  onClick={() => switchAuthMode("register", false)}
                  className={`flex-1 rounded-lg py-2 text-sm font-medium transition ${
                    authMode === "register" ? "bg-indigo-500 text-white" : "text-slate-400 hover:text-white"
                  }`}
                >
                  Register
                </button>
              </div>
            )}

            <form
              key={authMode}
              onSubmit={handleAuthSubmit}
              autoComplete={isOtpMode ? "off" : "on"}
              className="space-y-3.5"
            >
              {authMode === "register" && (
                <>
                  <input
                    required
                    name="register-full-name"
                    autoComplete="name"
                    placeholder="Full Name"
                    value={authForm.fullName}
                    onChange={(e) => setAuthForm({ ...authForm, fullName: e.target.value })}
                    className="w-full rounded-xl border border-slate-800 bg-slate-900 px-3.5 py-2.5 text-sm text-white outline-none focus:border-indigo-500"
                  />
                  <select
                    name="register-risk"
                    value={authForm.riskTolerance}
                    onChange={(e) => setAuthForm({ ...authForm, riskTolerance: e.target.value })}
                    className="w-full rounded-xl border border-slate-800 bg-slate-900 px-3.5 py-2.5 text-sm text-white outline-none focus:border-indigo-500"
                  >
                    <option value="CONSERVATIVE">Conservative Risk</option>
                    <option value="MODERATE">Moderate Risk</option>
                    <option value="AGGRESSIVE">Aggressive Growth</option>
                  </select>
                </>
              )}
              <div className={isOtpMode ? "flex gap-2" : ""}>
                <input
                  required
                  type="email"
                  name={`${authMode}-email`}
                  autoComplete={isOtpMode ? "off" : "username"}
                  placeholder="Email Address"
                  value={authForm.email}
                  onChange={(e) => {
                    setAuthForm({ ...authForm, email: e.target.value });
                    if (isOtpMode && otpSent) {
                      setOtpSent(false);
                      setOtpPreview("");
                    }
                  }}
                  className="w-full rounded-xl border border-slate-800 bg-slate-900 px-3.5 py-2.5 text-sm text-white outline-none focus:border-indigo-500"
                />
                {isOtpMode && (
                  <button
                    type="button"
                    onClick={handleSendOtp}
                    disabled={otpSending || otpCooldown > 0}
                    className="shrink-0 rounded-xl border border-indigo-500/40 bg-indigo-500/15 px-3.5 py-2.5 text-xs font-semibold text-indigo-300 transition hover:bg-indigo-500/25 disabled:opacity-50"
                  >
                    {otpSending ? "Sending..." : otpCooldown > 0 ? `Resend (${otpCooldown}s)` : otpSent ? "Resend OTP" : "Send OTP"}
                  </button>
                )}
              </div>

              {isOtpMode && (
                <div className="space-y-2">
                  <input
                    required
                    type="text"
                    inputMode="numeric"
                    maxLength={4}
                    pattern="\d{4}"
                    name={`${authMode}-otp`}
                    autoComplete="one-time-code"
                    placeholder="Enter 4-digit OTP"
                    value={authForm.otp}
                    onChange={(e) =>
                      setAuthForm({
                        ...authForm,
                        otp: e.target.value.replace(/\D/g, "").slice(0, 4),
                      })
                    }
                    className="w-full rounded-xl border border-slate-800 bg-slate-900 px-3.5 py-2.5 text-sm tracking-[0.25em] text-white outline-none focus:border-indigo-500"
                  />
                  {otpSent && (
                    <div className="flex items-center justify-between rounded-lg border border-sky-500/30 bg-sky-500/10 px-3 py-1.5 text-xs text-sky-300">
                      <span>4-digit OTP sent to {authForm.email.trim()}</span>
                      {otpPreview && (
                        <span className="font-mono font-bold text-white">OTP: {otpPreview}</span>
                      )}
                    </div>
                  )}
                </div>
              )}
              <div className="relative">
                <input
                  required
                  type={showPassword ? "text" : "password"}
                  name={`${authMode}-password`}
                  autoComplete={isOtpMode ? "new-password" : "current-password"}
                  placeholder={authMode === "forgot" ? "New Password" : "Password"}
                  value={authForm.password}
                  onChange={(e) => setAuthForm({ ...authForm, password: e.target.value })}
                  className="w-full rounded-xl border border-slate-800 bg-slate-900 py-2.5 pl-3.5 pr-10 text-sm text-white outline-none focus:border-indigo-500"
                />
                <button
                  type="button"
                  onPointerDown={(e) => {
                    e.preventDefault();
                    setShowPassword(true);
                  }}
                  onPointerUp={() => setShowPassword(false)}
                  onPointerLeave={() => setShowPassword(false)}
                  onPointerCancel={() => setShowPassword(false)}
                  onBlur={() => setShowPassword(false)}
                  onKeyDown={(e) => {
                    if (e.key === " " || e.key === "Enter") {
                      e.preventDefault();
                      setShowPassword(true);
                    }
                  }}
                  onKeyUp={() => setShowPassword(false)}
                  title="Hold to show password"
                  aria-label="Hold to show password"
                  className="absolute inset-y-0 right-0 flex select-none items-center px-3 text-slate-400 hover:text-white"
                >
                  {showPassword ? <EyeOff className="h-4 w-4 text-indigo-400" /> : <Eye className="h-4 w-4" />}
                </button>
              </div>

              {authMode === "login" && (
                <div className="flex justify-end">
                  <button
                    type="button"
                    onClick={() => switchAuthMode("forgot", true)}
                    className="text-xs font-medium text-indigo-400 hover:text-indigo-300"
                  >
                    Forgot password?
                  </button>
                </div>
              )}

              {authSuccess && (
                <p className="rounded-lg border border-emerald-500/30 bg-emerald-500/10 px-3 py-2 text-xs text-emerald-300">
                  {authSuccess}
                </p>
              )}
              {authError && <p className="rounded-lg bg-rose-500/10 px-3 py-2 text-xs text-rose-400">{authError}</p>}

              <button
                type="submit"
                disabled={authLoading}
                className="w-full rounded-xl bg-indigo-500 py-2.5 text-sm font-semibold text-white transition hover:bg-indigo-400 disabled:opacity-50"
              >
                {authLoading
                  ? "Processing..."
                  : authMode === "login"
                  ? "Sign In"
                  : authMode === "register"
                  ? "Create Account ($25,000 Paper Cash)"
                  : "Reset Password"}
              </button>
            </form>

            <div className="my-4 flex items-center gap-3 text-xs text-slate-500">
              <div className="h-px flex-1 bg-slate-800" />
              <span>OR</span>
              <div className="h-px flex-1 bg-slate-800" />
            </div>

            <button
              type="button"
              onClick={handleDemoLogin}
              disabled={authLoading}
              className="w-full rounded-xl border border-emerald-500/30 bg-emerald-500/10 py-2.5 text-sm font-semibold text-emerald-300 transition hover:bg-emerald-500/20"
            >
              Launch Demo Investor (demo@bhima.ai)
            </button>
          </div>
        </div>
      </div>
    );
  }

  const pnlPositive = (analytics?.unrealizedPnl || 0) >= 0;

  return (
    <div className="min-h-screen bg-slate-950 text-slate-100">
      <header className="sticky top-0 z-30 border-b border-slate-800/80 bg-slate-950/90 backdrop-blur">
        <div className="mx-auto flex max-w-7xl flex-wrap items-center justify-between gap-4 px-4 py-3.5 sm:px-6">
          <div className="flex items-center gap-3">
            <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-indigo-500/15 text-indigo-400">
              <BrainCircuit className="h-5 w-5" />
            </div>
            <div>
              <h1 className="text-base font-bold text-white">QuantPulse AI</h1>
              <p className="text-xs text-slate-400">Stock Recommendation &amp; Portfolio Engine</p>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-3">
            <select
              value={selectedPortfolioId || ""}
              onChange={(e) => setSelectedPortfolioId(Number(e.target.value))}
              className="rounded-xl border border-slate-800 bg-slate-900 px-3 py-2 text-sm text-white outline-none focus:border-indigo-500"
            >
              {portfolios.map((p) => (
                <option key={p.id} value={p.id}>
                  {p.name}
                </option>
              ))}
            </select>

            <button
              onClick={() => setShowNewPortfolio((v) => !v)}
              className="inline-flex items-center gap-1.5 rounded-xl border border-slate-800 bg-slate-900 px-3 py-2 text-xs font-medium text-slate-200 hover:border-slate-700 hover:bg-slate-800"
            >
              <Plus className="h-3.5 w-3.5" /> New Portfolio
            </button>

            <div className="flex items-center gap-2 rounded-xl border border-slate-800 bg-slate-900 px-3 py-2 text-xs">
              <User className="h-4 w-4 text-indigo-400" />
              <span className="font-medium text-slate-200">{user.fullName}</span>
            </div>

            <div className="flex items-center gap-2 rounded-xl border border-slate-800 bg-slate-900 px-3 py-2 text-xs">
              <Wallet className="h-4 w-4 text-emerald-400" />
              <span className="text-slate-400">Cash:</span>
              <span className="font-semibold text-white">{fmtMoney(user.cashBalance)}</span>
            </div>

            <button
              onClick={handleLogout}
              className="inline-flex items-center gap-1.5 rounded-xl border border-slate-800 px-3 py-2 text-xs font-medium text-slate-400 hover:bg-slate-900 hover:text-white"
            >
              <LogOut className="h-3.5 w-3.5" /> Sign Out
            </button>
          </div>
        </div>

        {showNewPortfolio && (
          <form
            onSubmit={handleCreatePortfolio}
            className="mx-auto flex max-w-7xl items-center gap-2 border-t border-slate-900 px-4 py-2.5 sm:px-6"
          >
            <input
              value={newPortfolioName}
              onChange={(e) => setNewPortfolioName(e.target.value)}
              placeholder="Portfolio name (e.g., India Nifty Growth)"
              className="flex-1 rounded-lg border border-slate-700 bg-slate-900 px-3 py-1.5 text-sm text-white outline-none focus:border-indigo-500"
            />
            <button type="submit" className="rounded-lg bg-indigo-500 px-4 py-1.5 text-sm font-medium text-white">
              Create
            </button>
          </form>
        )}
      </header>

      <main className="mx-auto max-w-7xl space-y-6 px-4 py-6 sm:px-6">
        {bannerError && (
          <div className="flex items-center justify-between rounded-xl border border-rose-500/30 bg-rose-500/10 px-4 py-2.5 text-sm text-rose-300">
            <span>{bannerError}</span>
            <button onClick={() => setBannerError("")} className="text-xs underline">
              Dismiss
            </button>
          </div>
        )}

        {/* KPI Cards */}
        <section className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-5">
            <div className="flex items-center justify-between text-xs font-medium text-slate-400">
              <span>Total Account Value</span>
              <Briefcase className="h-4 w-4 text-indigo-400" />
            </div>
            <p className="mt-2 text-2xl font-bold text-white">{fmtMoney(analytics?.totalAccountValue)}</p>
            <p className="mt-1 text-xs text-slate-400">
              Invested: {fmtMoney(analytics?.totalMarketValue)} • Cash: {fmtMoney(analytics?.cashBalance)}
            </p>
          </div>

          <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-5">
            <div className="flex items-center justify-between text-xs font-medium text-slate-400">
              <span>Unrealized P&amp;L</span>
              {pnlPositive ? (
                <ArrowUpRight className="h-4 w-4 text-emerald-400" />
              ) : (
                <ArrowDownRight className="h-4 w-4 text-rose-400" />
              )}
            </div>
            <p className={`mt-2 text-2xl font-bold ${pnlPositive ? "text-emerald-400" : "text-rose-400"}`}>
              {pnlPositive ? "+" : ""}
              {fmtMoney(analytics?.unrealizedPnl)}
            </p>
            <p className={`mt-1 text-xs ${pnlPositive ? "text-emerald-300/80" : "text-rose-300/80"}`}>
              {pnlPositive ? "+" : ""}
              {Number(analytics?.unrealizedPnlPct || 0).toFixed(2)}% vs cost basis ({fmtMoney(analytics?.totalInvested)})
            </p>
          </div>

          <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-5">
            <div className="flex items-center justify-between text-xs font-medium text-slate-400">
              <span>Diversification Score</span>
              <Activity className="h-4 w-4 text-sky-400" />
            </div>
            <p className="mt-2 text-2xl font-bold text-white">
              {Number(analytics?.diversificationScore || 0).toFixed(1)}
              <span className="text-sm font-normal text-slate-400"> / 100</span>
            </p>
            <p className="mt-1 text-xs text-slate-400">Risk Tier: {analytics?.riskProfile || "MODERATE"}</p>
          </div>

          <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-5">
            <div className="flex items-center justify-between text-xs font-medium text-slate-400">
              <span>Sharpe &amp; Volatility</span>
              <TrendingUp className="h-4 w-4 text-amber-400" />
            </div>
            <p className="mt-2 text-2xl font-bold text-white">{Number(analytics?.estimatedSharpeRatio || 0).toFixed(2)}</p>
            <p className="mt-1 text-xs text-slate-400">
              Est. Annual Volatility: {Number(analytics?.estimatedVolatilityPct || 0).toFixed(2)}%
            </p>
          </div>
        </section>

        {/* Navigation Tabs */}
        <div className="flex flex-wrap items-center justify-between gap-3 border-b border-slate-800 pb-3">
          <div className="flex gap-2">
            {[
              { id: "overview", label: "Portfolio & Analytics", icon: Briefcase },
              { id: "recommendations", label: "AI Recommendations", icon: Sparkles },
              { id: "transactions", label: "Transactions", icon: History },
            ].map(({ id, label, icon: Icon }) => (
              <button
                key={id}
                onClick={() => setActiveTab(id)}
                className={`inline-flex items-center gap-2 rounded-xl px-4 py-2 text-sm font-medium transition ${
                  activeTab === id
                    ? "bg-indigo-500 text-white shadow-lg shadow-indigo-500/20"
                    : "text-slate-400 hover:bg-slate-900 hover:text-white"
                }`}
              >
                <Icon className="h-4 w-4" />
                {label}
              </button>
            ))}
          </div>

          <button
            onClick={() => {
              loadRecommendations();
              if (selectedPortfolioId) loadPortfolioDetails(token, selectedPortfolioId);
            }}
            className="inline-flex items-center gap-1.5 rounded-xl border border-slate-800 bg-slate-900 px-3 py-2 text-xs text-slate-300 hover:bg-slate-800"
          >
            <RefreshCw className={`h-3.5 w-3.5 ${busy ? "animate-spin" : ""}`} /> Refresh ML Signals
          </button>
        </div>

        {/* Tab 1: Overview & Holdings */}
        {activeTab === "overview" && (
          <div className="grid gap-6 lg:grid-cols-3">
            <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-5 lg:col-span-2">
              <div className="mb-4 flex items-center justify-between">
                <h2 className="text-base font-semibold text-white">Active Holdings &amp; Live ML Signals</h2>
                <span className="text-xs text-slate-400">
                  {(analytics?.holdingAnalytics || []).length} positions
                </span>
              </div>

              {(analytics?.holdingAnalytics || []).length === 0 ? (
                <div className="rounded-xl border border-dashed border-slate-800 p-8 text-center text-sm text-slate-400">
                  No active positions in this portfolio yet. Switch to{" "}
                  <button onClick={() => setActiveTab("recommendations")} className="text-indigo-400 underline">
                    AI Recommendations
                  </button>{" "}
                  to buy your first stock.
                </div>
              ) : (
                <div className="overflow-x-auto">
                  <table className="w-full text-left text-sm">
                    <thead className="border-b border-slate-800 text-xs uppercase text-slate-400">
                      <tr>
                        <th className="pb-3">Asset</th>
                        <th className="pb-3">Qty</th>
                        <th className="pb-3">Avg / Curr</th>
                        <th className="pb-3">Value</th>
                        <th className="pb-3">P&amp;L</th>
                        <th className="pb-3">AI Signal</th>
                        <th className="pb-3 text-right">Action</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-800/70">
                      {analytics.holdingAnalytics.map((h) => {
                        const pos = h.unrealizedPnl >= 0;
                        return (
                          <tr key={h.symbol} className="hover:bg-slate-800/30">
                            <td className="py-3">
                              <div className="font-semibold text-white">{h.symbol}</div>
                              <div className="text-xs text-slate-400">{h.sector}</div>
                            </td>
                            <td className="py-3 text-slate-200">{h.quantity}</td>
                            <td className="py-3 text-xs text-slate-300">
                              <div>{fmtMoney(h.avgBuyPrice)}</div>
                              <div className="text-slate-400">Now: {fmtMoney(h.currentPrice)}</div>
                            </td>
                            <td className="py-3 font-medium text-white">
                              {fmtMoney(h.marketValue)}
                              <div className="text-xs text-slate-400">{h.weightPct}%</div>
                            </td>
                            <td className={`py-3 font-medium ${pos ? "text-emerald-400" : "text-rose-400"}`}>
                              {pos ? "+" : ""}
                              {fmtMoney(h.unrealizedPnl)}
                              <div className="text-xs">
                                ({pos ? "+" : ""}
                                {h.unrealizedPnlPct}%)
                              </div>
                            </td>
                            <td className="py-3">
                              <span
                                className={`inline-block rounded-full border px-2.5 py-0.5 text-xs font-semibold ${
                                  SIGNAL_STYLES[h.aiSignal] || SIGNAL_STYLES.HOLD
                                }`}
                              >
                                {h.aiSignal.replace("_", " ")}
                              </span>
                            </td>
                            <td className="py-3 text-right">
                              <button
                                onClick={() =>
                                  setTradeModalState({
                                    stock: {
                                      symbol: h.symbol,
                                      companyName: h.companyName,
                                      currentPrice: h.currentPrice,
                                    },
                                    defaultType: "SELL",
                                  })
                                }
                                className="rounded-lg border border-slate-700 px-2.5 py-1 text-xs font-medium text-slate-200 hover:bg-slate-800"
                              >
                                Trade
                              </button>
                            </td>
                          </tr>
                        );
                      })}
                    </tbody>
                  </table>
                </div>
              )}
            </div>

            <div className="space-y-6">
              <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-5">
                <h2 className="mb-4 text-base font-semibold text-white">Sector Allocation</h2>
                {(analytics?.sectorAllocation || []).length === 0 ? (
                  <p className="text-xs text-slate-400">Allocation bars will appear once you hold assets.</p>
                ) : (
                  <div className="space-y-3">
                    {analytics.sectorAllocation.map((sec) => (
                      <div key={sec.sector}>
                        <div className="mb-1 flex justify-between text-xs">
                          <span className="text-slate-300">{sec.sector}</span>
                          <span className="font-medium text-white">{sec.weightPct}%</span>
                        </div>
                        <div className="h-2 overflow-hidden rounded-full bg-slate-800">
                          <div
                            className="h-full rounded-full bg-gradient-to-r from-indigo-500 to-emerald-400"
                            style={{ width: `${Math.min(sec.weightPct, 100)}%` }}
                          />
                        </div>
                      </div>
                    ))}
                  </div>
                )}
              </div>

              <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-5">
                <h2 className="mb-3 flex items-center gap-2 text-base font-semibold text-white">
                  <Sparkles className="h-4 w-4 text-indigo-400" /> AI Portfolio Insights
                </h2>
                <ul className="space-y-2.5 text-xs leading-relaxed text-slate-300">
                  {(analytics?.insights || []).map((note, idx) => (
                    <li key={idx} className="rounded-xl border border-slate-800 bg-slate-950/70 p-3">
                      {note}
                    </li>
                  ))}
                </ul>
              </div>
            </div>
          </div>
        )}

        {/* Tab 2: AI Stock Recommendations */}
        {activeTab === "recommendations" && (
          <div className="space-y-5">
            <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-slate-800 bg-slate-900/70 p-4">
              <div className="relative min-w-[220px] flex-1">
                <Search className="absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
                <input
                  value={searchQuery}
                  onChange={(e) => setSearchQuery(e.target.value)}
                  placeholder="Search symbol, company, or sector..."
                  className="w-full rounded-xl border border-slate-800 bg-slate-950 py-2 pl-9 pr-3 text-sm text-white outline-none focus:border-indigo-500"
                />
              </div>

              <div className="flex flex-wrap gap-2">
                <select
                  value={marketFilter}
                  onChange={(e) => setMarketFilter(e.target.value)}
                  className="rounded-xl border border-slate-800 bg-slate-950 px-3 py-2 text-sm text-white outline-none"
                >
                  <option value="ALL">All Markets (US &amp; India)</option>
                  <option value="US">US Equities</option>
                  <option value="INDIA">India (NSE)</option>
                </select>

                <select
                  value={riskFilter}
                  onChange={(e) => setRiskFilter(e.target.value)}
                  className="rounded-xl border border-slate-800 bg-slate-950 px-3 py-2 text-sm text-white outline-none"
                >
                  <option value="ALL">All Risk Levels</option>
                  <option value="CONSERVATIVE">Conservative</option>
                  <option value="MODERATE">Moderate</option>
                  <option value="AGGRESSIVE">Aggressive</option>
                </select>
              </div>
            </div>

            <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
              {filteredRecommendations.map((stock) => {
                const pos = stock.predictedReturnPct >= 0;
                return (
                  <div
                    key={stock.symbol}
                    onClick={() => setSelectedStock(stock)}
                    className={`cursor-pointer rounded-2xl border p-5 transition ${
                      selectedStock?.symbol === stock.symbol
                        ? "border-indigo-500/60 bg-slate-900 shadow-lg shadow-indigo-500/10"
                        : "border-slate-800 bg-slate-900/70 hover:border-slate-700"
                    }`}
                  >
                    <div className="flex items-start justify-between">
                      <div>
                        <div className="flex items-center gap-2">
                          <span className="text-lg font-bold text-white">{stock.symbol}</span>
                          <span className="rounded bg-slate-800 px-1.5 py-0.5 text-[10px] font-medium text-slate-300">
                            {stock.market}
                          </span>
                        </div>
                        <p className="text-xs text-slate-400">
                          {stock.companyName} • {stock.sector}
                        </p>
                      </div>
                      <span
                        className={`rounded-full border px-2.5 py-0.5 text-xs font-semibold ${
                          SIGNAL_STYLES[stock.signal] || SIGNAL_STYLES.HOLD
                        }`}
                      >
                        {stock.signal.replace("_", " ")}
                      </span>
                    </div>

                    <div className="my-4 flex items-center justify-between">
                      <div>
                        <div className="text-2xl font-bold text-white">{fmtMoney(stock.currentPrice)}</div>
                        <div className={`text-xs font-medium ${pos ? "text-emerald-400" : "text-rose-400"}`}>
                          20D ML Forecast: {pos ? "+" : ""}
                          {stock.predictedReturnPct}% ({fmtMoney(stock.predictedPrice20d)})
                        </div>
                      </div>
                      <PriceSparkline points={stock.priceHistory} positive={pos} width={110} height={38} />
                    </div>

                    <div className="grid grid-cols-3 gap-2 rounded-xl bg-slate-950/70 p-2.5 text-center text-xs">
                      <div>
                        <div className="text-slate-400">AI Score</div>
                        <div className="font-semibold text-indigo-300">{stock.aiScore}</div>
                      </div>
                      <div>
                        <div className="text-slate-400">Confidence</div>
                        <div className="font-semibold text-white">{stock.confidenceScore}%</div>
                      </div>
                      <div>
                        <div className="text-slate-400">RSI-14</div>
                        <div className="font-semibold text-white">{stock.rsi14}</div>
                      </div>
                    </div>

                    <ul className="mt-3 space-y-1 text-xs text-slate-400">
                      {(stock.rationale || []).slice(0, 2).map((line, i) => (
                        <li key={i}>• {line}</li>
                      ))}
                    </ul>

                    <div className="mt-4 flex items-center justify-between border-t border-slate-800/80 pt-3">
                      <span className="text-[11px] uppercase tracking-wider text-slate-500">
                        {stock.riskLevel} • Vol {stock.annualizedVolatilityPct}%
                      </span>
                      <button
                        type="button"
                        onClick={(e) => {
                          e.stopPropagation();
                          setTradeModalState({ stock, defaultType: "BUY" });
                        }}
                        className="rounded-xl bg-indigo-500 px-3.5 py-1.5 text-xs font-semibold text-white hover:bg-indigo-400"
                      >
                        Buy / Trade
                      </button>
                    </div>
                  </div>
                );
              })}
            </div>
          </div>
        )}

        {/* Tab 3: Transactions Ledger */}
        {activeTab === "transactions" && (
          <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-5">
            <h2 className="mb-4 text-base font-semibold text-white">Executed Transactions Ledger</h2>
            {transactions.length === 0 ? (
              <p className="text-sm text-slate-400">No transactions recorded yet for this portfolio.</p>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-left text-sm">
                  <thead className="border-b border-slate-800 text-xs uppercase text-slate-400">
                    <tr>
                      <th className="pb-3">Date / Time</th>
                      <th className="pb-3">Symbol</th>
                      <th className="pb-3">Type</th>
                      <th className="pb-3">Shares</th>
                      <th className="pb-3">Price</th>
                      <th className="pb-3 text-right">Total Amount</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-800/70">
                    {transactions.map((tx) => (
                      <tr key={tx.id} className="hover:bg-slate-800/30">
                        <td className="py-3 text-xs text-slate-400">
                          {new Date(tx.executedAt).toLocaleString()}
                        </td>
                        <td className="py-3 font-semibold text-white">{tx.symbol}</td>
                        <td className="py-3">
                          <span
                            className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${
                              tx.tradeType === "BUY"
                                ? "bg-emerald-500/15 text-emerald-300"
                                : "bg-rose-500/15 text-rose-300"
                            }`}
                          >
                            {tx.tradeType}
                          </span>
                        </td>
                        <td className="py-3 text-slate-200">{tx.quantity}</td>
                        <td className="py-3 text-slate-300">{fmtMoney(tx.price)}</td>
                        <td className="py-3 text-right font-semibold text-white">{fmtMoney(tx.totalAmount)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        )}
      </main>

      {tradeModalState && (
        <TradeModal
          stock={tradeModalState.stock}
          defaultType={tradeModalState.defaultType}
          cashBalance={user.cashBalance}
          ownedQty={ownedQuantityMap[tradeModalState.stock.symbol] || 0}
          onClose={() => setTradeModalState(null)}
          onSubmit={handleExecuteTrade}
        />
      )}
    </div>
  );
}
