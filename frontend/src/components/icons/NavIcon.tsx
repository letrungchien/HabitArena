/** Bộ icon nét (stroke) dùng cho menu, vẽ bằng SVG để không phụ thuộc thư viện ngoài. */
export type IconName =
  | "today"
  | "habits"
  | "challenges"
  | "leaderboard"
  | "coach"
  | "notifications"
  | "profile";

const PATHS: Record<IconName, React.ReactNode> = {
  today: (
    <>
      <rect x="3.5" y="5" width="17" height="15.5" rx="2.5" />
      <path d="M3.5 9.5h17M8 3v4M16 3v4" />
      <rect x="7" y="12.5" width="3.5" height="3.5" rx="0.6" />
    </>
  ),
  habits: (
    <>
      <circle cx="12" cy="12" r="8.5" />
      <path d="m8.5 12.2 2.4 2.4 4.8-5" />
    </>
  ),
  challenges: (
    <>
      <path d="M7.5 4h9v5a4.5 4.5 0 0 1-9 0V4Z" />
      <path d="M7.5 6H4.5v1.5A3 3 0 0 0 7.6 10.5M16.5 6h3v1.5a3 3 0 0 1-3.1 3M12 13.5v3.5M8.5 20h7M9.5 17h5" />
    </>
  ),
  leaderboard: (
    <path d="M4 20h16M6 20v-6h4v6M10 20V8h4v12M14 20v-9h4v9" />
  ),
  coach: (
    <>
      <rect x="4.5" y="8" width="15" height="11" rx="3" />
      <path d="M12 4.5V8M9.5 13h.01M14.5 13h.01M9.5 16h5M2.5 12.5v2.5M21.5 12.5v2.5" />
    </>
  ),
  notifications: (
    <path d="M6 16.5V11a6 6 0 1 1 12 0v5.5l1.5 2h-15l1.5-2ZM10 20.5a2 2 0 0 0 4 0" />
  ),
  profile: (
    <>
      <circle cx="12" cy="8.5" r="3.8" />
      <path d="M4.5 20c.8-3.6 3.8-5.6 7.5-5.6s6.7 2 7.5 5.6" />
    </>
  ),
};

export function NavIcon({ name, className = "size-6" }: { name: IconName; className?: string }) {
  return (
    <svg
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.8"
      strokeLinecap="round"
      strokeLinejoin="round"
      className={className}
      aria-hidden="true"
    >
      {PATHS[name]}
    </svg>
  );
}
