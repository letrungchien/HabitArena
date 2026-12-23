import type { Metadata } from "next";
import { HabitsView } from "@/features/habits/components/HabitsView";

export const metadata: Metadata = { title: "Tạo thói quen" };

/** Danh sách thói quen với form tạo mở sẵn (link từ màn Hôm nay). */
export default function HabitsNewPage() {
  return <HabitsView openCreate />;
}
