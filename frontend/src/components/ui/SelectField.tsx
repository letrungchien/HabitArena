"use client";

import { useId, type ReactNode, type SelectHTMLAttributes } from "react";

interface SelectFieldProps extends SelectHTMLAttributes<HTMLSelectElement> {
  label: string;
  error?: ReactNode;
}

/** Ô chọn có nhãn và lỗi, cùng kiểu dáng với TextField. */
export function SelectField({ label, error, id, className = "", children, ...props }: SelectFieldProps) {
  const autoId = useId();
  const selectId = id ?? autoId;
  const errorId = `${selectId}-error`;

  return (
    <div className="space-y-1.5">
      <label htmlFor={selectId} className="block text-sm font-semibold text-slate-900">
        {label}
      </label>
      <select
        id={selectId}
        aria-invalid={error ? true : undefined}
        aria-describedby={error ? errorId : undefined}
        className={`block w-full rounded-[12px] border bg-white px-4 py-3 text-base text-slate-900 outline-none transition-colors focus:ring-4 disabled:cursor-not-allowed disabled:bg-slate-50 sm:text-[15px] ${
          error
            ? "border-danger focus:border-danger focus:ring-red-100"
            : "border-slate-300 hover:border-slate-400 focus:border-primary-600 focus:ring-primary-100"
        } ${className}`}
        {...props}
      >
        {children}
      </select>
      {error && (
        <p id={errorId} role="alert" className="text-sm text-danger">
          {error}
        </p>
      )}
    </div>
  );
}
