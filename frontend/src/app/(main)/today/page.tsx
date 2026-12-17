import type { Metadata } from "next";
import { PagePlaceholder } from "@/components/layout/PagePlaceholder";

export const metadata: Metadata = { title: "Hôm nay" };

export default function TodayPage() {
  return (
    <PagePlaceholder
      title="Hôm nay"
      description="Tiến độ trong ngày, thói quen cần làm, cảnh báo sắp mất chuỗi và thử thách đang tham gia."
    />
  );
}
