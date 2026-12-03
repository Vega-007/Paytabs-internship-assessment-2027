import React, { useCallback, useEffect, useState } from 'react';
import {
  Activity,
  AlertCircle,
  CheckCircle2,
  DollarSign,
  Eye,
  Filter,
  LayoutDashboard,
  ListOrdered,
  Loader2,
  RefreshCw,
  Search,
  XCircle,
} from 'lucide-react';
import { DashboardLayout, type NavItem } from '../layouts/DashboardLayout';
import { TransactionStatusBadge, TransactionTypeBadge } from '../components/StatusBadge';
import { TransactionDetailModal } from '../components/TransactionDetailModal';
import { adminApi } from '../services/api';
import type { AdminDashboardData, TransactionView } from '../types/banking';
import { extractErrorMessage, formatCurrency, formatTimestamp } from '../utils/formatters';

export const AdminDashboardPage: React.FC = () => {
  const [activeNav, setActiveNav] = useState<'overview' | 'transactions'>('overview');
  const [dashboard, setDashboard] = useState<AdminDashboardData | null>(null);
  const [transactions, setTransactions] = useState<TransactionView[]>([]);
  const [loading, setLoading] = useState(true);
  const [tableLoading, setTableLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [cardSearch, setCardSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [typeFilter, setTypeFilter] = useState('all');
  const [selectedTx, setSelectedTx] = useState<TransactionView | null>(null);

  const navItems: NavItem[] = [
    { id: 'overview', label: 'Overview', icon: <LayoutDashboard className="h-4 w-4" /> },
    { id: 'transactions', label: 'Transactions', icon: <ListOrdered className="h-4 w-4" /> },
  ];

  const loadDashboard = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [summary, txList] = await Promise.all([
        adminApi.getDashboard(),
        adminApi.getTransactions(),
      ]);
      setDashboard(summary);
      setTransactions(txList);
    } catch (err) {
      setError(extractErrorMessage(err, 'Failed to load admin dashboard data.'));
    } finally {
      setLoading(false);
    }
  }, []);

  const fetchFilteredTransactions = useCallback(
    async (card: string, status: string, type: string) => {
      setTableLoading(true);
      setError(null);
      try {
        const list = await adminApi.getTransactions({
          cardNumber: card.trim() || undefined,
          status: status === 'ALL' ? undefined : status,
          type: type === 'all' ? undefined : type,
        });
        setTransactions(list);
      } catch (err) {
        setError(extractErrorMessage(err, 'Failed to filter transactions.'));
      } finally {
        setTableLoading(false);
      }
    },
    []
  );

  useEffect(() => {
    void loadDashboard();
  }, [loadDashboard]);

  const handleApplyFilters = (e: React.FormEvent) => {
    e.preventDefault();
    void fetchFilteredTransactions(cardSearch, statusFilter, typeFilter);
  };

  const handleResetFilters = () => {
    setCardSearch('');
    setStatusFilter('ALL');
    setTypeFilter('all');
    void fetchFilteredTransactions('', 'ALL', 'all');
  };

  const successCount = dashboard?.statusBreakdown?.SUCCESS ?? 0;
  const failedCount = dashboard?.statusBreakdown?.FAILED ?? 0;
  const totalCount = dashboard?.totalTransactions ?? 0;
  const withdrawCount = dashboard?.typeBreakdown?.withdraw ?? 0;
  const topupCount = dashboard?.typeBreakdown?.topup ?? 0;

  return (
    <DashboardLayout
      title="Super Admin Console"
      subtitle="Real-time transaction monitoring across System 1 & System 2"
      navItems={navItems}
      activeNav={activeNav}
      onSelectNav={(id) => setActiveNav(id as 'overview' | 'transactions')}
      headerAction={
        <button
          type="button"
          onClick={() => void loadDashboard()}
          disabled={loading}
          className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-slate-300 bg-white text-xs font-medium text-slate-700 hover:bg-slate-50 transition disabled:opacity-60"
        >
          <RefreshCw className={`h-3.5 w-3.5 ${loading ? 'animate-spin' : ''}`} />
          Refresh
        </button>
      }
    >
      {error && (
        <div className="mb-6 flex items-center justify-between gap-3 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-800">
          <div className="flex items-center gap-2.5">
            <AlertCircle className="h-4 w-4 shrink-0" />
            <span>{error}</span>
          </div>
          <button
            type="button"
            onClick={() => void loadDashboard()}
            className="text-xs font-medium underline hover:no-underline"
          >
            Retry
          </button>
        </div>
      )}

      {loading && !dashboard ? (
        <div className="py-20 flex flex-col items-center justify-center text-slate-500 gap-3">
          <Loader2 className="h-6 w-6 animate-spin text-blue-600" />
          <p className="text-sm">Loading transaction telemetry...</p>
        </div>
      ) : (
        <div className="space-y-6">
          {activeNav === 'overview' && dashboard && (
            <>
              <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-4">
                <div className="bg-white rounded-xl border border-slate-200 p-5 shadow-2xs">
                  <div className="flex items-center justify-between">
                    <span className="text-xs font-medium text-slate-500">Total Transactions</span>
                    <Activity className="h-4 w-4 text-blue-600" />
                  </div>
                  <p className="text-2xl font-bold text-slate-900 mt-2">
                    {dashboard.totalTransactions}
                  </p>
                  <p className="text-xs text-slate-500 mt-1">All routed & processed attempts</p>
                </div>

                <div className="bg-white rounded-xl border border-slate-200 p-5 shadow-2xs">
                  <div className="flex items-center justify-between">
                    <span className="text-xs font-medium text-slate-500">Successful</span>
                    <CheckCircle2 className="h-4 w-4 text-emerald-600" />
                  </div>
                  <p className="text-2xl font-bold text-emerald-700 mt-2">
                    {dashboard.successfulTransactions}
                  </p>
                  <p className="text-xs text-slate-500 mt-1">
                    {dashboard.successRate.toFixed(1)}% approval rate
                  </p>
                </div>

                <div className="bg-white rounded-xl border border-slate-200 p-5 shadow-2xs">
                  <div className="flex items-center justify-between">
                    <span className="text-xs font-medium text-slate-500">Failed / Declined</span>
                    <XCircle className="h-4 w-4 text-rose-600" />
                  </div>
                  <p className="text-2xl font-bold text-rose-700 mt-2">
                    {dashboard.failedTransactions}
                  </p>
                  <p className="text-xs text-slate-500 mt-1">PIN, balance, blocked & range rules</p>
                </div>

                <div className="bg-white rounded-xl border border-slate-200 p-5 shadow-2xs">
                  <div className="flex items-center justify-between">
                    <span className="text-xs font-medium text-slate-500">Total Successful Value</span>
                    <DollarSign className="h-4 w-4 text-blue-600" />
                  </div>
                  <p className="text-2xl font-bold text-slate-900 mt-2">
                    {formatCurrency(dashboard.totalSuccessfulAmount)}
                  </p>
                  <p className="text-xs text-slate-500 mt-1">
                    Top-up {formatCurrency(dashboard.totalTopupAmount)} • Withdraw{' '}
                    {formatCurrency(dashboard.totalWithdrawAmount)}
                  </p>
                </div>
              </div>

              <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
                <div className="bg-white rounded-xl border border-slate-200 p-5 shadow-2xs space-y-5">
                  <div>
                    <h2 className="text-sm font-semibold text-slate-900">Transaction Distribution</h2>
                    <p className="text-xs text-slate-500 mt-0.5">Derived from live System 2 ledger</p>
                  </div>

                  <div className="space-y-3">
                    <div>
                      <div className="flex justify-between text-xs mb-1">
                        <span className="text-slate-600 font-medium">Success ({successCount})</span>
                        <span className="text-slate-500">
                          {totalCount ? Math.round((successCount / totalCount) * 100) : 0}%
                        </span>
                      </div>
                      <div className="h-2 rounded-full bg-slate-100 overflow-hidden">
                        <div
                          className="h-full bg-emerald-500 rounded-full"
                          style={{
                            width: `${totalCount ? (successCount / totalCount) * 100 : 0}%`,
                          }}
                        />
                      </div>
                    </div>

                    <div>
                      <div className="flex justify-between text-xs mb-1">
                        <span className="text-slate-600 font-medium">Failed ({failedCount})</span>
                        <span className="text-slate-500">
                          {totalCount ? Math.round((failedCount / totalCount) * 100) : 0}%
                        </span>
                      </div>
                      <div className="h-2 rounded-full bg-slate-100 overflow-hidden">
                        <div
                          className="h-full bg-rose-500 rounded-full"
                          style={{
                            width: `${totalCount ? (failedCount / totalCount) * 100 : 0}%`,
                          }}
                        />
                      </div>
                    </div>

                    <div className="pt-3 border-t border-slate-100 space-y-3">
                      <div>
                        <div className="flex justify-between text-xs mb-1">
                          <span className="text-slate-600 font-medium">Top-Up ({topupCount})</span>
                          <span className="text-slate-500">
                            {totalCount ? Math.round((topupCount / totalCount) * 100) : 0}%
                          </span>
                        </div>
                        <div className="h-2 rounded-full bg-slate-100 overflow-hidden">
                          <div
                            className="h-full bg-blue-600 rounded-full"
                            style={{
                              width: `${totalCount ? (topupCount / totalCount) * 100 : 0}%`,
                            }}
                          />
                        </div>
                      </div>

                      <div>
                        <div className="flex justify-between text-xs mb-1">
                          <span className="text-slate-600 font-medium">Withdraw ({withdrawCount})</span>
                          <span className="text-slate-500">
                            {totalCount ? Math.round((withdrawCount / totalCount) * 100) : 0}%
                          </span>
                        </div>
                        <div className="h-2 rounded-full bg-slate-100 overflow-hidden">
                          <div
                            className="h-full bg-amber-500 rounded-full"
                            style={{
                              width: `${totalCount ? (withdrawCount / totalCount) * 100 : 0}%`,
                            }}
                          />
                        </div>
                      </div>
                    </div>
                  </div>
                </div>

                <div className="lg:col-span-2 bg-white rounded-xl border border-slate-200 p-5 shadow-2xs">
                  <div className="flex items-center justify-between mb-4">
                    <div>
                      <h2 className="text-sm font-semibold text-slate-900">Recent Activity</h2>
                      <p className="text-xs text-slate-500">Latest 6 transactions processed</p>
                    </div>
                    <button
                      type="button"
                      onClick={() => setActiveNav('transactions')}
                      className="text-xs font-medium text-blue-600 hover:text-blue-700"
                    >
                      View all →
                    </button>
                  </div>

                  {dashboard.recentTransactions.length === 0 ? (
                    <p className="text-sm text-slate-500 py-8 text-center">No transactions recorded yet.</p>
                  ) : (
                    <div className="divide-y divide-slate-100">
                      {dashboard.recentTransactions.map((tx) => (
                        <div
                          key={tx.transactionId}
                          onClick={() => setSelectedTx(tx)}
                          className="py-3 flex items-center justify-between gap-4 hover:bg-slate-50 px-2 rounded-lg cursor-pointer transition"
                        >
                          <div className="min-w-0">
                            <div className="flex items-center gap-2">
                              <span className="font-mono text-xs font-medium text-slate-900">
                                {tx.maskedCardNumber}
                              </span>
                              <TransactionTypeBadge type={tx.type} />
                            </div>
                            <p className="text-xs text-slate-500 mt-0.5 truncate">
                              {tx.transactionId} • {tx.message}
                            </p>
                          </div>
                          <div className="flex items-center gap-3 shrink-0">
                            <div className="text-right">
                              <p className="text-sm font-semibold text-slate-900">
                                {formatCurrency(tx.amount)}
                              </p>
                              <p className="text-[11px] text-slate-400">Code {tx.responseCode}</p>
                            </div>
                            <TransactionStatusBadge status={tx.status} />
                          </div>
                        </div>
                      ))}
                    </div>
                  )}
                </div>
              </div>
            </>
          )}

          <div className="bg-white rounded-xl border border-slate-200 shadow-2xs overflow-hidden">
            <div className="p-5 border-b border-slate-200 flex flex-col lg:flex-row lg:items-center justify-between gap-4">
              <div>
                <h2 className="text-base font-semibold text-slate-900">All Customer Transactions</h2>
                <p className="text-xs text-slate-500 mt-0.5">
                  Search by card number and filter by status or transaction type
                </p>
              </div>

              <form onSubmit={handleApplyFilters} className="flex flex-wrap items-center gap-2.5">
                <div className="relative">
                  <Search className="h-4 w-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
                  <input
                    type="text"
                    placeholder="Search card number..."
                    value={cardSearch}
                    onChange={(e) => setCardSearch(e.target.value)}
                    className="pl-9 pr-3 py-1.5 text-sm rounded-lg border border-slate-300 focus:border-blue-600 focus:ring-2 focus:ring-blue-600/20 outline-none w-48"
                  />
                </div>

                <select
                  aria-label="Filter by status"
                  value={statusFilter}
                  onChange={(e) => {
                    const next = e.target.value;
                    setStatusFilter(next);
                    void fetchFilteredTransactions(cardSearch, next, typeFilter);
                  }}
                  className="px-3 py-1.5 text-sm rounded-lg border border-slate-300 bg-white focus:border-blue-600 outline-none"
                >
                  <option value="ALL">All Statuses</option>
                  <option value="SUCCESS">SUCCESS</option>
                  <option value="FAILED">FAILED</option>
                </select>

                <select
                  aria-label="Filter by type"
                  value={typeFilter}
                  onChange={(e) => {
                    const next = e.target.value;
                    setTypeFilter(next);
                    void fetchFilteredTransactions(cardSearch, statusFilter, next);
                  }}
                  className="px-3 py-1.5 text-sm rounded-lg border border-slate-300 bg-white focus:border-blue-600 outline-none"
                >
                  <option value="all">All Types</option>
                  <option value="topup">Top-Up</option>
                  <option value="withdraw">Withdraw</option>
                </select>

                <button
                  type="submit"
                  className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-slate-900 text-white text-xs font-medium hover:bg-slate-800 transition"
                >
                  <Filter className="h-3.5 w-3.5" />
                  Apply
                </button>

                {(cardSearch || statusFilter !== 'ALL' || typeFilter !== 'all') && (
                  <button
                    type="button"
                    onClick={handleResetFilters}
                    className="px-2.5 py-1.5 rounded-lg border border-slate-300 text-xs font-medium text-slate-600 hover:bg-slate-50"
                  >
                    Reset
                  </button>
                )}
              </form>
            </div>

            {tableLoading ? (
              <div className="py-12 flex items-center justify-center gap-2 text-sm text-slate-500">
                <Loader2 className="h-4 w-4 animate-spin text-blue-600" />
                <span>Filtering transactions...</span>
              </div>
            ) : transactions.length === 0 ? (
              <div className="py-12 text-center text-sm text-slate-500">
                No transactions match your current filters.
              </div>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-left border-collapse">
                  <thead>
                    <tr className="bg-slate-50 border-b border-slate-200 text-[11px] font-semibold uppercase tracking-wider text-slate-500">
                      <th className="py-3 px-4">Transaction ID</th>
                      <th className="py-3 px-4">Card Number</th>
                      <th className="py-3 px-4">Type</th>
                      <th className="py-3 px-4">Amount</th>
                      <th className="py-3 px-4">Status</th>
                      <th className="py-3 px-4">Code</th>
                      <th className="py-3 px-4">Timestamp</th>
                      <th className="py-3 px-4 text-right">Details</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100 text-sm">
                    {transactions.map((tx) => (
                      <tr key={tx.transactionId} className="hover:bg-slate-50/80 transition">
                        <td className="py-3 px-4 font-mono text-xs font-medium text-slate-900">
                          {tx.transactionId}
                        </td>
                        <td className="py-3 px-4 font-mono text-xs text-slate-700">
                          {tx.maskedCardNumber}
                        </td>
                        <td className="py-3 px-4">
                          <TransactionTypeBadge type={tx.type} />
                        </td>
                        <td className="py-3 px-4 font-semibold text-slate-900">
                          {formatCurrency(tx.amount)}
                        </td>
                        <td className="py-3 px-4">
                          <TransactionStatusBadge status={tx.status} />
                        </td>
                        <td className="py-3 px-4 font-mono text-xs text-slate-600">
                          {tx.responseCode}
                        </td>
                        <td className="py-3 px-4 text-xs text-slate-500 whitespace-nowrap">
                          {formatTimestamp(tx.timestamp)}
                        </td>
                        <td className="py-3 px-4 text-right">
                          <button
                            type="button"
                            onClick={() => setSelectedTx(tx)}
                            className="inline-flex items-center gap-1 px-2.5 py-1 rounded-md border border-slate-200 text-xs font-medium text-slate-700 hover:bg-slate-100 transition"
                          >
                            <Eye className="h-3.5 w-3.5" />
                            View
                          </button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </div>
      )}

      <TransactionDetailModal transaction={selectedTx} onClose={() => setSelectedTx(null)} />
    </DashboardLayout>
  );
};
