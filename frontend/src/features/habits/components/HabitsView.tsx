"use client";

import { useCallback, useEffect, useMemo, useState } from "react";
import { Dialog } from "@/components/ui/Dialog";
import { Toast, useToast } from "@/components/ui/Toast";
import { HabitCard } from "@/features/habits/components/HabitCard";
import { HabitForm } from "@/features/habits/components/HabitForm";
import { ProgressDialog } from "@/features/habits/components/ProgressDialog";
import { RestoreStreakDialog } from "@/features/habits/components/RestoreStreakDialog";
import { todayIn } from "@/features/habits/schedule";
import { detectBrowserTimezone } from "@/features/profile/timezones";
import { toApiError } from "@/lib/api";
import { changeHabitStatus, getAllHabits, getCategories } from "@/services/habit.service";
import { getMyProfile } from "@/services/profile.service";
import type { Category, Habit, HabitStatus } from "@/types/habit";

const TABS: { status: HabitStatus; label: string; empty: string }[] = [
  { status: "ACTIVE", label: "Đang hoạt động", empty: "Không có thói quen nào đang hoạt động" },
  { status: "PAUSED", label: "Tạm dừng", empty: "Không có thói quen nào đang tạm dừng" },
  { status: "ARCHIVED", label: "Lưu trữ", empty: "Chưa lưu trữ thói quen nào" },
];

const STATUS_TOAST: Record<HabitStatus, string> = {
  ACTIVE: "Đã tiếp tục",
  PAUSED: "Đã tạm dừng",
  ARCHIVED: "Đã lưu trữ",
};

interface PageData {
  habits: Habit[];
  categories: Category[];
  timezone: string;
}

type OpenDialog =
  | { type: "create" }
  | { type: "edit"; habit: Habit }
  | { type: "archive"; habit: Habit }
  | { type: "progress"; habit: Habit }
  | { type: "restore"; habit: Habit };

/** Bỏ dấu và chữ hoa để gõ "doc sach" cũng tìm được "Đọc sách". */
function searchable(text: string): string {
  return text
    .normalize("NFD")
    .replace(/\p{Diacritic}/gu, "")
    .replace(/đ/gi, "d")
    .toLowerCase();
}

/**
 * Màn hình Quản lý thói quen (T030): danh sách theo trạng thái, lọc danh mục, tìm theo tên,
 * tạo / sửa / tạm dừng / tiếp tục / lưu trữ. Tải mọi trạng thái một lần rồi lọc tại trình duyệt,
 * nhờ vậy số đếm trên các tab luôn khớp danh sách.
 */
export function HabitsView({ openCreate = false }: { openCreate?: boolean }) {
  const { toast, show, dismiss } = useToast();
  const [data, setData] = useState<PageData | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [tab, setTab] = useState<HabitStatus>("ACTIVE");
  const [query, setQuery] = useState("");
  const [categoryId, setCategoryId] = useState<number | null>(null);
  const [dialog, setDialog] = useState<OpenDialog | null>(openCreate ? { type: "create" } : null);
  const [pendingId, setPendingId] = useState<number | null>(null);

  const load = useCallback(async () => {
    setLoadError(null);
    try {
      const [habits, categories, timezone] = await Promise.all([
        getAllHabits(),
        getCategories(),
        // Không đọc được hồ sơ thì dùng múi giờ trình duyệt, không chặn cả trang
        getMyProfile().then(
          (p) => p.timezoneIana,
          () => detectBrowserTimezone(),
        ),
      ]);
      setData({ habits, categories, timezone });
    } catch (err) {
      setLoadError(toApiError(err).message);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  const matching = useMemo(() => {
    const needle = searchable(query.trim());
    return (data?.habits ?? []).filter(
      (h) =>
        (categoryId === null || h.category.id === categoryId) &&
        (!needle || searchable(h.title).includes(needle)),
    );
  }, [data, query, categoryId]);

  /** Danh mục để lọc gồm cả danh mục đã ẩn nhưng còn thói quen đang dùng. */
  const filterCategories = useMemo(() => {
    const byId = new Map<number, Category>();
    for (const c of data?.categories ?? []) byId.set(c.id, c);
    for (const { category } of data?.habits ?? []) byId.set(category.id, category);
    return [...byId.values()];
  }, [data]);

  function closeDialog() {
    setDialog(null);
  }

  /** Form tạo mở từ /habits/new: đóng xong thì về /habits, tránh tải lại trang lại bật form. */
  function closeForm() {
    closeDialog();
    if (openCreate) window.history.replaceState(null, "", "/habits");
  }

  function clearFilters() {
    setQuery("");
    setCategoryId(null);
  }

  function replaceHabit(saved: Habit) {
    setData((prev) => prev && { ...prev, habits: prev.habits.map((h) => (h.id === saved.id ? saved : h)) });
  }

  function handleSaved(saved: Habit) {
    if (dialog?.type === "edit") {
      replaceHabit(saved);
      show("success", `Đã lưu thay đổi “${saved.title}”.`);
    } else {
      setData((prev) => prev && { ...prev, habits: [saved, ...prev.habits] });
      // Bỏ bộ lọc để người dùng thấy ngay thói quen vừa tạo
      setTab("ACTIVE");
      clearFilters();
      show("success", `Đã tạo thói quen “${saved.title}”.`);
    }
    closeForm();
  }

  async function handleChangeStatus(habit: Habit, status: HabitStatus) {
    if (pendingId !== null) return;
    setPendingId(habit.id);
    try {
      replaceHabit(await changeHabitStatus(habit.id, status));
      show("success", `${STATUS_TOAST[status]} “${habit.title}”.`);
    } catch (err) {
      const error = toApiError(err);
      show("error", error.message);
      // Trạng thái đã đổi ở tab hoặc thiết bị khác: tải lại cho khớp server
      if (error.code === "INVALID_STATE_TRANSITION") void load();
    } finally {
      setPendingId(null);
      closeDialog();
    }
  }

  if (loadError && !data) {
    return (
      <section className="rounded-[var(--radius-card)] border border-red-200 bg-white p-8 text-center">
        <p className="text-lg font-semibold text-slate-900">Không tải được danh sách thói quen</p>
        <p className="mt-2 text-slate-600">{loadError}</p>
        <button
          type="button"
          onClick={load}
          className="mt-5 rounded-[12px] bg-primary-600 px-5 py-3 font-semibold text-white hover:bg-primary-700"
        >
          Thử lại
        </button>
      </section>
    );
  }

  if (!data) return <HabitsSkeleton />;

  const today = todayIn(data.timezone);
  const visible = matching.filter((h) => h.status === tab);
  const filtering = query.trim() !== "" || categoryId !== null;

  return (
    <div className="space-y-5">
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h2 className="text-2xl font-extrabold tracking-tight text-slate-900 sm:text-3xl">
            Quản lý thói quen
          </h2>
          <p className="mt-1 text-slate-600">
            Theo dõi, điều chỉnh mục tiêu và duy trì chuỗi thói quen mỗi ngày.
          </p>
        </div>
        {data.habits.length > 0 && (
          <CreateButton label="Tạo thói quen mới" onClick={() => setDialog({ type: "create" })} />
        )}
      </div>

      {data.habits.length === 0 ? (
        <div className="rounded-[16px] border border-dashed border-slate-300 bg-white p-8 text-center sm:p-12">
          <p className="text-lg font-semibold text-slate-900">Chưa có thói quen nào</p>
          <p className="mt-1 mb-5 text-slate-600">
            Bắt đầu với một việc nhỏ bạn có thể làm mỗi ngày, ví dụ đọc 10 trang sách.
          </p>
          <CreateButton label="Tạo thói quen đầu tiên" onClick={() => setDialog({ type: "create" })} />
        </div>
      ) : (
        <>
          <div className="flex flex-col gap-3 rounded-[16px] border border-slate-200/80 bg-white p-3 shadow-sm sm:p-4 xl:flex-row xl:items-center xl:justify-between">
            <div role="group" aria-label="Lọc theo trạng thái" className="flex flex-wrap gap-2">
              {TABS.map(({ status, label }) => {
                const selected = tab === status;
                const count = matching.filter((h) => h.status === status).length;
                return (
                  <button
                    key={status}
                    type="button"
                    aria-pressed={selected}
                    onClick={() => setTab(status)}
                    className={`shrink-0 rounded-[12px] px-3 py-2.5 text-sm font-semibold whitespace-nowrap transition-colors focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-primary-600 sm:px-4 ${
                      selected ? "bg-primary-600 text-white" : "bg-slate-100 text-slate-700 hover:bg-slate-200"
                    }`}
                  >
                    {label} ({count})
                  </button>
                );
              })}
            </div>
            <div className="flex flex-col gap-3 sm:flex-row">
              <input
                type="search"
                aria-label="Tìm thói quen theo tên"
                placeholder="Tìm kiếm thói quen..."
                value={query}
                onChange={(e) => setQuery(e.target.value)}
                className="w-full rounded-[12px] border border-slate-300 bg-white px-4 py-2.5 text-base outline-none placeholder:text-slate-400 focus:border-primary-600 focus:ring-4 focus:ring-primary-100 sm:text-[15px] xl:w-60"
              />
              <select
                aria-label="Lọc theo danh mục"
                value={categoryId ?? ""}
                onChange={(e) => setCategoryId(e.target.value ? Number(e.target.value) : null)}
                className="w-full rounded-[12px] border border-slate-300 bg-white px-3 py-2.5 text-base outline-none focus:border-primary-600 focus:ring-4 focus:ring-primary-100 sm:text-[15px] xl:w-56"
              >
                <option value="">Tất cả danh mục</option>
                {filterCategories.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.name}
                  </option>
                ))}
              </select>
            </div>
          </div>

          {visible.length === 0 ? (
            <div className="rounded-[16px] border border-dashed border-slate-300 bg-white p-8 text-center">
              <p className="font-semibold text-slate-900">
                {filtering ? "Không tìm thấy thói quen phù hợp" : TABS.find((t) => t.status === tab)?.empty}
              </p>
              {filtering && (
                <button
                  type="button"
                  onClick={clearFilters}
                  className="mt-3 font-semibold text-primary-700 hover:underline"
                >
                  Xóa bộ lọc
                </button>
              )}
            </div>
          ) : (
            <ul className="space-y-3">
              {visible.map((habit) => (
                <li key={habit.id}>
                  <HabitCard
                    habit={habit}
                    today={today}
                    pending={pendingId === habit.id}
                    onEdit={(h) => setDialog({ type: "edit", habit: h })}
                    onChangeStatus={handleChangeStatus}
                    onArchive={(h) => setDialog({ type: "archive", habit: h })}
                    onShowProgress={(h) => setDialog({ type: "progress", habit: h })}
                    onRestoreStreak={(h) => setDialog({ type: "restore", habit: h })}
                  />
                </li>
              ))}
            </ul>
          )}
        </>
      )}

      {(dialog?.type === "create" || dialog?.type === "edit") && (
        <HabitForm
          habit={dialog.type === "edit" ? dialog.habit : null}
          categories={data.categories}
          today={today}
          onClose={closeForm}
          onSaved={handleSaved}
        />
      )}
      {dialog?.type === "progress" && <ProgressDialog habit={dialog.habit} onClose={closeDialog} />}
      {dialog?.type === "restore" && (
        <RestoreStreakDialog
          habit={dialog.habit}
          onClose={closeDialog}
          onRestored={(saved) => {
            replaceHabit(saved);
            closeDialog();
            show("success", `Đã khôi phục chuỗi ${saved.currentStreak} ngày của “${saved.title}”.`);
          }}
        />
      )}
      {dialog?.type === "archive" && (
        <ArchiveDialog
          habit={dialog.habit}
          busy={pendingId !== null}
          onClose={closeDialog}
          onConfirm={() => handleChangeStatus(dialog.habit, "ARCHIVED")}
        />
      )}

      <Toast toast={toast} onDismiss={dismiss} />
    </div>
  );
}

function CreateButton({ label, onClick }: { label: string; onClick: () => void }) {
  return (
    <button
      type="button"
      onClick={onClick}
      className="inline-flex shrink-0 items-center justify-center gap-2 rounded-[12px] bg-primary-600 px-5 py-3 font-semibold text-white shadow-sm hover:bg-primary-700 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary-600"
    >
      <svg
        viewBox="0 0 24 24"
        fill="none"
        stroke="currentColor"
        strokeWidth="2.2"
        strokeLinecap="round"
        className="size-5"
        aria-hidden="true"
      >
        <path d="M12 5v14M5 12h14" />
      </svg>
      {label}
    </button>
  );
}

/** Lưu trữ không hoàn tác được nên phải xác nhận (US-04.4: ARCHIVED là trạng thái cuối). */
function ArchiveDialog({
  habit,
  busy,
  onClose,
  onConfirm,
}: {
  habit: Habit;
  busy: boolean;
  onClose: () => void;
  onConfirm: () => void;
}) {
  return (
    <Dialog title="Lưu trữ thói quen?" size="sm" onClose={onClose} busy={busy}>
      <div className="px-5 py-5 text-slate-700 sm:px-7">
        <p>
          <strong className="font-semibold break-words text-slate-900">{habit.title}</strong> sẽ không
          còn trong danh sách hằng ngày. Bạn vẫn xem lại được ở mục Lưu trữ, nhưng không thể sửa hay
          kích hoạt lại.
        </p>
        {habit.status === "ACTIVE" && (
          <p className="mt-3 text-sm text-slate-600">
            Nếu chỉ muốn nghỉ một thời gian, hãy chọn Tạm dừng.
          </p>
        )}
      </div>
      <div className="flex justify-end gap-3 border-t border-slate-200 bg-slate-50 px-5 py-4 sm:px-7">
        <button
          type="button"
          onClick={onClose}
          disabled={busy}
          data-autofocus
          className="rounded-[12px] border border-slate-300 bg-white px-5 py-2.5 font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-60"
        >
          Hủy
        </button>
        <button
          type="button"
          onClick={onConfirm}
          disabled={busy}
          className="rounded-[12px] bg-red-600 px-5 py-2.5 font-semibold text-white hover:bg-red-700 disabled:opacity-60"
        >
          {busy ? "Đang lưu trữ..." : "Lưu trữ"}
        </button>
      </div>
    </Dialog>
  );
}

function HabitsSkeleton() {
  return (
    <div className="space-y-5" aria-busy="true" aria-label="Đang tải danh sách thói quen">
      <div className="h-16 w-72 max-w-full animate-pulse rounded-[16px] bg-white" />
      <div className="h-[72px] animate-pulse rounded-[16px] bg-white" />
      {[0, 1, 2].map((i) => (
        <div key={i} className="h-24 animate-pulse rounded-[16px] bg-white" />
      ))}
    </div>
  );
}
