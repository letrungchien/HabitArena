import type { Metadata } from "next";
import { CoachView } from "@/features/coach/components/CoachView";

export const metadata: Metadata = { title: "AI Coach" };

export default function CoachPage() {
  return <CoachView />;
}
