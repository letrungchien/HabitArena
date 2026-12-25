import type { Metadata } from "next";
import { PagePlaceholder } from "@/components/layout/PagePlaceholder";

export const metadata: Metadata = { title: "Thông báo" };

export default function NotificationsPage() {
  return (
    <PagePlaceholder
      title="Thông báo"
      description="Danh sách thông báo, đánh dấu đã đọc từng cái hoặc tất cả."
    />
  );
}
