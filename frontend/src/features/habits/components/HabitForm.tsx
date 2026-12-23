"use client";

import { useId, useState, type FormEvent } from "react";
import { Dialog } from "@/components/ui/Dialog";
import { SelectField } from "@/components/ui/SelectField";
import { TextField } from "@/components/ui/TextField";
import { DAY_PRESETS, EVERY_DAY, WEEKDAYS, sameDays } from "@/features/habits/schedule";
import {
  errorsFromServer,
  initialValues,
  toHabitRequest,
  validateHabit,
  type HabitFormErrors,
  type HabitFormValues,
} from "@/features/habits/validation";
import { toApiError } from "@/lib/api";
import { createHabit, updateHabit } from "@/services/habit.service";
import type { Category, Habit, Weekday } from "@/types/habit";

const UNIT_SUGGESTIONS = ["phút", "trang", "ly", "km", "lần"];

interface HabitFormProps {
  /** null = tạo mới */
  habit: Habit | null;
  categories: Category[];
  /** Hôm nay theo múi giờ người dùng, dùng làm ngày bắt đầu mặc định */
  today: string;
  onClose: () => void;
  onSaved: (habit: Habit) => void;
}

/** Hộp thoại tạo / sửa thói quen (US-04.1, US-04.3). */
export function HabitForm({ habit, categories, today, onClose, onSaved }: HabitFormProps) {
  const [values, setValues] = useState<HabitFormValues>(() => initialValues(habit, today));
  const [errors, setErrors] = useState<HabitFormErrors>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const daysLabelId = useId();
  const daysErrorId = useId();

  // Danh mục đang gắn có thể đã bị admin ẩn: vẫn hiện để giữ nguyên được (US-04.6)
  const options =
    habit && !categories.some((c) => c.id === habit.category.id)
      ? [habit.category, ...categories]
      : categories;

  /** Ô đang báo lỗi thì kiểm tra lại ngay khi sửa; các ô khác chờ tới lúc bấm lưu. */
  function update(changes: Partial<HabitFormValues>) {
    const next = { ...values, ...changes };
    const found = validateHabit(next);
    const changed = Object.keys(changes) as (keyof HabitFormValues)[];
    // Lỗi của ngày kết thúc còn phụ thuộc ngày bắt đầu
    if (changed.includes("startDate")) changed.push("endDate");

    setValues(next);
    setErrors((prev) => {
      const updated = { ...prev };
      for (const field of changed) {
        if (updated[field]) updated[field] = found[field];
      }
      return updated;
    });
  }

  function toggleDay(day: Weekday) {
    const selected = values.daysOfWeek;
    update({
      daysOfWeek: selected.includes(day)
        ? selected.filter((d) => d !== day)
        : EVERY_DAY.filter((d) => d === day || selected.includes(d)),
    });
  }

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    setFormError(null);
    const found = validateHabit(values);
    setErrors(found);
    if (Object.keys(found).length > 0) return;

    setSubmitting(true);
    try {
      const payload = toHabitRequest(values, habit);
      onSaved(habit ? await updateHabit(habit.id, payload) : await createHabit(payload));
    } catch (err) {
      const error = toApiError(err);
      const fields = errorsFromServer(error.details);
      if (error.code === "CATEGORY_NOT_AVAILABLE") fields.categoryId = error.message;
      setErrors(fields);
      if (Object.keys(fields).length === 0) setFormError(error.message);
      setSubmitting(false);
    }
  }

  return (
    <Dialog
      title={habit ? "Chỉnh sửa thói quen" : "Tạo thói quen mới"}
      onClose={onClose}
      busy={submitting}
    >
      <form onSubmit={handleSubmit} noValidate className="flex min-h-0 flex-1 flex-col">
        <div className="min-h-0 flex-1 space-y-5 overflow-y-auto px-5 py-5 sm:px-7">
          <TextField
            label="Tên thói quen"
            placeholder="VD: Đọc sách mỗi tối"
            value={values.title}
            onChange={(e) => update({ title: e.target.value })}
            error={errors.title}
            maxLength={150}
            disabled={submitting}
            data-autofocus
          />

          <SelectField
            label="Danh mục"
            value={values.categoryId}
            onChange={(e) => update({ categoryId: e.target.value })}
            error={errors.categoryId}
            disabled={submitting}
          >
            <option value="" disabled>
              Chọn danh mục
            </option>
            {options.map((c) => (
              <option key={c.id} value={c.id}>
                {c.name}
              </option>
            ))}
          </SelectField>

          <div>
            <div className="grid grid-cols-2 gap-4">
              <TextField
                label="Mục tiêu mỗi ngày"
                placeholder="VD: 20"
                inputMode="numeric"
                value={values.targetValue}
                onChange={(e) => update({ targetValue: e.target.value })}
                error={errors.targetValue}
                disabled={submitting}
              />
              <TextField
                label="Đơn vị"
                placeholder="VD: trang"
                value={values.unit}
                onChange={(e) => update({ unit: e.target.value })}
                error={errors.unit}
                maxLength={30}
                disabled={submitting}
              />
            </div>
            <div className="mt-2.5 flex flex-wrap gap-2" role="group" aria-label="Đơn vị gợi ý">
              {UNIT_SUGGESTIONS.map((unit) => (
                <Chip
                  key={unit}
                  selected={values.unit.trim() === unit}
                  disabled={submitting}
                  onClick={() => update({ unit })}
                >
                  {unit}
                </Chip>
              ))}
            </div>
          </div>

          <div
            role="group"
            aria-labelledby={daysLabelId}
            aria-describedby={errors.daysOfWeek ? daysErrorId : undefined}
          >
            <div className="flex flex-wrap items-center justify-between gap-2">
              <span id={daysLabelId} className="text-sm font-semibold text-slate-900">
                Lịch lặp
              </span>
              <div className="flex flex-wrap gap-2">
                {DAY_PRESETS.map((preset) => (
                  <Chip
                    key={preset.label}
                    selected={sameDays(preset.days, values.daysOfWeek)}
                    disabled={submitting}
                    onClick={() => update({ daysOfWeek: preset.days })}
                  >
                    {preset.label}
                  </Chip>
                ))}
              </div>
            </div>
            <div className="mt-2.5 grid grid-cols-7 gap-1.5 sm:gap-2">
              {WEEKDAYS.map((day) => {
                const selected = values.daysOfWeek.includes(day.value);
                return (
                  <button
                    key={day.value}
                    type="button"
                    aria-pressed={selected}
                    aria-label={day.label}
                    disabled={submitting}
                    onClick={() => toggleDay(day.value)}
                    className={`rounded-[12px] py-3 text-sm font-semibold transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary-600 disabled:opacity-60 ${
                      selected
                        ? "bg-primary-600 text-white hover:bg-primary-700"
                        : "bg-slate-100 text-slate-600 hover:bg-slate-200"
                    }`}
                  >
                    {day.short}
                  </button>
                );
              })}
            </div>
            {errors.daysOfWeek && (
              <p id={daysErrorId} role="alert" className="mt-1.5 text-sm text-danger">
                {errors.daysOfWeek}
              </p>
            )}
          </div>

          <div className="grid gap-4 sm:grid-cols-2">
            <TextField
              label="Ngày bắt đầu"
              type="date"
              value={values.startDate}
              onChange={(e) => update({ startDate: e.target.value })}
              error={errors.startDate}
              disabled={submitting}
            />
            <TextField
              label="Ngày kết thúc (không bắt buộc)"
              type="date"
              min={values.startDate || undefined}
              value={values.endDate}
              onChange={(e) => update({ endDate: e.target.value })}
              error={errors.endDate}
              hint="Để trống nếu muốn duy trì lâu dài."
              disabled={submitting}
            />
          </div>
        </div>

        <div className="shrink-0 border-t border-slate-200 bg-slate-50 px-5 py-4 sm:px-7">
          {formError && (
            <p role="alert" className="mb-3 rounded-[12px] bg-red-50 px-4 py-3 text-sm font-medium text-red-700">
              {formError}
            </p>
          )}
          <div className="flex justify-end gap-3">
            <button
              type="button"
              onClick={onClose}
              disabled={submitting}
              className="rounded-[12px] border border-slate-300 bg-white px-5 py-3 font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-60"
            >
              Hủy
            </button>
            <button
              type="submit"
              disabled={submitting}
              className="rounded-[12px] bg-primary-600 px-5 py-3 font-semibold text-white hover:bg-primary-700 disabled:cursor-not-allowed disabled:opacity-60"
            >
              {submitting ? "Đang lưu..." : habit ? "Lưu thay đổi" : "Lưu thói quen"}
            </button>
          </div>
        </div>
      </form>
    </Dialog>
  );
}

function Chip({
  selected,
  disabled,
  onClick,
  children,
}: {
  selected: boolean;
  disabled: boolean;
  onClick: () => void;
  children: string;
}) {
  return (
    <button
      type="button"
      aria-pressed={selected}
      disabled={disabled}
      onClick={onClick}
      className={`rounded-full px-3 py-1 text-sm font-medium transition-colors focus-visible:outline-2 focus-visible:outline-primary-600 disabled:opacity-60 ${
        selected ? "bg-primary-100 text-primary-700" : "bg-slate-100 text-slate-600 hover:bg-slate-200"
      }`}
    >
      {children}
    </button>
  );
}
