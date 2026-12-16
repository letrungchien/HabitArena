import type { Metadata } from "next";
import { PagePlaceholder } from "@/components/layout/PagePlaceholder";

export const metadata: Metadata = { title: "Hồ sơ" };

export default function ProfilePage() {
  return (
    <PagePlaceholder
      title="Hồ sơ"
      description="Thông tin cá nhân, múi giờ, cài đặt nhắc và đăng xuất."
    />
  );
}
