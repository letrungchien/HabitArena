import type { MemberCheckedIn } from "@/types/realtime";

/** Check-in của nhóm từ lúc mở trang. Server không lưu lại danh sách này nên tải lại trang là trống. */
export function ActivityFeed({ activities, myUserId }: { activities: MemberCheckedIn[]; myUserId: number | null }) {
  return (
    <section
      aria-labelledby="activity-title"
      className="rounded-[16px] border border-slate-200/80 bg-white p-5 shadow-sm"
    >
      <h3 id="activity-title" className="font-bold text-slate-900">
        Hoạt động mới
      </h3>
      {activities.length === 0 && (
        <p className="mt-2 text-sm text-slate-600">Khi có người check-in, bạn sẽ thấy ngay ở đây.</p>
      )}
      <ul aria-live="polite" className="divide-y divide-slate-100">
        {activities.map(({ data, occurredAtUtc }) => (
          <li key={`${data.userId}-${occurredAtUtc}`} className="py-3 text-sm motion-safe:animate-fade-up">
            <p className="break-words text-slate-700">
              <strong className="font-semibold text-slate-900">
                {data.userId === myUserId ? "Bạn" : data.displayName}
              </strong>{" "}
              vừa check-in “{data.habitTitle}”
            </p>
            <p className="mt-0.5 text-slate-600">
              <span className="font-semibold text-orange-700">+{data.xpGained} XP</span> · Chuỗi {data.currentStreak} ngày
            </p>
          </li>
        ))}
      </ul>
    </section>
  );
}
