"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useCallback, useEffect, useState } from "react";
import { Toast, useToast } from "@/components/ui/Toast";
import { ChallengeForm } from "@/features/challenges/components/ChallengeForm";
import { InviteCodeCard } from "@/features/challenges/components/InviteCodeCard";
import { LinkHabitDialog } from "@/features/challenges/components/LinkHabitDialog";
import { ParticipantList } from "@/features/challenges/components/ParticipantList";
import {
  ConfirmDialog,
  LoadError,
  PRIMARY_BUTTON,
  SECONDARY_BUTTON,
  StatusBadge,
} from "@/features/challenges/components/ui";
import { formatPeriod, isClosed, timeNote } from "@/features/challenges/period";
import { todayIn } from "@/features/habits/schedule";
import { detectBrowserTimezone } from "@/features/profile/timezones";
import { toApiError, type ApiError } from "@/lib/api";
import {
  cancelChallenge,
  getChallenge,
  getParticipants,
  leaveChallenge,
  regenerateInviteCode,
} from "@/services/challenge.service";
import { getAllHabits } from "@/services/habit.service";
import { getMyProfile } from "@/services/profile.service";
import type { Challenge, Participant } from "@/types/challenge";
import type { Habit } from "@/types/habit";

interface PageData {
  challenge: Challenge;
  participants: Participant[];
  habits: Habit[];
  myUserId: number | null;
  timezone: string;
}

type OpenDialog = "edit" | "habit" | "code" | "cancel" | "leave";

/** Chi tiết một thử thách (T056): thông tin, thành viên, mã mời và các thao tác theo vai trò. */
export function ChallengeDetailView({ challengeId }: { challengeId: number }) {
  const router = useRouter();
  const { toast, show, dismiss } = useToast();
  const [data, setData] = useState<PageData | null>(null);
  const [loadError, setLoadError] = useState<ApiError | null>(null);
  const [dialog, setDialog] = useState<OpenDialog | null>(null);
  const [busy, setBusy] = useState(false);
  const [actionError, setActionError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoadError(null);
    try {
      const [challenge, participants, habits, profile] = await Promise.all([
        getChallenge(challengeId),
        getParticipants(challengeId),
        getAllHabits(),
        // Không đọc được hồ sơ thì dùng múi giờ trình duyệt, không chặn cả trang
        getMyProfile().catch(() => null),
      ]);
      setData({
        challenge,
        participants,
        habits,
        myUserId: profile?.userId ?? null,
        timezone: profile?.timezoneIana ?? detectBrowserTimezone(),
      });
    } catch (err) {
      setLoadError(toApiError(err));
    }
  }, [challengeId]);

  useEffect(() => {
    void load();
  }, [load]);

  function open(next: OpenDialog) {
    setActionError(null);
    setDialog(next);
  }

  function handleChallenge(challenge: Challenge, message: string) {
    setData((prev) => prev && { ...prev, challenge });
    setDialog(null);
    show("success", message);
  }

  /** Chạy thao tác của hộp thoại xác nhận; lỗi hiện ngay trong hộp thoại. */
  async function confirm(action: () => Promise<void>) {
    setBusy(true);
    setActionError(null);
    try {
      await action();
    } catch (err) {
      setActionError(toApiError(err).message);
    } finally {
      setBusy(false);
    }
  }

  if (!data) {
    if (!loadError) return <DetailSkeleton />;
    const denied = loadError.status === 403 || loadError.status === 404;
    return (
      <LoadError title={denied ? "Không xem được thử thách này" : "Không tải được thử thách"} message={loadError.message}>
        {!denied && (
          <button type="button" onClick={load} className={PRIMARY_BUTTON}>
            Thử lại
          </button>
        )}
        <Link href="/challenges" className="font-semibold text-primary-700 hover:underline">
          Về danh sách thử thách
        </Link>
      </LoadError>
    );
  }

  const { challenge, participants, habits, myUserId, timezone } = data;
  const today = todayIn(timezone);
  const host = challenge.myRole === "HOST";
  const closed = isClosed(challenge);

  return (
    <div className="space-y-5">
      <Link href="/challenges" className="inline-block text-sm font-semibold text-primary-700 hover:underline">
        ← Tất cả thử thách
      </Link>

      <section className="rounded-[16px] border border-slate-200/80 bg-white p-5 shadow-sm sm:p-6">
        <div className="flex flex-wrap items-center gap-3">
          <h2 className="min-w-0 text-2xl font-extrabold tracking-tight break-words text-slate-900">
            {challenge.title}
          </h2>
          <StatusBadge status={challenge.status} />
        </div>
        <p className="mt-2 text-sm text-slate-600">
          {formatPeriod(challenge)} · {timeNote(challenge, today)} ·{" "}
          {host ? "Bạn là chủ thử thách" : `Chủ thử thách: ${challenge.hostDisplayName}`}
        </p>

        <dl className="mt-5 space-y-4">
          <div>
            <dt className="text-sm font-semibold text-slate-900">Quy tắc mục tiêu</dt>
            <dd className="mt-1 break-words text-slate-700">{challenge.targetRule}</dd>
          </div>
          {challenge.description && (
            <div>
              <dt className="text-sm font-semibold text-slate-900">Mô tả</dt>
              <dd className="mt-1 break-words whitespace-pre-line text-slate-700">{challenge.description}</dd>
            </div>
          )}
        </dl>

        <div className="mt-6 flex flex-wrap gap-3 border-t border-slate-100 pt-5">
          <Link href={`/leaderboard?challenge=${challenge.id}`} className={PRIMARY_BUTTON}>
            Xem bảng xếp hạng
          </Link>
          {host ? (
            !closed && (
              <>
                <button type="button" onClick={() => open("edit")} className={SECONDARY_BUTTON}>
                  Sửa thử thách
                </button>
                <DangerButton label="Hủy thử thách" onClick={() => open("cancel")} />
              </>
            )
          ) : (
            <DangerButton label="Rời thử thách" onClick={() => open("leave")} />
          )}
        </div>
      </section>

      <div className="grid items-start gap-5 xl:grid-cols-[minmax(0,1fr)_20rem]">
        <ParticipantList participants={participants} myUserId={myUserId} timezone={timezone} />
        <div className="space-y-5 max-xl:order-first">
          {challenge.inviteCode && !closed && (
            <InviteCodeCard
              code={challenge.inviteCode}
              onRegenerate={() => open("code")}
              onCopied={(ok) =>
                ok
                  ? show("success", "Đã sao chép mã mời.")
                  : show("error", "Không sao chép được. Hãy chọn mã rồi sao chép thủ công.")
              }
            />
          )}
          <MyHabitCard
            habitId={challenge.myLinkedHabitId}
            habits={habits}
            closed={closed}
            onChange={() => open("habit")}
          />
        </div>
      </div>

      {dialog === "edit" && (
        <ChallengeForm
          challenge={challenge}
          habits={habits}
          today={today}
          onClose={() => setDialog(null)}
          onSaved={(saved) => handleChallenge(saved, "Đã lưu thay đổi.")}
        />
      )}
      {dialog === "habit" && (
        <LinkHabitDialog
          challenge={challenge}
          habits={habits}
          onClose={() => setDialog(null)}
          onChanged={() => {
            setDialog(null);
            show("success", "Đã cập nhật thói quen gắn với thử thách.");
            void load();
          }}
        />
      )}
      {dialog === "code" && (
        <ConfirmDialog
          title="Đổi mã mời?"
          confirmLabel="Đổi mã"
          busyLabel="Đang đổi..."
          busy={busy}
          error={actionError}
          onClose={() => setDialog(null)}
          onConfirm={() =>
            confirm(async () => handleChallenge(await regenerateInviteCode(challenge.id), "Đã tạo mã mời mới."))
          }
        >
          <p>Mã hiện tại sẽ hết hiệu lực ngay. Những người đã tham gia không bị ảnh hưởng.</p>
        </ConfirmDialog>
      )}
      {dialog === "cancel" && (
        <ConfirmDialog
          title="Hủy thử thách?"
          confirmLabel="Hủy thử thách"
          busyLabel="Đang hủy..."
          busy={busy}
          error={actionError}
          danger
          onClose={() => setDialog(null)}
          onConfirm={() =>
            confirm(async () => handleChallenge(await cancelChallenge(challenge.id), "Đã hủy thử thách."))
          }
        >
          <p>
            <strong className="font-semibold break-words text-slate-900">{challenge.title}</strong> sẽ dừng với tất cả
            thành viên và không cộng XP nữa. Không thể mở lại thử thách đã hủy.
          </p>
        </ConfirmDialog>
      )}
      {dialog === "leave" && (
        <ConfirmDialog
          title="Rời thử thách?"
          confirmLabel="Rời thử thách"
          busyLabel="Đang rời..."
          busy={busy}
          error={actionError}
          danger
          onClose={() => setDialog(null)}
          onConfirm={() =>
            confirm(async () => {
              await leaveChallenge(challenge.id);
              router.replace("/challenges");
            })
          }
        >
          <p>
            Bạn sẽ không còn trong danh sách thành viên và không được cộng XP từ{" "}
            <strong className="font-semibold break-words text-slate-900">{challenge.title}</strong>.
          </p>
          {!closed && <p>Muốn quay lại, bạn cần mã mời. XP đã có vẫn được giữ.</p>}
        </ConfirmDialog>
      )}

      <Toast toast={toast} onDismiss={dismiss} />
    </div>
  );
}

/** Thói quen của tôi đang dùng để tính XP trong thử thách. */
function MyHabitCard({
  habitId,
  habits,
  closed,
  onChange,
}: {
  habitId: number | null;
  habits: Habit[];
  closed: boolean;
  onChange: () => void;
}) {
  const habit = habits.find((h) => h.id === habitId);
  return (
    <section
      aria-labelledby="challenge-habit-title"
      className="rounded-[16px] border border-slate-200/80 bg-white p-5 shadow-sm"
    >
      <h3 id="challenge-habit-title" className="font-bold text-slate-900">
        Thói quen của bạn
      </h3>
      {habitId === null ? (
        <p className="mt-2 text-sm text-slate-600">
          {closed ? "Bạn không gắn thói quen nào." : "Chưa gắn thói quen nên bạn chưa được cộng XP."}
        </p>
      ) : (
        <p className="mt-2 font-semibold break-words text-primary-700">{habit?.title ?? "Thói quen đã gắn"}</p>
      )}
      {!closed && habit && habit.status !== "ACTIVE" && (
        <p className="mt-1 text-sm text-amber-800">
          Thói quen này đang {habit.status === "PAUSED" ? "tạm dừng" : "được lưu trữ"} nên không check-in được.
        </p>
      )}
      {!closed && (
        <button
          type="button"
          onClick={onChange}
          className="mt-4 w-full rounded-[10px] bg-primary-50 px-4 py-2.5 text-sm font-semibold text-primary-700 hover:bg-primary-100 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary-600"
        >
          {habitId === null ? "Gắn thói quen" : "Đổi thói quen"}
        </button>
      )}
    </section>
  );
}

function DangerButton({ label, onClick }: { label: string; onClick: () => void }) {
  return (
    <button
      type="button"
      onClick={onClick}
      className="rounded-[12px] px-5 py-3 font-semibold text-red-700 hover:bg-red-50 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red-600"
    >
      {label}
    </button>
  );
}

function DetailSkeleton() {
  return (
    <div className="space-y-5" aria-busy="true" aria-label="Đang tải thử thách">
      <div className="h-56 animate-pulse rounded-[16px] bg-white" />
      <div className="h-72 animate-pulse rounded-[16px] bg-white" />
    </div>
  );
}
