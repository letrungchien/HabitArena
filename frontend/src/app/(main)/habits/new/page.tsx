import type { Metadata } from "next";
import { PagePlaceholder } from "@/components/layout/PagePlaceholder";

export const metadata: Metadata = { title: "Tạo thói quen" };

export default function HabitsNewPage() {
  return (
    <PagePlaceholder
      title="Tạo thói quen"
      description="Biểu mẫu tạo thói quen: tên, danh mục, mục tiêu, lịch lặp lại và giờ nhắc."
    />
  );
}
