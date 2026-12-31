import type { Metadata } from "next";
import { ProfileView } from "@/features/profile/components/ProfileView";

export const metadata: Metadata = { title: "Hồ sơ" };

export default function ProfilePage() {
  return <ProfileView />;
}
