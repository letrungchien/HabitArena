"use client";

import { useState, type FormEvent } from "react";
import { Dialog } from "@/components/ui/Dialog";
import { TextAreaField } from "@/components/ui/TextAreaField";
import { TextField } from "@/components/ui/TextField";
import { LinkedHabitField } from "@/features/challenges/components/LinkedHabitField";
import { DialogFooter, PRIMARY_BUTTON } from "@/features/challenges/components/ui";
import {
  errorsFromServer,
  initialValues,
  toChallengeRequest,
  validateChallenge,
  type ChallengeFormErrors,
  type ChallengeFormValues,
} from "@/features/challenges/validation";
import { toApiError } from "@/lib/api";
import { createChallenge, updateChallenge } from "@/services/challenge.service";
import type { Challenge } from "@/types/challenge";
import type { Habit } from "@/types/habit";

interface ChallengeFormProps {
  /** null = tạo mới */
  challenge: Challenge | null;
  habits: Habit[];
  /** Hôm nay theo múi giờ người dùng */
  today: string;
  onClose: () => void;
  onSaved: (challenge: Challenge) => void;
}

/** Hộp thoại tạo / sửa thử thách (US-07.1, US-07.2). */
export function ChallengeForm({ challenge, habits, today, onClose, onSaved }: ChallengeFormProps) {
  const [values, setValues] = useState<ChallengeFormValues>(() => initialValues(challenge, today));
  const [errors, setErrors] = useState<ChallengeFormErrors>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const started = challenge !== null && challenge.status !== "UPCOMING";

  /** Ô đang báo lỗi thì kiểm tra lại ngay khi sửa; các ô khác chờ tới lúc bấm lưu. */
  function update(changes: Partial<ChallengeFormValues>) {
    const next = { ...values, ...changes };
    const found = validateChallenge(next, challenge, today);
    const changed = Object.keys(changes) as (keyof ChallengeFormValues)[];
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

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    setFormError(null);
    const found = validateChallenge(values, challenge, today);
    setErrors(found);
    if (Object.keys(found).length > 0) return;

    setSubmitting(true);
    try {
      const payload = toChallengeRequest(values);
      onSaved(
        challenge
          ? await updateChallenge(challenge.id, payload)
          : await createChallenge({
              ...payload,
              linkedHabitId: values.linkedHabitId ? Number(values.linkedHabitId) : null,
            }),
      );
    } catch (err) {
      const error = toApiError(err);
      const fields = errorsFromServer(error.details);
      if (error.code === "INVALID_LINKED_HABIT") fields.linkedHabitId = error.message;
      setErrors(fields);
      if (Object.keys(fields).length === 0) setFormError(error.message);
      setSubmitting(false);
    }
  }

  return (
    <Dialog title={challenge ? "Sửa thử thách" : "Tạo thử thách mới"} onClose={onClose} busy={submitting}>
      <form onSubmit={handleSubmit} noValidate className="flex min-h-0 flex-1 flex-col">
        <div className="min-h-0 flex-1 space-y-5 overflow-y-auto px-5 py-5 sm:px-7">
          <TextField
            label="Tên thử thách"
            placeholder="VD: 30 ngày đọc sách"
            value={values.title}
            onChange={(e) => update({ title: e.target.value })}
            error={errors.title}
            maxLength={150}
            disabled={submitting}
            data-autofocus
          />
          <TextField
            label="Quy tắc mục tiêu"
            placeholder="VD: Đọc ít nhất 20 trang mỗi ngày"
            value={values.targetRule}
            onChange={(e) => update({ targetRule: e.target.value })}
            error={errors.targetRule}
            maxLength={255}
            disabled={submitting}
          />
          <TextAreaField
            label="Mô tả (không bắt buộc)"
            placeholder="Giới thiệu thử thách, thể lệ, lời nhắn cho mọi người..."
            value={values.description}
            onChange={(e) => update({ description: e.target.value })}
            error={errors.description}
            maxLength={2000}
            disabled={submitting}
          />
          <div className="grid gap-4 sm:grid-cols-2">
            <TextField
              label="Ngày bắt đầu"
              type="date"
              min={started ? undefined : today}
              value={values.startDate}
              onChange={(e) => update({ startDate: e.target.value })}
              error={errors.startDate}
              hint={started ? "Không đổi được vì thử thách đã bắt đầu." : undefined}
              disabled={submitting || started}
            />
            <TextField
              label="Ngày kết thúc"
              type="date"
              min={values.startDate > today ? values.startDate : today}
              value={values.endDate}
              onChange={(e) => update({ endDate: e.target.value })}
              error={errors.endDate}
              disabled={submitting}
            />
          </div>
          {!challenge && (
            <LinkedHabitField
              habits={habits}
              value={values.linkedHabitId}
              onChange={(linkedHabitId) => {
                setValues((prev) => ({ ...prev, linkedHabitId }));
                setErrors((prev) => ({ ...prev, linkedHabitId: undefined }));
              }}
              error={errors.linkedHabitId}
              disabled={submitting}
              optional
            />
          )}
        </div>
        <DialogFooter error={formError} busy={submitting} onClose={onClose}>
          <button type="submit" disabled={submitting} className={PRIMARY_BUTTON}>
            {submitting ? "Đang lưu..." : challenge ? "Lưu thay đổi" : "Tạo thử thách"}
          </button>
        </DialogFooter>
      </form>
    </Dialog>
  );
}
