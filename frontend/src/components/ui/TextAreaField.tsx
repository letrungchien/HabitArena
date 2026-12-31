"use client";

import { useId, type ReactNode, type TextareaHTMLAttributes } from "react";

interface TextAreaFieldProps extends TextareaHTMLAttributes<HTMLTextAreaElement> {
  label: string;
  error?: ReactNode;
}

/** Ô nhập nhiều dòng có nhãn và lỗi, cùng kiểu dáng với TextField. */
export function TextAreaField({ label, error, id, className = "", ...props }: TextAreaFieldProps) {
  const autoId = useId();
  const areaId = id ?? autoId;
  const errorId = `${areaId}-error`;

  return (
    <div className="space-y-1.5">
      <label htmlFor={areaId} className="block text-sm font-semibold text-slate-900">
        {label}
      </label>
      <textarea
        id={areaId}
        rows={3}
        aria-invalid={error ? true : undefined}
        aria-describedby={error ? errorId : undefined}
        className={`block w-full resize-y rounded-[12px] border bg-white px-4 py-3 text-base text-slate-900 outline-none transition-colors placeholder:text-slate-400 focus:ring-4 disabled:cursor-not-allowed disabled:bg-slate-50 sm:text-[15px] ${
          error
            ? "border-danger focus:border-danger focus:ring-red-100"
            : "border-slate-300 hover:border-slate-400 focus:border-primary-600 focus:ring-primary-100"
        } ${className}`}
        {...props}
      />
      {error && (
        <p id={errorId} role="alert" className="text-sm text-danger">
          {error}
        </p>
      )}
    </div>
  );
}
