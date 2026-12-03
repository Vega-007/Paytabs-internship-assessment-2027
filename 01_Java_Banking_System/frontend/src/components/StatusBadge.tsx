import React from 'react';
import { ArrowDownLeft, ArrowUpRight, CheckCircle2, ShieldAlert, XCircle } from 'lucide-react';

export const TransactionStatusBadge: React.FC<{ status: string }> = ({ status }) => {
  const isSuccess = status?.toUpperCase() === 'SUCCESS';
  return (
    <span
      className={`inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-xs font-medium border ${
        isSuccess
          ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
          : 'bg-rose-50 text-rose-700 border-rose-200'
      }`}
    >
      {isSuccess ? <CheckCircle2 className="h-3.5 w-3.5" /> : <XCircle className="h-3.5 w-3.5" />}
      {status}
    </span>
  );
};

export const TransactionTypeBadge: React.FC<{ type: string }> = ({ type }) => {
  const isTopup = type?.toLowerCase() === 'topup';
  return (
    <span
      className={`inline-flex items-center gap-1 px-2.5 py-0.5 rounded-md text-xs font-medium border ${
        isTopup
          ? 'bg-blue-50 text-blue-700 border-blue-200'
          : 'bg-amber-50 text-amber-800 border-amber-200'
      }`}
    >
      {isTopup ? <ArrowDownLeft className="h-3.5 w-3.5" /> : <ArrowUpRight className="h-3.5 w-3.5" />}
      {isTopup ? 'Top-Up' : 'Withdraw'}
    </span>
  );
};

export const CardStatusBadge: React.FC<{ status: string }> = ({ status }) => {
  const isActive = status?.toUpperCase() === 'ACTIVE';
  return (
    <span
      className={`inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-xs font-medium border ${
        isActive
          ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
          : 'bg-rose-50 text-rose-700 border-rose-200'
      }`}
    >
      {isActive ? <CheckCircle2 className="h-3.5 w-3.5" /> : <ShieldAlert className="h-3.5 w-3.5" />}
      {status}
    </span>
  );
};
