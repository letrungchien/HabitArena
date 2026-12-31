"use client";

import { useEffect, useId, useMemo, useRef, useState } from "react";
import type { Profile, UpdateProfileRequest } from "@/types/profile";
import {
  currentTimeIn,
  detectBrowserTimezone,
  listTimezones,
  offsetLabel,
  prettyTimezone,
  searchTimezones,
} from "@/features/profile/timezones";

/**
 * Chọn múi giờ IANA (US-03.2): gợi ý múi giờ của trình duyệt, tìm theo tên thành phố
 * hoặc độ lệch giờ, xem giờ hiện tại trước khi lưu.
 */
export function TimezoneCard({
  profile,
  onSave,
}: {
  profile: Profile;
  onSave: (changes: Partial<UpdateProfileRequest>, successText: string) => Promise<unknown>;
}) {
  const [selected, setSelected] = useState(profile.timezoneIana);
  const [query, setQuery] = useState("");
  const [saving, setSaving] = useState(false);
  const [browserTz, setBrowserTz] = useState<string | null>(null);
  const searchId = useId();
  const listId = useId();
  const listRef = useRef<HTMLDivElement>(null);

  useEffect(() => setBrowserTz(detectBrowserTimezone()), []);
  useEffect(() => setSelected(profile.timezoneIana), [profile.timezoneIana]);

  const all = useMemo(() => listTimezones(), []);
  const results = useMemo(() => {
    const found = searchTimezones(query, all);
    // Luôn giữ múi giờ đang chọn trong danh sách khi chưa tìm kiếm
    if (!query && !found.some((o) => o.id === selected)) {
      return [{ id: selected, label: prettyTimezone(selected), offset: offsetLabel(selected), search: "" }, ...found];
    }
    return found;
  }, [query, all, selected]);

  const dirty = selected !== profile.timezoneIana;

  // Cuộn danh sách tới múi giờ đang dùng (chỉ cuộn trong khung danh sách, không cuộn cả trang)
  useEffect(() => {
    if (query) return;
    const list = listRef.current;
    const option = list?.querySelector<HTMLElement>('[aria-selected="true"]');
    if (list && option) list.scrollTop = option.offsetTop - list.clientHeight / 2 + option.clientHeight / 2;
  }, [query, profile.timezoneIana]);

  async function save(tz: string) {
    setSaving(true);
    await onSave({ timezoneIana: tz }, `Đã đổi múi giờ sang ${prettyTimezone(tz)}.`);
    setSaving(false);
  }

  return (
    <section className="rounded-[var(--radius-card)] border border-slate-200 bg-white p-5 shadow-sm sm:p-6">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h3 className="text-lg font-bold text-slate-900">Múi giờ</h3>
          <p className="mt-1 text-sm text-slate-600">
            Dùng để tính ngày check-in, chuỗi ngày và giờ nhắc theo giờ nơi bạn sống.
          </p>
        </div>
        <div className="rounded-[12px] bg-slate-50 px-4 py-2 text-right">
          <p className="text-xs text-slate-500">Đang dùng</p>
          <p className="font-semibold text-slate-900">
            {prettyTimezone(profile.timezoneIana)}{" "}
            <span className="font-normal text-slate-500">
              ({offsetLabel(profile.timezoneIana)}) · {currentTimeIn(profile.timezoneIana)}
            </span>
          </p>
        </div>
      </div>

      {browserTz && browserTz !== profile.timezoneIana && (
        <div className="mt-4 flex flex-col gap-3 rounded-[12px] border border-amber-200 bg-amber-50 p-4 sm:flex-row sm:items-center">
          <p className="flex-1 text-sm text-amber-900">
            Máy của bạn đang ở múi giờ <strong>{prettyTimezone(browserTz)}</strong> ({offsetLabel(browserTz)}),
            khác với múi giờ trong hồ sơ.
          </p>
          <button
            type="button"
            disabled={saving}
            onClick={() => save(browserTz)}
            className="rounded-[10px] bg-amber-500 px-4 py-2 text-sm font-semibold text-white hover:bg-amber-600 disabled:opacity-60"
          >
            Dùng múi giờ này
          </button>
        </div>
      )}

      <div className="mt-4">
        <label htmlFor={searchId} className="block text-sm font-semibold text-slate-900">
          Tìm múi giờ
        </label>
        <input
          id={searchId}
          type="search"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          placeholder="Ví dụ: Tokyo, London, GMT+9"
          aria-controls={listId}
          className="mt-1.5 block w-full rounded-[12px] border border-slate-300 bg-white px-4 py-3 text-[15px] text-slate-900 placeholder:text-slate-400 outline-none hover:border-slate-400 focus:border-primary-600 focus:ring-4 focus:ring-primary-100"
        />
      </div>

      <div
        id={listId}
        ref={listRef}
        role="listbox"
        aria-label="Danh sách múi giờ"
        className="relative mt-3 max-h-72 overflow-y-auto rounded-[12px] border border-slate-200"
      >
        {results.length === 0 && (
          <p className="px-4 py-6 text-center text-sm text-slate-500">
            Không tìm thấy múi giờ nào khớp với “{query}”.
          </p>
        )}
        {results.map((o) => {
          const isSelected = o.id === selected;
          return (
            <button
              key={o.id}
              type="button"
              role="option"
              aria-selected={isSelected}
              onClick={() => setSelected(o.id)}
              className={`flex w-full items-center justify-between gap-3 border-b border-slate-100 px-4 py-2.5 text-left text-[15px] last:border-b-0 ${
                isSelected ? "bg-primary-50 font-semibold text-primary-800" : "text-slate-800 hover:bg-slate-50"
              }`}
            >
              <span className="truncate">{o.label}</span>
              <span className="shrink-0 text-sm text-slate-500">{o.offset}</span>
            </button>
          );
        })}
      </div>

      <div className="mt-4 flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <p className="text-sm text-slate-600" aria-live="polite">
          {dirty ? (
            <>
              Đã chọn <strong>{prettyTimezone(selected)}</strong>, giờ ở đó đang là {currentTimeIn(selected)}.
            </>
          ) : (
            "Chọn một múi giờ trong danh sách để đổi."
          )}
        </p>
        <div className="flex gap-3">
          {dirty && (
            <button
              type="button"
              disabled={saving}
              onClick={() => setSelected(profile.timezoneIana)}
              className="rounded-[12px] border border-slate-300 bg-white px-4 py-2.5 font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-60"
            >
              Hủy
            </button>
          )}
          <button
            type="button"
            disabled={!dirty || saving}
            onClick={() => save(selected)}
            className="rounded-[12px] bg-primary-600 px-5 py-2.5 font-semibold text-white hover:bg-primary-700 disabled:cursor-not-allowed disabled:bg-slate-300"
          >
            {saving ? "Đang lưu..." : "Lưu múi giờ"}
          </button>
        </div>
      </div>
    </section>
  );
}
