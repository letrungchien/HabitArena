interface LogoProps {
  /** "light" cho nền tối (panel indigo), "dark" cho nền sáng */
  tone?: "light" | "dark";
  className?: string;
}

export function LogoMark({ tone = "light" }: { tone?: "light" | "dark" }) {
  const box =
    tone === "light"
      ? "bg-white/15 ring-1 ring-white/25"
      : "bg-primary-600 ring-1 ring-primary-700/20";
  return (
    <span
      className={`inline-flex size-11 items-center justify-center rounded-[12px] ${box}`}
      aria-hidden="true"
    >
      <svg viewBox="0 0 24 24" className="size-6" fill="none">
        <path
          d="M12 2.5c.6 3-1.2 4.6-2.7 6.2C7.7 10.4 6.5 12 6.5 14.5a5.5 5.5 0 0 0 11 0c0-2.3-1-4-2.2-5.4-.3 1.4-1 2.4-2.1 2.9.4-3.4-.2-6.6-1.2-9.5Z"
          stroke={tone === "light" ? "#FDBA74" : "#FFFFFF"}
          strokeWidth="1.8"
          strokeLinejoin="round"
        />
        <path
          d="M12 20a2.5 2.5 0 0 1-2.5-2.5c0-1.4 1-2.3 2.5-3.8 1.5 1.5 2.5 2.4 2.5 3.8A2.5 2.5 0 0 1 12 20Z"
          fill={tone === "light" ? "#FDBA74" : "#FFFFFF"}
        />
      </svg>
    </span>
  );
}

export function Logo({ tone = "light", className = "" }: LogoProps) {
  return (
    <span className={`inline-flex items-center gap-3 ${className}`}>
      <LogoMark tone={tone} />
      <span
        className={`text-2xl font-extrabold tracking-tight ${
          tone === "light" ? "text-white" : "text-slate-900"
        }`}
      >
        HabitArena
      </span>
    </span>
  );
}
