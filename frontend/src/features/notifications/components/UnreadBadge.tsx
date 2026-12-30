/** Số thông báo chưa đọc. Ẩn với trình đọc màn hình: nơi dùng phải ghi số vào nhãn của nó. */
export function UnreadBadge({ count, className = "" }: { count: number; className?: string }) {
  if (count === 0) return null;
  return (
    <span
      aria-hidden="true"
      className={`inline-flex h-5 min-w-5 items-center justify-center rounded-full bg-red-600 px-1.5 text-xs font-bold text-white ${className}`}
    >
      {count > 99 ? "99+" : count}
    </span>
  );
}
