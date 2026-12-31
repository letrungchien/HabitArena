import Link from "next/link";
import { StatusBadge } from "@/features/challenges/components/ui";
import { timeNote, timeProgress } from "@/features/challenges/period";
import { TodayIcon } from "@/features/today/components/TodayIcons";
import type { Challenge } from "@/types/challenge";

/** Một thử thách trong danh sách. Thanh tiến độ là thời gian đã qua, không phải thành tích của người dùng. */
export function ChallengeCard({ challenge, today }: { challenge: Challenge; today: string }) {
  const { day, total, percent } = timeProgress(challenge, today);
  const host = challenge.myRole === "HOST";
  const showProgress = challenge.status === "ACTIVE" || challenge.status === "COMPLETED";

  return (
    <article className="flex h-full flex-col gap-4 rounded-[16px] border border-slate-200/80 bg-white p-5 shadow-sm transition hover:shadow-md">
      <div className="flex items-start gap-4">
        <span className="inline-flex size-12 shrink-0 items-center justify-center rounded-[14px] bg-primary-50 text-primary-600">
          <TodayIcon name="trophy" className="size-6" />
        </span>
        <div className="min-w-0 flex-1">
          <h3 className="font-semibold break-words text-slate-900 sm:text-[17px]">{challenge.title}</h3>
          <p className="mt-1 text-sm break-words text-slate-600">
            {challenge.participantCount} người tham gia ·{" "}
            {host ? "Bạn là chủ thử thách" : `Chủ thử thách: ${challenge.hostDisplayName}`}
          </p>
        </div>
        <StatusBadge status={challenge.status} />
      </div>

      <p className="text-sm break-words text-slate-700">
        Mục tiêu: <strong className="font-semibold text-slate-900">{challenge.targetRule}</strong>
      </p>

      {showProgress && (
        <div>
          <p className="flex justify-between text-sm text-slate-600">
            <span>Thời gian</span>
            <strong className="font-semibold text-slate-900">
              Ngày {day}/{total}
            </strong>
          </p>
          <div className="mt-2 h-2 overflow-hidden rounded-full bg-primary-100" aria-hidden="true">
            <div className="h-full rounded-full bg-primary-600" style={{ width: `${percent}%` }} />
          </div>
        </div>
      )}

      <div className="mt-auto flex items-center justify-between gap-3 pt-1">
        <span className="text-sm text-slate-600">{timeNote(challenge, today)}</span>
        <Link
          href={`/challenges/${challenge.id}`}
          aria-label={`Xem chi tiết ${challenge.title}`}
          className="shrink-0 rounded-[10px] bg-primary-50 px-4 py-2.5 text-sm font-semibold text-primary-700 hover:bg-primary-100 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary-600"
        >
          Xem chi tiết
        </Link>
      </div>
    </article>
  );
}
