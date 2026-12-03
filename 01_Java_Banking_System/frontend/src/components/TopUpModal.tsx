import React, { useState } from 'react';
import {
  AlertCircle,
  ArrowUpRight,
  CheckCircle2,
  CreditCard,
  Eye,
  EyeOff,
  Loader2,
  Lock,
  ShieldCheck,
  X,
} from 'lucide-react';
import { customerApi } from '../services/api';
import type { TransactionResponse } from '../types/banking';
import { formatCurrency } from '../utils/formatters';

interface TopUpModalProps {
  isOpen: boolean;
  maskedCardNumber: string;
  currentBalance: number;
  cardStatus: string;
  onClose: () => void;
  onCompleted: () => Promise<void> | void;
}

export const TopUpModal: React.FC<TopUpModalProps> = ({
  isOpen,
  maskedCardNumber,
  currentBalance,
  cardStatus,
  onClose,
  onCompleted,
}) => {
  const [amount, setAmount] = useState('');
  const [pin, setPin] = useState('');
  const [showPin, setShowPin] = useState(false);
  const [step, setStep] = useState<'form' | 'confirm' | 'result'>('form');
  const [validationError, setValidationError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [backendResult, setBackendResult] = useState<TransactionResponse | null>(null);

  if (!isOpen) return null;

  const resetAndClose = () => {
    if (submitting) return;
    setAmount('');
    setPin('');
    setShowPin(false);
    setStep('form');
    setValidationError(null);
    setBackendResult(null);
    onClose();
  };

  const parsedAmount = Number(amount);

  const handleReview = (e: React.FormEvent) => {
    e.preventDefault();
    setValidationError(null);

    if (!amount.trim() || Number.isNaN(parsedAmount) || parsedAmount <= 0) {
      setValidationError('Please enter a valid positive top-up amount.');
      return;
    }
    if (!/^\d{4,6}$/.test(pin.trim())) {
      setValidationError('Please enter your 4 to 6 digit numeric PIN.');
      return;
    }
    setStep('confirm');
  };

  const handleConfirmSubmit = async () => {
    if (submitting) return;
    setSubmitting(true);
    setValidationError(null);

    try {
      const response = await customerApi.topUp({
        amount: Number(parsedAmount.toFixed(2)),
        pin: pin.trim(),
        cardNumber: maskedCardNumber,
      });
      setBackendResult(response);
      setStep('result');
      await onCompleted();
    } catch (err: unknown) {
      let failedPayload: TransactionResponse = {
        status: 'FAILED',
        respCode: 'REQUEST_FAILED',
        message: 'Unable to complete top-up transaction.',
      };
      if (typeof err === 'object' && err !== null && 'response' in err) {
        const data = (err as { response?: { data?: TransactionResponse } }).response?.data;
        if (data && data.message) {
          failedPayload = data;
        }
      }
      setBackendResult(failedPayload);
      setStep('result');
      await onCompleted();
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 backdrop-blur-xs p-4"
      role="dialog"
      aria-modal="true"
      aria-labelledby="topup-modal-title"
    >
      <div className="bg-white rounded-xl border border-slate-200 shadow-xl w-full max-w-md overflow-hidden">
        <div className="flex items-center justify-between px-6 py-4 border-b border-slate-200 bg-slate-50">
          <div className="flex items-center gap-2.5">
            <ArrowUpRight className="h-5 w-5 text-blue-600" />
            <h2 id="topup-modal-title" className="text-base font-semibold text-slate-900">
              Top Up Account
            </h2>
          </div>
          <button
            type="button"
            onClick={resetAndClose}
            disabled={submitting}
            className="p-1.5 rounded-lg text-slate-400 hover:text-slate-600 hover:bg-slate-200/60 transition disabled:opacity-50"
            aria-label="Close top-up modal"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <div className="p-6">
          {cardStatus === 'BLOCKED' && step === 'form' && (
            <div className="mb-4 flex items-start gap-2.5 rounded-lg border border-amber-200 bg-amber-50 p-3 text-xs text-amber-800">
              <AlertCircle className="h-4 w-4 shrink-0 mt-0.5" />
              <span>
                Your card is currently <strong>BLOCKED</strong>. Transactions submitted to the processor will be declined.
              </span>
            </div>
          )}

          {step === 'form' && (
            <form onSubmit={handleReview} className="space-y-4">
              <div>
                <label className="block text-xs font-medium text-slate-600 mb-1.5">
                  Target Card (Account Owner Only)
                </label>
                <div className="flex items-center justify-between px-3.5 py-2.5 rounded-lg border border-slate-200 bg-slate-50 text-sm">
                  <span className="flex items-center gap-2 font-mono text-slate-800">
                    <CreditCard className="h-4 w-4 text-slate-500" />
                    {maskedCardNumber}
                  </span>
                  <span className="text-xs text-slate-500">
                    Bal: {formatCurrency(currentBalance)}
                  </span>
                </div>
              </div>

              <div>
                <label htmlFor="topup-amount" className="block text-xs font-medium text-slate-700 mb-1.5">
                  Top-Up Amount (USD)
                </label>
                <input
                  id="topup-amount"
                  type="number"
                  step="0.01"
                  min="0.01"
                  placeholder="e.g. 250.00"
                  value={amount}
                  onChange={(e) => setAmount(e.target.value)}
                  className="w-full rounded-lg border border-slate-300 px-3.5 py-2.5 text-sm text-slate-900 focus:border-blue-600 focus:ring-2 focus:ring-blue-600/20 outline-none"
                  required
                />
              </div>

              <div>
                <label htmlFor="topup-pin" className="block text-xs font-medium text-slate-700 mb-1.5">
                  Card PIN
                </label>
                <div className="relative">
                  <Lock className="h-4 w-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
                  <input
                    id="topup-pin"
                    type={showPin ? 'text' : 'password'}
                    inputMode="numeric"
                    maxLength={6}
                    placeholder="Enter card PIN"
                    value={pin}
                    onChange={(e) => setPin(e.target.value)}
                    className="w-full rounded-lg border border-slate-300 pl-10 pr-10 py-2.5 text-sm text-slate-900 focus:border-blue-600 focus:ring-2 focus:ring-blue-600/20 outline-none"
                    required
                  />
                  <button
                    type="button"
                    onClick={() => setShowPin((prev) => !prev)}
                    className="absolute right-3 top-1/2 -translate-y-1/2 text-slate-400 hover:text-slate-600"
                    aria-label={showPin ? 'Hide PIN' : 'Show PIN'}
                  >
                    {showPin ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
                  </button>
                </div>
              </div>

              {validationError && (
                <div className="flex items-start gap-2 rounded-lg border border-rose-200 bg-rose-50 px-3 py-2.5 text-xs text-rose-700">
                  <AlertCircle className="h-4 w-4 shrink-0 mt-0.5" />
                  <span>{validationError}</span>
                </div>
              )}

              <div className="flex items-center justify-end gap-2.5 pt-2">
                <button
                  type="button"
                  onClick={resetAndClose}
                  className="px-4 py-2 text-sm font-medium text-slate-700 bg-white border border-slate-300 rounded-lg hover:bg-slate-50 transition"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="px-4 py-2 text-sm font-medium text-white bg-blue-600 rounded-lg hover:bg-blue-700 transition"
                >
                  Review Top-Up
                </button>
              </div>
            </form>
          )}

          {step === 'confirm' && (
            <div className="space-y-4">
              <div className="rounded-lg border border-blue-200 bg-blue-50/70 p-4 space-y-2.5">
                <div className="flex items-center gap-2 text-blue-900 font-medium text-sm">
                  <ShieldCheck className="h-4 w-4 text-blue-600" />
                  Confirm Transaction Details
                </div>
                <div className="flex justify-between text-sm">
                  <span className="text-slate-600">Card</span>
                  <span className="font-mono text-slate-900">{maskedCardNumber}</span>
                </div>
                <div className="flex justify-between text-sm">
                  <span className="text-slate-600">Transaction Type</span>
                  <span className="font-medium text-slate-900">Top-Up</span>
                </div>
                <div className="flex justify-between text-sm">
                  <span className="text-slate-600">Top-Up Amount</span>
                  <span className="font-semibold text-slate-900">{formatCurrency(parsedAmount)}</span>
                </div>
                <div className="flex justify-between text-sm border-t border-blue-200/70 pt-2">
                  <span className="text-slate-600">Projected Balance</span>
                  <span className="font-semibold text-emerald-700">
                    {formatCurrency(currentBalance + parsedAmount)}
                  </span>
                </div>
              </div>

              <p className="text-xs text-slate-500">
                This request will be validated by the Transaction Router (System 1) and processed over HTTP by the Card Processor (System 2).
              </p>

              <div className="flex items-center justify-end gap-2.5 pt-2">
                <button
                  type="button"
                  disabled={submitting}
                  onClick={() => setStep('form')}
                  className="px-4 py-2 text-sm font-medium text-slate-700 bg-white border border-slate-300 rounded-lg hover:bg-slate-50 transition disabled:opacity-50"
                >
                  Back
                </button>
                <button
                  type="button"
                  disabled={submitting}
                  onClick={handleConfirmSubmit}
                  className="inline-flex items-center gap-2 px-4 py-2 text-sm font-medium text-white bg-blue-600 rounded-lg hover:bg-blue-700 transition disabled:opacity-60"
                >
                  {submitting ? (
                    <>
                      <Loader2 className="h-4 w-4 animate-spin" />
                      Processing...
                    </>
                  ) : (
                    'Confirm & Submit'
                  )}
                </button>
              </div>
            </div>
          )}

          {step === 'result' && backendResult && (
            <div className="space-y-4">
              <div
                className={`rounded-lg border p-4 ${
                  backendResult.status === 'SUCCESS'
                    ? 'border-emerald-200 bg-emerald-50'
                    : 'border-rose-200 bg-rose-50'
                }`}
              >
                <div className="flex items-start gap-3">
                  {backendResult.status === 'SUCCESS' ? (
                    <CheckCircle2 className="h-5 w-5 text-emerald-600 shrink-0 mt-0.5" />
                  ) : (
                    <AlertCircle className="h-5 w-5 text-rose-600 shrink-0 mt-0.5" />
                  )}
                  <div className="space-y-1 text-sm">
                    <p
                      className={`font-semibold ${
                        backendResult.status === 'SUCCESS' ? 'text-emerald-900' : 'text-rose-900'
                      }`}
                    >
                      {backendResult.status === 'SUCCESS' ? 'Top-Up Successful' : 'Transaction Declined'}
                    </p>
                    <p
                      className={
                        backendResult.status === 'SUCCESS' ? 'text-emerald-800' : 'text-rose-800'
                      }
                    >
                      {backendResult.message}
                    </p>
                    <p className="text-xs font-mono text-slate-600">
                      Response Code: {backendResult.respCode}
                      {backendResult.transactionId ? ` • ID: ${backendResult.transactionId}` : ''}
                    </p>
                    {backendResult.balance !== undefined && backendResult.balance !== null && (
                      <p className="text-sm font-semibold text-emerald-900 pt-1">
                        Updated Balance: {formatCurrency(backendResult.balance)}
                      </p>
                    )}
                  </div>
                </div>
              </div>

              <div className="flex justify-end">
                <button
                  type="button"
                  onClick={resetAndClose}
                  className="px-4 py-2 text-sm font-medium text-white bg-slate-900 rounded-lg hover:bg-slate-800 transition"
                >
                  Done
                </button>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
