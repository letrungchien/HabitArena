import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { ChallengeDetailView } from "@/features/challenges/components/ChallengeDetailView";

export const metadata: Metadata = { title: "Chi tiết thử thách" };

export default async function ChallengeDetailPage({ params }: { params: Promise<{ challengeId: string }> }) {
  const { challengeId } = await params;
  if (!/^\d{1,15}$/.test(challengeId)) notFound();
  return <ChallengeDetailView challengeId={Number(challengeId)} />;
}
