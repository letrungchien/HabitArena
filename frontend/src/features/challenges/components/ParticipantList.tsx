import { ProfileAvatar } from "@/features/profile/components/ProfileAvatar";
import type { Participant } from "@/types/challenge";

/** Thành viên đang tham gia cùng ngày tham gia, số ngày check-in và XP (US-07.5). */
export function ParticipantList({
  participants,
  myUserId,
  timezone,
}: {
  participants: Participant[];
  myUserId: number | null;
  timezone: string;
}) {
  const joinedFormat = new Intl.DateTimeFormat("vi-VN", {
    timeZone: timezone,
    day: "2-digit",
    month: "2-digit",
    year: "numeric",
  });

  return (
    <section
      aria-labelledby="challenge-members-title"
      className="rounded-[16px] border border-slate-200/80 bg-white p-5 shadow-sm sm:p-6"
    >
      <h3 id="challenge-members-title" className="text-lg font-bold text-slate-900">
        Thành viên ({participants.length})
      </h3>
      <ul className="mt-3 divide-y divide-slate-100">
        {participants.map((p) => (
          <li key={p.userId} className="flex items-center gap-3 py-3 sm:gap-4">
            <ProfileAvatar name={p.displayName} url={p.avatarUrl} className="size-11 text-sm" />
            <div className="min-w-0 flex-1">
              <p className="flex flex-wrap items-center gap-x-2 gap-y-1">
                <span className="min-w-0 font-semibold break-words text-slate-900">
                  {p.displayName}
                  {p.userId === myUserId && <span className="font-normal text-slate-600"> (bạn)</span>}
                </span>
                {p.roleInChallenge === "HOST" && (
                  <span className="rounded-full bg-primary-50 px-2.5 py-0.5 text-xs font-medium text-primary-700">
                    Chủ thử thách
                  </span>
                )}
              </p>
              <p className="mt-0.5 text-sm text-slate-600">
                Tham gia {joinedFormat.format(new Date(p.joinedAt))} · {p.checkInDays} ngày check-in
              </p>
            </div>
            <span className="shrink-0 rounded-full bg-orange-50 px-3 py-1.5 text-sm font-semibold text-orange-700">
              {p.totalXp.toLocaleString("vi-VN")} XP
            </span>
          </li>
        ))}
      </ul>
    </section>
  );
}
