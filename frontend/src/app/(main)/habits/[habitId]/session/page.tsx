import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { SessionView } from "@/features/session/components/SessionView";

export const metadata: Metadata = { title: "Phiên tập trung" };

export default async function HabitSessionPage({ params }: { params: Promise<{ habitId: string }> }) {
  const { habitId } = await params;
  if (!/^\d{1,15}$/.test(habitId)) notFound();
  return <SessionView habitId={Number(habitId)} />;
}
