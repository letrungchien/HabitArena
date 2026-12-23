import type { Metadata } from "next";
import { HabitsView } from "@/features/habits/components/HabitsView";

export const metadata: Metadata = { title: "Thói quen" };

export default function HabitsPage() {
  return <HabitsView />;
}
