import type { Metadata } from "next";
import { PagePlaceholder } from "@/components/layout/PagePlaceholder";

export const metadata: Metadata = { title: "AI Coach" };

export default function CoachPage() {
  return (
    <PagePlaceholder
      title="AI Coach"
      description="Gợi ý mục tiêu từ AI dựa trên thống kê thói quen, người dùng xác nhận hoặc từ chối."
    />
  );
}
