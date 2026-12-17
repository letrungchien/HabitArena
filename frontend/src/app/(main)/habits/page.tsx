import type { Metadata } from "next";
import { PagePlaceholder } from "@/components/layout/PagePlaceholder";

export const metadata: Metadata = { title: "Thói quen" };

export default function HabitsPage() {
  return (
    <PagePlaceholder
      title="Thói quen"
      description="Danh sách thói quen, lọc theo trạng thái và tạo thói quen mới."
    />
  );
}
