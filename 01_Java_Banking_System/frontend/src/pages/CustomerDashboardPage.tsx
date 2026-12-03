import React, { useCallback, useEffect, useState } from 'react';
import {
  AlertCircle,
  CreditCard,
  Eye,
  History,
  LayoutDashboard,
  Loader2,
  PlusCircle,
  RefreshCw,
  User as UserIcon,
  Wallet,
} from 'lucide-react';
import { DashboardLayout, type NavItem } from '../layouts/DashboardLayout';
import {
  CardStatusBadge,
  TransactionStatusBadge,
  TransactionTypeBadge,
} from '../components/StatusBadge';
import { TransactionDetailModal } from '../components/TransactionDetailModal';
import { TopUpModal } from '../components/TopUpModal';
import { customerApi } from '../services/api';
import type { CustomerBalance, TransactionView, UserProfile } from '../types/banking';
import { extractErrorMessage, formatCurrency, formatTimestamp } from '../utils/formatters';

export const CustomerDashboardPage: React.FC = () => {
  const [activeNav, setActiveNav] = useState<'overview' | 'transactions' | 'profile'>('overview');
  const [balanceData, setBalanceData] = useState<CustomerBalance | null>(null);
  const [transactions, setTransactions] = useState<TransactionView[]>([]);
  const [profile, setProfile] = useState<UserProfile | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [selectedTx, setSelectedTx] = useState<TransactionView | null>(null);
  const [topUpOpen, setTopUpOpen] = useState(false);

  const navItems: NavItem[] = [
    { id: 'overview', label: 'Account Overview', icon: <LayoutDashboard className="h-4 w-4" /> },
    { id: 'transactions', label: 'Transaction History', icon: <History className="h-4 w-4" /> },
    { id: 'profile', label: 'My Profile', icon: <UserIcon className="h-4 w-4" /> },
  ];

  const loadCustomerData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [bal, txs, prof] = await Promise.all([
        customerApi.getBalance(),
        customerApi.getTransactions(),
        customerApi.getProfile(),
      ]);
      setBalanceData(bal);
      setTransactions(txs);
      setProfile(prof);
    } catch (err) {
      setError(extractErrorMessage(err, 'Failed to load account details.'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadCustomerData();
  }, [loadCustomerData]);

  return (
    <DashboardLayout
      title={`Welcome back, ${balanceData?.cardHolder ?? profile?.fullName ?? 'Customer'}`}
      subtitle="Manage your card balance, initiate top-ups, and track transactions"
      navItems={navItems}
      activeNav={activeNav}
      onSelectNav={(id) => setActiveNav(id as 'overview' | 'transactions' | 'profile')}
      headerAction={
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={() => void loadCustomerData()}
            disabled={loading}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-slate-300 bg-white text-xs font-medium text-slate-700 hover:bg-slate-50 transition disabled:opacity-60"
          >
            <RefreshCw className={`h-3.5 w-3.5 ${loading ? 'animate-spin' : ''}`} />
            Refresh
          </button>
          <button
            type="button"
            onClick={() => setTopUpOpen(true)}
            disabled={!balanceData}
            className="inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-lg bg-blue-600 text-xs font-medium text-white hover:bg-blue-700 transition disabled:opacity-50"
          >
            <PlusCircle className="h-3.5 w-3.5" />
            Top Up
          </button>
        </div>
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
            onClick={() => void loadCustomerData()}
            className="text-xs font-medium underline hover:no-underline"
          >
            Retry
          </button>
        </div>
      )}

      {loading && !balanceData ? (
        <div className="py-20 flex flex-col items-center justify-center text-slate-500 gap-3">
          <Loader2 className="h-6 w-6 animate-spin text-blue-600" />
          <p className="text-sm">Loading your banking account...</p>
        </div>
      ) : (
        <div className="space-y-6">
          {activeNav === 'overview' && balanceData && (
            <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
              <div className="lg:col-span-2 bg-white rounded-xl border border-slate-200 p-6 shadow-2xs flex flex-col justify-between gap-6">
                <div className="flex items-start justify-between gap-4">
                  <div>
                    <div className="flex items-center gap-2 text-xs font-medium uppercase tracking-wider text-slate-500">
                      <Wallet className="h-4 w-4 text-blue-600" />
                      Available Balance
                    </div>
                    <p className="text-3xl sm:text-4xl font-bold text-slate-900 mt-2">
                      {formatCurrency(balanceData.balance)}
                    </p>
                  </div>
                  <CardStatusBadge status={balanceData.status} />
                </div>

                <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 pt-4 border-t border-slate-100">
                  <div className="flex items-center gap-3">
                    <div className="h-10 w-10 rounded-lg bg-slate-100 flex items-center justify-center">
                      <CreditCard className="h-5 w-5 text-slate-700" />
                    </div>
                    <div>
                      <p className="text-xs text-slate-500">Linked Card Number</p>
                      <p className="font-mono text-sm font-semibold text-slate-900">
                        {balanceData.maskedCardNumber}
                      </p>
                    </div>
                  </div>

                  <button
                    type="button"
                    onClick={() => setTopUpOpen(true)}
                    className="inline-flex items-center justify-center gap-2 px-4 py-2.5 rounded-lg bg-blue-600 text-sm font-medium text-white hover:bg-blue-700 transition"
                  >
                    <PlusCircle className="h-4 w-4" />
                    Top Up Card
                  </button>
                </div>
              </div>

              <div className="bg-slate-900 text-white rounded-xl p-6 shadow-sm flex flex-col justify-between">
                <div className="flex items-center justify-between">
                  <span className="text-xs font-semibold uppercase tracking-widest text-slate-400">
                    PayTabs Virtual Card
                  </span>
                  <span className="text-xs font-semibold px-2 py-0.5 rounded bg-slate-800 text-slate-200">
                    VISA
                  </span>
                </div>
                <div className="my-6">
                  <p className="font-mono text-lg tracking-wider text-white">
                    {balanceData.maskedCardNumber}
                  </p>
                </div>
                <div className="flex items-end justify-between">
                  <div>
                    <p className="text-[10px] uppercase tracking-wider text-slate-400">Card Holder</p>
                    <p className="text-sm font-medium text-white mt-0.5">{balanceData.cardHolder}</p>
                  </div>
                  <div className="text-right">
                    <p className="text-[10px] uppercase tracking-wider text-slate-400">Status</p>
                    <p className="text-xs font-semibold text-emerald-400 mt-0.5">
                      {balanceData.status}
                    </p>
                  </div>
                </div>
              </div>
            </div>
          )}

          {activeNav === 'profile' && profile && (
            <div className="bg-white rounded-xl border border-slate-200 p-6 shadow-2xs max-w-2xl">
              <h2 className="text-base font-semibold text-slate-900 mb-4">Customer Profile</h2>
              <dl className="grid grid-cols-1 sm:grid-cols-2 gap-5 text-sm">
                <div>
                  <dt className="text-xs font-medium text-slate-500">Full Name</dt>
                  <dd className="mt-1 font-medium text-slate-900">{profile.fullName}</dd>
                </div>
                <div>
                  <dt className="text-xs font-medium text-slate-500">Email / Username</dt>
                  <dd className="mt-1 font-medium text-slate-900">{profile.username}</dd>
                </div>
                <div>
                  <dt className="text-xs font-medium text-slate-500">Account Role</dt>
                  <dd className="mt-1 font-mono text-xs text-slate-800">{profile.role}</dd>
                </div>
                <div>
                  <dt className="text-xs font-medium text-slate-500">Masked Card Number</dt>
                  <dd className="mt-1 font-mono text-slate-900">{profile.maskedCardNumber}</dd>
                </div>
                <div>
                  <dt className="text-xs font-medium text-slate-500">Card Status</dt>
                  <dd className="mt-1">
                    <CardStatusBadge status={profile.cardStatus ?? 'UNKNOWN'} />
                  </dd>
                </div>
              </dl>
            </div>
          )}

          {(activeNav === 'overview' || activeNav === 'transactions') && (
            <div className="bg-white rounded-xl border border-slate-200 shadow-2xs overflow-hidden">
              <div className="px-6 py-4 border-b border-slate-200 flex items-center justify-between">
                <div>
                  <h2 className="text-base font-semibold text-slate-900">
                    {activeNav === 'overview' ? 'Recent Transactions' : 'My Transaction History'}
                  </h2>
                  <p className="text-xs text-slate-500 mt-0.5">
                    Showing activity exclusively for your authenticated card
                  </p>
                </div>
                {activeNav === 'overview' && transactions.length > 5 && (
                  <button
                    type="button"
                    onClick={() => setActiveNav('transactions')}
                    className="text-xs font-medium text-blue-600 hover:text-blue-700"
                  >
                    View all ({transactions.length}) →
                  </button>
                )}
              </div>

              {transactions.length === 0 ? (
                <div className="py-12 text-center text-sm text-slate-500">
                  No transactions found for your card yet.
                </div>
              ) : (
                <div className="overflow-x-auto">
                  <table className="w-full text-left border-collapse">
                    <thead>
                      <tr className="bg-slate-50 border-b border-slate-200 text-[11px] font-semibold uppercase tracking-wider text-slate-500">
                        <th className="py-3 px-4">Transaction ID</th>
                        <th className="py-3 px-4">Type</th>
                        <th className="py-3 px-4">Amount</th>
                        <th className="py-3 px-4">Status</th>
                        <th className="py-3 px-4">Message</th>
                        <th className="py-3 px-4">Timestamp</th>
                        <th className="py-3 px-4 text-right">Details</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-100 text-sm">
                      {(activeNav === 'overview' ? transactions.slice(0, 5) : transactions).map((tx) => (
                        <tr key={tx.transactionId} className="hover:bg-slate-50/80 transition">
                          <td className="py-3 px-4 font-mono text-xs font-medium text-slate-900">
                            {tx.transactionId}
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
                          <td className="py-3 px-4 text-xs text-slate-600 max-w-xs truncate">
                            {tx.message}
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
          )}
        </div>
      )}

      {balanceData && (
        <TopUpModal
          isOpen={topUpOpen}
          maskedCardNumber={balanceData.maskedCardNumber}
          currentBalance={balanceData.balance}
          cardStatus={balanceData.status}
          onClose={() => setTopUpOpen(false)}
          onCompleted={loadCustomerData}
        />
      )}

      <TransactionDetailModal transaction={selectedTx} onClose={() => setSelectedTx(null)} />
    </DashboardLayout>
  );
};
