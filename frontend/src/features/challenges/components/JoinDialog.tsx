"use client";

import { useState, type FormEvent } from "react";
import { Dialog } from "@/components/ui/Dialog";
import { TextField } from "@/components/ui/TextField";
import { LinkedHabitField } from "@/features/challenges/components/LinkedHabitField";
import { DialogFooter, PRIMARY_BUTTON } from "@/features/challenges/components/ui";
import { toApiError } from "@/lib/api";
import { joinChallenge } from "@/services/challenge.service";
import type { Challenge } from "@/types/challenge";
import type { Habit } from "@/types/habit";

/** Tham gia bằng mã mời và chọn thói quen gắn kèm (US-07.3). */
export function JoinDialog({
  initialCode,
  habits,
  onClose,
  onJoined,
}: {
  initialCode: string;
  habits: Habit[];
  onClose: () => void;
  onJoined: (challenge: Challenge) => void;
}) {
  const [code, setCode] = useState(initialCode);
  const [habitId, setHabitId] = useState("");
  const [errors, setErrors] = useState<{ code?: string; habit?: string }>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const canSubmit = habits.some((h) => h.status === "ACTIVE");

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    const found = {
      code: code.trim() ? undefined : "Vui lòng nhập mã mời.",
      habit: habitId ? undefined : "Vui lòng chọn thói quen gắn với thử thách.",
    };
    setErrors(found);
    setFormError(null);
    if (found.code || found.habit) return;

    setSubmitting(true);
    try {
      onJoined(await joinChallenge({ inviteCode: code.trim(), linkedHabitId: Number(habitId) }));
    } catch (err) {
      const error = toApiError(err);
      if (error.code === "INVITE_CODE_NOT_FOUND") setErrors({ code: error.message });
      else if (error.code === "INVALID_LINKED_HABIT") setErrors({ habit: error.message });
      else setFormError(error.message);
      setSubmitting(false);
    }
  }

  return (
    <Dialog title="Tham gia thử thách" size="sm" onClose={onClose} busy={submitting}>
      <form onSubmit={handleSubmit} noValidate className="flex min-h-0 flex-1 flex-col">
        <div className="min-h-0 flex-1 space-y-5 overflow-y-auto px-5 py-5 sm:px-7">
          <TextField
            label="Mã mời"
            placeholder="VD: K7QM-X2PD"
            value={code}
            onChange={(e) => {
              setCode(e.target.value.toUpperCase());
              setErrors((prev) => ({ ...prev, code: undefined }));
            }}
            error={errors.code}
            maxLength={32}
            autoComplete="off"
            disabled={submitting}
          />
          <LinkedHabitField
            habits={habits}
            value={habitId}
            onChange={(id) => {
              setHabitId(id);
              setErrors((prev) => ({ ...prev, habit: undefined }));
            }}
            error={errors.habit}
            disabled={submitting}
          />
        </div>
        <DialogFooter error={formError} busy={submitting} onClose={onClose}>
          <button type="submit" disabled={submitting || !canSubmit} className={PRIMARY_BUTTON}>
            {submitting ? "Đang tham gia..." : "Tham gia"}
          </button>
        </DialogFooter>
      </form>
    </Dialog>
  );
}
