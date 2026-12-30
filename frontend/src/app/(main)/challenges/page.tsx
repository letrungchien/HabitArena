import type { Metadata } from "next";
import { ChallengesView } from "@/features/challenges/components/ChallengesView";

export const metadata: Metadata = { title: "Thử thách" };

export default function ChallengesPage() {
  return <ChallengesView />;
}
