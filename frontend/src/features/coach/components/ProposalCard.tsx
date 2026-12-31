import type { ReactNode } from "react";
import { PRIMARY_BUTTON, SECONDARY_BUTTON } from "@/features/challenges/components/ui";
import { CoachCard } from "@/features/coach/components/CoachCard";
import { RecommendationBadge } from "@/features/coach/components/RecommendationBadge";
import { formatDays, sameDays } from "@/features/habits/schedule";
import { TodayIcon } from "@/features/today/components/TodayIcons";
import type { Recommendation } from "@/types/coach";
import type { Habit } from "@/types/habit";

export type ProposalAction = "analyze" | "confirm" | "reject";

interface ProposalCardProps {
  habit: Habit;
  /** Đề xuất mới nhất của thói quen, null nếu chưa có */
  proposal: Recommendation | null;
  busy: ProposalAction | null;
  /** Lý do lần xác nhận hoặc từ chối vừa rồi không thành công */
  error: string | null;
  onConfirm: () => void;
  onReject: () => void;
}

/** So sánh hiện tại với đề xuất của AI. Thói quen chỉ đổi khi bấm "Xác nhận áp dụng". */
export function ProposalCard({ habit, proposal, busy, error, onConfirm, onReject }: ProposalCardProps) {
  return (
    <CoachCard
      id="coach-proposal-title"
      icon="sparkle"
      title="Đề xuất cho 7 ngày tới"
      subtitle={`Thói quen: ${habit.title}`}
      highlight
    >
      {busy === "analyze" ? (
        <div role="status" className="py-10 text-center">
          <TodayIcon name="robot" className="mx-auto size-10 text-primary-600 motion-safe:animate-float" />
          <p className="mt-3 font-semibold text-slate-900">AI đang phân tích...</p>
          <p className="mt-1 text-sm text-slate-600">Thường mất vài giây, lâu nhất khoảng 10 giây.</p>
        </div>
      ) : proposal ? (
        <Proposal
          habit={habit}
          proposal={proposal}
          busy={busy}
          error={error}
          onConfirm={onConfirm}
          onReject={onReject}
        />
      ) : (
        <div className="rounded-[14px] border border-dashed border-slate-300 px-4 py-10 text-center">
          <p className="font-semibold text-slate-900">Chưa có đề xuất nào</p>
          <p className="mt-1 text-sm text-slate-600">
            Bấm “Phân tích 7 ngày” để AI gợi ý mục tiêu vừa sức cho thói quen này.
          </p>
        </div>
      )}
      <p className="mt-5 flex gap-2.5 border-t border-slate-200 pt-4 text-sm text-slate-600">
        <TodayIcon name="check" className="mt-0.5 size-4 shrink-0 text-primary-600" strokeWidth={2.4} />
        <span>
          Mục tiêu chỉ thay đổi sau khi bạn xác nhận. AI chỉ nhận số liệu tổng hợp, không nhận tên thói quen, email hay
          mật khẩu.
        </span>
      </p>
    </CoachCard>
  );
}

function Proposal({ habit, proposal, busy, error, onConfirm, onReject }: ProposalCardProps & { proposal: Recommendation }) {
  const pending = proposal.status === "PENDING_CONFIRMATION";
  // Server cũng từ chối trường hợp này (409 RECOMMENDATION_OUTDATED)
  const outdated =
    pending &&
    (habit.targetValue !== proposal.currentTarget || !sameDays(habit.schedule.daysOfWeek, proposal.currentDays));
  const target = (value: number) => `${value.toLocaleString("vi-VN")} ${habit.unit}/ngày`;

  return (
    <div className="space-y-4">
      <p className="leading-relaxed break-words text-slate-700">{proposal.summaryText}</p>

      <table className="w-full table-fixed text-left text-[15px]">
        <thead>
          <tr className="border-b border-slate-200 text-xs font-semibold tracking-wide text-slate-500 uppercase">
            <th scope="col" className="w-[30%] py-2.5 pr-2">
              <span className="sr-only">Hạng mục</span>
            </th>
            <th scope="col" className="py-2.5 pr-2">
              Trước
            </th>
            <th scope="col" className="py-2.5 text-primary-700">
              Đề xuất
            </th>
          </tr>
        </thead>
        <tbody>
          <CompareRow
            label="Mục tiêu"
            before={target(proposal.currentTarget)}
            after={target(proposal.suggestedTarget)}
          />
          <CompareRow
            label="Lịch lặp"
            before={formatDays(proposal.currentDays)}
            after={formatDays(proposal.suggestedDays)}
          />
        </tbody>
      </table>

      <p className="rounded-[14px] bg-primary-50/60 p-4 leading-relaxed break-words text-slate-700">
        <strong className="text-primary-700">Lý do:</strong> {proposal.rationale}
      </p>

      {!pending ? (
        <div className="flex flex-wrap items-center gap-3">
          <RecommendationBadge status={proposal.status} />
          <p className="text-sm text-slate-600">
            {proposal.status === "ACCEPTED" ? "Mục tiêu và lịch đã được cập nhật." : "Thói quen được giữ nguyên."}
          </p>
        </div>
      ) : (
        <>
          {outdated && (
            <Notice>Bạn đã sửa thói quen sau lần phân tích này. Hãy phân tích lại để có đề xuất đúng.</Notice>
          )}
          {error && <Notice>{error}</Notice>}
          <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-1 2xl:grid-cols-2">
            <button type="button" onClick={onConfirm} disabled={busy !== null || outdated} className={PRIMARY_BUTTON}>
              {busy === "confirm" ? "Đang áp dụng..." : "Xác nhận áp dụng"}
            </button>
            <button type="button" onClick={onReject} disabled={busy !== null} className={SECONDARY_BUTTON}>
              {busy === "reject" ? "Đang từ chối..." : "Từ chối"}
            </button>
          </div>
        </>
      )}
    </div>
  );
}

function CompareRow({ label, before, after }: { label: string; before: string; after: string }) {
  const same = before === after;
  return (
    <tr className="border-b border-slate-100 align-top last:border-0">
      <th scope="row" className="py-3 pr-2 font-semibold whitespace-nowrap text-slate-900">
        {label}
      </th>
      <td className={`py-3 pr-2 break-words text-slate-600 ${same ? "" : "line-through"}`}>{before}</td>
      <td className={`py-3 font-bold break-words ${same ? "text-slate-600" : "text-primary-700"}`}>
        {same ? "Giữ nguyên" : after}
      </td>
    </tr>
  );
}

function Notice({ children }: { children: ReactNode }) {
  return (
    <p role="alert" className="rounded-[12px] bg-amber-50 px-4 py-3 text-sm font-medium text-amber-900">
      {children}
    </p>
  );
}
