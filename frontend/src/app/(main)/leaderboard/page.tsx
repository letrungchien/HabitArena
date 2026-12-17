import type { Metadata } from "next";
import { PagePlaceholder } from "@/components/layout/PagePlaceholder";

export const metadata: Metadata = { title: "Bảng xếp hạng" };

export default function LeaderboardPage() {
  return (
    <PagePlaceholder
      title="Bảng xếp hạng"
      description="Xếp hạng XP trong thử thách, cập nhật realtime qua WebSocket."
    />
  );
}
