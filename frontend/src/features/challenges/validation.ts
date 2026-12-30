import type { ErrorDetail } from "@/types/api";
import type { Challenge, UpdateChallengeRequest } from "@/types/challenge";

/** Kiểm tra form thử thách phía trình duyệt, cùng quy tắc với server (openapi CreateChallengeRequest). */

export interface ChallengeFormValues {
  title: string;
  description: string;
  targetRule: string;
  startDate: string;
  endDate: string;
  /** Id thói quen dạng chuỗi, rỗng = chưa gắn. Chỉ dùng khi tạo. */
  linkedHabitId: string;
}

export type ChallengeFormErrors = Partial<Record<keyof ChallengeFormValues, string>>;

export function initialValues(challenge: Challenge | null, today: string): ChallengeFormValues {
  return {
    title: challenge?.title ?? "",
    description: challenge?.description ?? "",
    targetRule: challenge?.targetRule ?? "",
    startDate: challenge?.startDate ?? today,
    endDate: challenge?.endDate ?? "",
    linkedHabitId: "",
  };
}

/** Ngày không đổi so với thử thách đang sửa thì để server quyết định, vì server xét theo múi giờ của thử thách. */
export function validateChallenge(
  values: ChallengeFormValues,
  challenge: Challenge | null,
  today: string,
): ChallengeFormErrors {
  const errors: ChallengeFormErrors = {};

  const title = values.title.trim();
  if (!title) errors.title = "Vui lòng nhập tên thử thách.";
  else if (title.length > 150) errors.title = "Tên thử thách tối đa 150 ký tự.";

  if (values.description.length > 2000) errors.description = "Mô tả tối đa 2000 ký tự.";

  const targetRule = values.targetRule.trim();
  if (!targetRule) errors.targetRule = "Vui lòng nhập quy tắc mục tiêu.";
  else if (targetRule.length > 255) errors.targetRule = "Quy tắc mục tiêu tối đa 255 ký tự.";

  if (!values.startDate) errors.startDate = "Vui lòng chọn ngày bắt đầu.";
  else if (values.startDate !== challenge?.startDate && values.startDate < today)
    errors.startDate = "Ngày bắt đầu không được ở quá khứ.";

  if (!values.endDate) errors.endDate = "Vui lòng chọn ngày kết thúc.";
  else if (values.startDate && values.endDate < values.startDate)
    errors.endDate = "Ngày kết thúc phải từ ngày bắt đầu trở đi.";
  else if (values.endDate !== challenge?.endDate && values.endDate < today)
    errors.endDate = "Ngày kết thúc không được ở quá khứ.";

  return errors;
}

export function toChallengeRequest(values: ChallengeFormValues): UpdateChallengeRequest {
  return {
    title: values.title.trim(),
    description: values.description.trim() || null,
    targetRule: values.targetRule.trim(),
    startDate: values.startDate,
    endDate: values.endDate,
  };
}

const FIELD_LABEL: Record<keyof ChallengeFormValues, string> = {
  title: "Tên thử thách",
  description: "Mô tả",
  targetRule: "Quy tắc mục tiêu",
  startDate: "Ngày bắt đầu",
  endDate: "Ngày kết thúc",
  linkedHabitId: "Thói quen",
};

/** Server trả câu đủ ("Vui lòng nhập...") hoặc vế sau ("không được ở quá khứ"); vế sau thì ghép tên ô vào trước. */
export function errorsFromServer(details: ErrorDetail[]): ChallengeFormErrors {
  const errors: ChallengeFormErrors = {};
  for (const { field, message } of details) {
    const key = (Object.keys(FIELD_LABEL) as (keyof ChallengeFormValues)[]).find((f) => f === field);
    if (!key || errors[key]) continue;
    const first = message.charAt(0);
    errors[key] = first === first.toLowerCase() ? `${FIELD_LABEL[key]} ${message}.` : message;
  }
  return errors;
}
