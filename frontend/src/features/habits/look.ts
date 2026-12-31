import type { Category } from "@/types/habit";
import type { HabitTone } from "@/types/today";

export interface CategoryLook {
  /** Tên icon trong TodayIcons */
  icon: string;
  tone: HabitTone;
}

/** Category.icon (dữ liệu V2 của habit-service) → icon và màu; danh mục lạ dùng mặc định. */
const CATEGORY_LOOK: Record<string, CategoryLook> = {
  dumbbell: { icon: "dumbbell", tone: "emerald" },
  "book-open": { icon: "book", tone: "indigo" },
  briefcase: { icon: "briefcase", tone: "amber" },
  sparkles: { icon: "sparkle", tone: "rose" },
  languages: { icon: "language", tone: "sky" },
};

export function lookOf(category: Category): CategoryLook {
  return CATEGORY_LOOK[category.icon ?? ""] ?? { icon: "default", tone: "indigo" };
}
