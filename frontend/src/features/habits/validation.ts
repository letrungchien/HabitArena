import { EVERY_DAY, frequencyOf, sameDays } from "@/features/habits/schedule";
import type { ErrorDetail } from "@/types/api";
import type { Habit, HabitRequest, Weekday } from "@/types/habit";

/** Kiểm tra form thói quen phía trình duyệt, cùng quy tắc với server (openapi HabitRequest). */

export interface HabitFormValues {
  title: string;
  categoryId: string;
  targetValue: string;
  unit: string;
  daysOfWeek: Weekday[];
  startDate: string;
  endDate: string;
}

export type HabitFormErrors = Partial<Record<keyof HabitFormValues, string>>;

/** Cột target_value là INT. */
const MAX_TARGET = 2_147_483_647;

export function initialValues(habit: Habit | null, today: string): HabitFormValues {
  if (!habit) {
    return {
      title: "",
      categoryId: "",
      targetValue: "",
      unit: "",
      daysOfWeek: EVERY_DAY,
      startDate: today,
      endDate: "",
    };
  }
  return {
    title: habit.title,
    categoryId: String(habit.category.id),
    targetValue: String(habit.targetValue),
    unit: habit.unit,
    daysOfWeek: habit.schedule.daysOfWeek,
    startDate: habit.schedule.startDate,
    endDate: habit.schedule.endDate ?? "",
  };
}

export function validateHabit(values: HabitFormValues): HabitFormErrors {
  const errors: HabitFormErrors = {};

  const title = values.title.trim();
  if (!title) errors.title = "Vui lòng nhập tên thói quen.";
  else if (title.length > 150) errors.title = "Tên thói quen tối đa 150 ký tự.";

  if (!values.categoryId) errors.categoryId = "Vui lòng chọn danh mục.";

  const target = values.targetValue.trim();
  if (!target) errors.targetValue = "Vui lòng nhập mục tiêu.";
  else if (!/^\d+$/.test(target) || Number(target) < 1)
    errors.targetValue = "Mục tiêu phải là số nguyên lớn hơn 0.";
  else if (Number(target) > MAX_TARGET) errors.targetValue = "Mục tiêu quá lớn.";

  const unit = values.unit.trim();
  if (!unit) errors.unit = "Vui lòng nhập đơn vị.";
  else if (unit.length > 30) errors.unit = "Đơn vị tối đa 30 ký tự.";

  if (values.daysOfWeek.length === 0)
    errors.daysOfWeek = "Vui lòng chọn ít nhất một ngày trong tuần.";

  if (!values.startDate) errors.startDate = "Vui lòng chọn ngày bắt đầu.";
  else if (values.endDate && values.endDate < values.startDate)
    errors.endDate = "Ngày kết thúc phải từ ngày bắt đầu trở đi.";

  return errors;
}

export function toHabitRequest(values: HabitFormValues, habit: Habit | null): HabitRequest {
  // Không đổi ngày thì giữ kiểu lặp cũ
  const frequencyType =
    habit && sameDays(habit.schedule.daysOfWeek, values.daysOfWeek)
      ? habit.schedule.frequencyType
      : frequencyOf(values.daysOfWeek);
  return {
    title: values.title.trim(),
    categoryId: Number(values.categoryId),
    targetValue: Number(values.targetValue),
    unit: values.unit.trim(),
    schedule: {
      frequencyType,
      daysOfWeek: values.daysOfWeek,
      startDate: values.startDate,
      endDate: values.endDate || null,
    },
  };
}

const FORM_FIELDS: (keyof HabitFormValues)[] = [
  "title",
  "categoryId",
  "targetValue",
  "unit",
  "daysOfWeek",
  "startDate",
  "endDate",
];

/** Lỗi theo từng trường của server ("schedule.endDate") → ô nhập tương ứng ("endDate"). */
export function errorsFromServer(details: ErrorDetail[]): HabitFormErrors {
  const errors: HabitFormErrors = {};
  for (const { field, message } of details) {
    // "schedule.daysOfWeek[]" cũng thuộc ô chọn ngày
    const name = field?.replace(/^schedule\./, "").replace(/\[.*$/, "");
    const key = FORM_FIELDS.find((f) => f === name);
    if (key && !errors[key]) errors[key] = message;
  }
  return errors;
}
