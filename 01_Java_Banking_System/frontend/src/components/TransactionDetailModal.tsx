import React from 'react';
import { CreditCard, FileText, Hash, X } from 'lucide-react';
import type { TransactionView } from '../types/banking';
import { formatCurrency, formatTimestamp } from '../utils/formatters';
import { TransactionStatusBadge, TransactionTypeBadge } from './StatusBadge';

interface TransactionDetailModalProps {
  transaction: TransactionView | null;
  onClose: () => void;
}

export const TransactionDetailModal: React.FC<TransactionDetailModalProps> = ({
  transaction,
  onClose,
}) => {
  if (!transaction) return null;

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 backdrop-blur-xs p-4"
      role="dialog"
      aria-modal="true"
      aria-labelledby="tx-detail-title"
    >
      <div className="bg-white rounded-xl border border-slate-200 shadow-xl w-full max-w-lg overflow-hidden">
        <div className="flex items-center justify-between px-6 py-4 border-b border-slate-200 bg-slate-50">
          <div className="flex items-center gap-2.5">
            <FileText className="h-5 w-5 text-blue-600" />
            <h2 id="tx-detail-title" className="text-base font-semibold text-slate-900">
              Transaction Details
            </h2>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="p-1.5 rounded-lg text-slate-400 hover:text-slate-600 hover:bg-slate-200/60 transition"
            aria-label="Close transaction details"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <div className="p-6 space-y-5">
          <div className="flex items-center justify-between bg-slate-50 border border-slate-200 rounded-lg p-4">
            <div>
              <p className="text-xs font-medium uppercase tracking-wider text-slate-500">Amount</p>
              <p className="text-2xl font-bold text-slate-900 mt-0.5">
                {formatCurrency(transaction.amount)}
              </p>
            </div>
            <div className="flex flex-col items-end gap-1.5">
              <TransactionStatusBadge status={transaction.status} />
              <TransactionTypeBadge type={transaction.type} />
            </div>
          </div>

          <dl className="grid grid-cols-1 sm:grid-cols-2 gap-4 text-sm">
            <div>
              <dt className="text-xs font-medium text-slate-500 flex items-center gap-1">
                <Hash className="h-3.5 w-3.5" /> Transaction ID
              </dt>
              <dd className="mt-1 font-mono text-slate-900 font-medium">{transaction.transactionId}</dd>
            </div>
            <div>
              <dt className="text-xs font-medium text-slate-500 flex items-center gap-1">
                <CreditCard className="h-3.5 w-3.5" /> Card Number
              </dt>
              <dd className="mt-1 font-mono text-slate-900">{transaction.maskedCardNumber}</dd>
            </div>
            <div>
              <dt className="text-xs font-medium text-slate-500">Response Code</dt>
              <dd className="mt-1 font-mono text-slate-900 font-medium">{transaction.responseCode}</dd>
            </div>
            <div>
              <dt className="text-xs font-medium text-slate-500">Timestamp</dt>
              <dd className="mt-1 text-slate-900">{formatTimestamp(transaction.timestamp)}</dd>
            </div>
            <div className="sm:col-span-2">
              <dt className="text-xs font-medium text-slate-500">Processor Message</dt>
              <dd className="mt-1 text-slate-800 bg-slate-50 border border-slate-200 rounded-md px-3 py-2">
                {transaction.message}
              </dd>
            </div>
          </dl>
        </div>

        <div className="px-6 py-3.5 bg-slate-50 border-t border-slate-200 flex justify-end">
          <button
            type="button"
            onClick={onClose}
            className="px-4 py-2 text-sm font-medium text-slate-700 bg-white border border-slate-300 rounded-lg hover:bg-slate-50 transition"
          >
            Close
          </button>
        </div>
      </div>
    </div>
  );
};
