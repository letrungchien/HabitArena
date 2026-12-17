import type { Metadata } from "next";
import { PagePlaceholder } from "@/components/layout/PagePlaceholder";

export const metadata: Metadata = { title: "Thử thách" };

export default function ChallengesPage() {
  return (
    <PagePlaceholder
      title="Thử thách"
      description="Thử thách đang tham gia, tạo thử thách mới và tham gia bằng mã mời."
    />
  );
}
