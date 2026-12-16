import type { Metadata } from "next";
import { PagePlaceholder } from "@/components/layout/PagePlaceholder";

export const metadata: Metadata = { title: "Phiên tập trung" };

export default function HabitsHabitidSessionPage() {
  return (
    <PagePlaceholder
      title="Phiên tập trung"
      description="Đồng hồ bấm giờ cho một thói quen: bắt đầu, tạm dừng, tiếp tục, kết thúc."
    />
  );
}
