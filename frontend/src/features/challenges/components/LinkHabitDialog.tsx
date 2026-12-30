"use client";

import { useState, type FormEvent } from "react";
import { Dialog } from "@/components/ui/Dialog";
import { LinkedHabitField } from "@/features/challenges/components/LinkedHabitField";
import { DialogFooter, PRIMARY_BUTTON } from "@/features/challenges/components/ui";
import { toApiError } from "@/lib/api";
import { changeLinkedHabit } from "@/services/challenge.service";
import type { Challenge } from "@/types/challenge";
import type { Habit } from "@/types/habit";

/** Gắn hoặc đổi thói quen tính XP cho mình trong thử thách. */
export function LinkHabitDialog({
  challenge,
  habits,
  onClose,
  onChanged,
}: {
  challenge: Challenge;
  habits: Habit[];
  onClose: () => void;
  onChanged: () => void;
}) {
  const active = habits.filter((h) => h.status === "ACTIVE");
  const [habitId, setHabitId] = useState(
    active.some((h) => h.id === challenge.myLinkedHabitId) ? String(challenge.myLinkedHabitId) : "",
  );
  const [error, setError] = useState<string>();
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    setFormError(null);
    if (!habitId) {
      setError("Vui lòng chọn thói quen gắn với thử thách.");
      return;
    }
    if (Number(habitId) === challenge.myLinkedHabitId) {
      onClose();
      return;
    }
    setSubmitting(true);
    try {
      await changeLinkedHabit(challenge.id, Number(habitId));
      onChanged();
    } catch (err) {
      const apiError = toApiError(err);
      if (apiError.code === "INVALID_LINKED_HABIT") setError(apiError.message);
      else setFormError(apiError.message);
      setSubmitting(false);
    }
  }

  return (
    <Dialog
      title={challenge.myLinkedHabitId === null ? "Gắn thói quen" : "Đổi thói quen"}
      size="sm"
      onClose={onClose}
      busy={submitting}
    >
      <form onSubmit={handleSubmit} noValidate className="flex min-h-0 flex-1 flex-col">
        <div className="space-y-4 px-5 py-5 sm:px-7">
          <LinkedHabitField
            habits={habits}
            value={habitId}
            onChange={(id) => {
              setHabitId(id);
              setError(undefined);
            }}
            error={error}
            disabled={submitting}
          />
          {challenge.myLinkedHabitId !== null && (
            <p className="text-sm text-slate-600">XP bạn đã có trong thử thách vẫn được giữ nguyên.</p>
          )}
        </div>
        <DialogFooter error={formError} busy={submitting} onClose={onClose}>
          <button type="submit" disabled={submitting || active.length === 0} className={PRIMARY_BUTTON}>
            {submitting ? "Đang lưu..." : "Lưu"}
          </button>
        </DialogFooter>
      </form>
    </Dialog>
  );
}
